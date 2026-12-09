package com.priyanshu.sevya.agent

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * SÉVYA cloud AI brain.
 * Uses Google's Gemini generateContent REST API. API keys are encrypted with
 * an Android Keystore AES-GCM key and are never committed to source control.
 */
class AiBrain(private val context: Context) {
    private val prefs = context.getSharedPreferences("sevya_ai_secure", Context.MODE_PRIVATE)
    private val historyPrefs = context.getSharedPreferences("sevya_ai_history", Context.MODE_PRIVATE)

    fun isConfigured(): Boolean = !readApiKey().isNullOrBlank()

    fun saveApiKey(apiKey: String) {
        require(apiKey.isNotBlank()) { "API key cannot be empty" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val encrypted = cipher.doFinal(apiKey.trim().toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_CIPHER).remove(KEY_IV).apply()
    }

    fun clearHistory() { historyPrefs.edit().remove("messages").remove("messages_iv").apply() }

    fun model(): String {
        val saved = prefs.getString(KEY_MODEL, null)
        return if (saved.isNullOrBlank() || saved == "gemini-2.5-flash") {
            DEFAULT_MODEL.also { prefs.edit().putString(KEY_MODEL, it).apply() }
        } else saved
    }

    fun saveModel(model: String) {
        val safe = model.trim()
        require(safe.matches(Regex("[A-Za-z0-9._-]{3,80}"))) { "Invalid model name" }
        prefs.edit().putString(KEY_MODEL, safe).apply()
    }

    /**
     * One plain question, one plain answer (no phone functions). [remember] = false keeps internal prompts,
     * such as the task planner's, out of the visible conversation history.
     */
    @Synchronized
    fun ask(userText: String, remember: Boolean = true): String {
        val apiKey = readApiKey() ?: return NOT_CONNECTED
        val clean = userText.trim().take(6000)
        require(clean.isNotEmpty()) { "Message is empty" }
        val body = GeminiProtocol.buildBody(loadHistory(), clean, "", withTools = false)
        val connection = open(GeminiProtocol.generateUrl(model()), apiKey, readTimeoutMs = 30000)
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) return GeminiProtocol.errorMessage(status, responseText)
            val accumulator = GeminiProtocol.Accumulator()
            accumulator.add(JSONObject(responseText))
            val reply = accumulator.reply()
            if (reply.problem != null) return reply.text
            if (remember) remember(clean, reply.text)
            return reply.text
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Streams the answer. [onText] receives the whole text so far each time it grows, on the calling thread.
     * The model may also ask for phone functions; they are returned in [AiReply.calls] and nothing is saved
     * to the history until the caller knows the final text and calls [remember].
     */
    @Synchronized
    fun askStreaming(userText: String, context: String, onText: (String) -> Unit): AiReply {
        val apiKey = readApiKey() ?: return AiReply(NOT_CONNECTED, problem = NOT_CONNECTED)
        val clean = userText.trim().take(6000)
        require(clean.isNotEmpty()) { "Message is empty" }
        val history = loadHistory()
        return try {
            val first = stream(apiKey, GeminiProtocol.buildBody(history, clean, context, withTools = true), onText)
            // A custom model that does not support functions answers 400: try once more as plain chat.
            if (first.second == 400 && first.first.problem != null) {
                stream(apiKey, GeminiProtocol.buildBody(history, clean, context, withTools = false), onText).first
            } else first.first
        } catch (_: java.io.IOException) {
            val message = "Internet ya Gemini se connection nahi ho paaya. Connection check karke dobara try kijiye."
            AiReply(message, problem = message)
        }
    }

    /** Saves one finished exchange (text only) to the encrypted history, keeping the last 16 entries. */
    @Synchronized
    fun remember(userText: String, answer: String) {
        val user = userText.trim().take(6000)
        val model = answer.trim().take(5000)
        if (user.isEmpty() || model.isEmpty()) return
        val old = loadHistory()
        old.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", user))))
        old.put(JSONObject().put("role", "model").put("parts", JSONArray().put(JSONObject().put("text", model))))
        val bounded = JSONArray()
        for (i in (old.length() - 16).coerceAtLeast(0) until old.length()) bounded.put(old.get(i))
        saveHistory(bounded)
    }

    private fun stream(apiKey: String, body: JSONObject, onText: (String) -> Unit): Pair<AiReply, Int> {
        val connection = open(GeminiProtocol.streamUrl(model()), apiKey, readTimeoutMs = 45000)
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                val errorText = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val message = GeminiProtocol.errorMessage(status, errorText)
                return AiReply(message, problem = message) to status
            }
            val accumulator = GeminiProtocol.Accumulator()
            try {
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        val data = GeminiProtocol.sseData(line) ?: continue
                        val json = try { JSONObject(data) } catch (_: Exception) { continue }
                        if (accumulator.add(json).isNotEmpty()) onText(accumulator.text)
                    }
                }
            } catch (e: java.io.IOException) {
                // The connection broke mid-answer: keep what already arrived.
                if (accumulator.text.isBlank() && accumulator.calls.isEmpty()) throw e
            }
            return accumulator.reply() to status
        } finally {
            connection.disconnect()
        }
    }

    private fun open(endpoint: String, apiKey: String, readTimeoutMs: Int): HttpURLConnection =
        (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

    /** Chat history is encrypted with the same Keystore key as the API key. */
    private fun loadHistory(): JSONArray {
        val stored = historyPrefs.getString("messages", null) ?: return JSONArray()
        val iv = historyPrefs.getString("messages_iv", null)
        return try {
            if (iv != null) {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(),
                    GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
                JSONArray(String(cipher.doFinal(Base64.decode(stored, Base64.NO_WRAP)), Charsets.UTF_8))
            } else {
                // History saved by an older version was plain text: encrypt it on first read.
                JSONArray(stored).also { saveHistory(it) }
            }
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun saveHistory(history: JSONArray) {
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val encrypted = cipher.doFinal(history.toString().toByteArray(Charsets.UTF_8))
            historyPrefs.edit()
                .putString("messages", Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString("messages_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .apply()
        } catch (_: Exception) {
            // Never fall back to storing the conversation unencrypted.
            historyPrefs.edit().remove("messages").remove("messages_iv").apply()
        }
    }

    private fun readApiKey(): String? {
        val encoded = prefs.getString(KEY_CIPHER, null) ?: return null
        val ivEncoded = prefs.getString(KEY_IV, null) ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(),
                GCMParameterSpec(128, Base64.decode(ivEncoded, Base64.NO_WRAP)))
            String(cipher.doFinal(Base64.decode(encoded, Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val store = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }

    companion object {
        private const val KEY_ALIAS = "sevya_gemini_api_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_CIPHER = "api_key_cipher"
        private const val KEY_IV = "api_key_iv"
        private const val KEY_MODEL = "model"
        private const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
        const val NOT_CONNECTED = "AI brain abhi connect nahi hai. AI Setup mein Gemini API key add kijiye."
    }
}
