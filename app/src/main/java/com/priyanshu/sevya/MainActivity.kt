package com.priyanshu.sevya

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.telephony.SmsManager
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import org.json.JSONObject
import java.util.*
import com.priyanshu.sevya.agent.AiBrain
import com.priyanshu.sevya.agent.AgentPlanner
import com.priyanshu.sevya.agent.AgentActionExecutor
import com.priyanshu.sevya.agent.Action
import com.priyanshu.sevya.accessibility.SevyaAccessibilityService
import com.priyanshu.sevya.intelligence.InstalledAppCatalog
import com.priyanshu.sevya.intelligence.TaskKind
import com.priyanshu.sevya.intelligence.TaskRouter

class MainActivity : Activity() {
    companion object { var visible: MainActivity? = null }

    private lateinit var status: TextView
    private lateinit var logView: TextView
    private lateinit var tts: TextToSpeech
    private lateinit var aiBrain: AiBrain
    private lateinit var appCatalog: InstalledAppCatalog
    private lateinit var agentPlanner: AgentPlanner
    private val taskRouter = TaskRouter()
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val listenTask = Runnable { listenNow() }
    private var ttsReady = false
    private var active = false
    private var speaking = false
    private var errors = 0
    private var request = 0
    private var lastId = ""
    private var pending: (() -> Unit)? = null

    private val smsResult = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            say(if (resultCode == RESULT_OK) "SMS bhej diya gaya." else "SMS nahi gaya. SIM, balance aur default SMS SIM check kijiye.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        aiBrain = AiBrain(this)
        appCatalog = InstalledAppCatalog(this)
        agentPlanner = AgentPlanner(aiBrain)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 40, 40, 40) }
        fun text(t: String, size: Float, color: String) = TextView(this).apply {
            text = t; textSize = size; gravity = Gravity.CENTER; setTextColor(Color.parseColor(color)); setPadding(0, 12, 0, 12)
        }.also { box.addView(it) }
        fun button(t: String, action: () -> Unit) = Button(this).apply { text = t; setOnClickListener { action() } }.also { box.addView(it) }
        text("S\u00c9VYA", 40f, "#35E0FF")
        text("PRIYANSHU'S ASSISTANT", 13f, "#E8C26A")
        status = text("READY", 20f, "#35E0FF")
        button("Baat shuru karo") { start() }
        button("Stop") { stop() }
        button("AI Brain Setup") { showAiSetup() }
        button("Enable Jarvis device control") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        button("1. Permissions do") { askPermissions() }
        button("2. Message padhne ki access do") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        val prefs = getSharedPreferences("sevya", MODE_PRIVATE)
        box.addView(Switch(this).apply {
            text = "Naye message aur call bol kar batao"; setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("read", false)
            setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean("read", on).apply() }
        })
        logView = text("", 16f, "#EAF6FF")
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#061238"))
            fitsSystemWindows = true
        }
        val scroll = ScrollView(this).apply { addView(box) }
        root.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 10, 18, 16)
        }
        val commandInput = EditText(this).apply {
            hint = "SEVYA se kuch bhi poochhein..."
            setHintTextColor(Color.parseColor("#8DA5C8"))
            setTextColor(Color.WHITE)
            textSize = 15f
            maxLines = 3
            setPadding(18, 10, 18, 10)
            background = getDrawable(R.drawable.bg_command)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        }
        composer.addView(commandInput, LinearLayout.LayoutParams(0, 52, 1f))
        val send = Button(this).apply {
            text = "Send"
            setOnClickListener {
                val message = commandInput.text.toString().trim()
                if (message.isNotEmpty()) {
                    commandInput.text.clear()
                    handle(message)
                }
            }
        }
        composer.addView(send)
        val power = ImageButton(this).apply {
            setImageResource(R.drawable.ic_power)
            contentDescription = "Stop SEVYA"
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(Color.parseColor("#35E0FF"))
            setPadding(12, 12, 12, 12)
            setOnClickListener { stop(); log("SEVYA stopped.") }
        }
        composer.addView(power, LinearLayout.LayoutParams(52, 52))
        root.addView(composer)
        setContentView(root)

        tts = TextToSpeech(this) { code ->
            ttsReady = code == TextToSpeech.SUCCESS
            if (ttsReady) tts.language = Locale("hi", "IN")
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { finished(id ?: "") }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { finished(id ?: "") }
        })
        val filter = IntentFilter("com.priyanshu.sevya.SMS_SENT")
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(smsResult, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(smsResult, filter)
    }

    override fun onResume() { super.onResume(); visible = this }
    override fun onPause() { visible = null; stop(); super.onPause() }
    override fun onDestroy() {
        unregisterReceiver(smsResult); recognizer?.destroy(); tts.shutdown(); super.onDestroy()
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun askPermissions() = requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO,
        Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE, Manifest.permission.SEND_SMS), 1)

    private fun log(t: String) { logView.text = (t + "\n\n" + logView.text).take(3000) }

    private fun start() {
        if (!granted(Manifest.permission.RECORD_AUDIO)) { askPermissions(); return }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { say("Is phone par voice recognition nahi mila."); return }
        active = true; errors = 0
        say("Ji Priyanshu, boliye.")
    }

    private fun stop() {
        request++; active = false; speaking = false; pending = null; lastId = ""
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        if (ttsReady) tts.stop()
        status.text = "READY"
    }

    fun say(t: String) {
        log("SEVYA: " + t)
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        if (!ttsReady) { next(300); return }
        speaking = true; status.text = "SPEAKING"
        lastId = UUID.randomUUID().toString()
        if (tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, lastId) != TextToSpeech.SUCCESS) { speaking = false; next(300) }
    }

    fun incoming(t: String) { if (pending == null) say(t) else log(t) }

    private fun finished(id: String) {
        handler.post { if (id == lastId) { speaking = false; next(400) } }
    }

    private fun next(delay: Long) {
        handler.removeCallbacks(listenTask)
        if (active) handler.postDelayed(listenTask, delay) else status.text = "READY"
    }

    private fun listenNow() {
        if (!active || speaking) return
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) { status.text = "LISTENING" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() { status.text = "THINKING" }
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(type: Int, p: Bundle?) {}
            override fun onResults(results: Bundle?) {
                errors = 0
                val said = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (said == null) next(500) else handle(said)
            }
            override fun onError(error: Int) {
                errors++
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS || errors > 8) {
                    log("Sunna band hua (error " + error + "). Dobara Baat shuru karo dabaiye.")
                    stop()
                } else next(800)
            }
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"))
    }

    private fun handle(raw: String) {
        log("Aap: " + raw)
        val t = raw.trim().replace(Regex("^(suno )?(sevya|seva|savya|sevia|sewa)\\b[ ,]*", RegexOption.IGNORE_CASE), "")
        val low = t.lowercase().trim()
        if (low in listOf("stop", "ruko", "band karo", "bas")) { stop(); return }
        val action = pending
        if (action != null) {
            pending = null
            if (low in listOf("haan", "han", "ha", "haa", "yes", "haan karo", "yes karo")) action() else say("Theek hai, cancel kar diya.")
            return
        }
        if (low.startsWith("task:") || low.startsWith("do task ") || low.startsWith("perform task ")) {
            val requestText = when { low.startsWith("task:") -> t.substringAfter(":"); low.startsWith("do task ") -> t.removePrefix("do task "); else -> t.removePrefix("perform task ") }
            requestAgentPlan(requestText.trim())
            return
        }
        val messageMatch = Regex("^(.+?) ko (?:sms|message|msg) (?:bhejo|likho|karo)(?: ki)? ?(.*)$", RegexOption.IGNORE_CASE).find(t)
        val callMatch = Regex("^(.+?) ko (?:call|phone)(?: karo| lagao| lagaon)?$").find(low) ?: Regex("^call (.+)$").find(low)
        if (dispatchAgentCommand(t)) return
        when {
            low.isEmpty() -> say("Ji Priyanshu.")
            low.contains("whatsapp") -> say("WhatsApp bhejna abhi bana nahi hai.")
            low.contains("instagram") -> instagram(low)
            messageMatch != null -> sms(messageMatch.groupValues[1], messageMatch.groupValues[2])
            callMatch != null -> call(callMatch.groupValues[1])
            low.contains("time") || low.contains("kitne baje") -> say("Abhi " + SimpleDateFormat("h:mm a", Locale.US).format(Date()) + " hua hai.")
            low.contains("battery") -> say("Battery " + getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + " percent hai.")
            low.contains("kaise ho") -> say("Main theek hoon Priyanshu. Aap bataiye, kya karna hai?")
            low.contains("mausam") || low.contains("weather") -> weather(low)
            low.contains("news") || low.contains("khabar") -> open("https://news.google.com/search?q=" + Uri.encode(low))
            low.startsWith("google ") -> open("https://www.google.com/search?q=" + Uri.encode(low.removePrefix("google ")))
            low.startsWith("search ") -> wiki(low.removePrefix("search ").removeSuffix(" karo"))
            low.endsWith(" search karo") -> wiki(low.removeSuffix(" search karo"))
            low.endsWith(" kya hai") || low.endsWith(" kaun hai") -> wiki(low.removeSuffix(" kya hai").removeSuffix(" kaun hai"))
            else -> askAi(t)
        }
    }


    /** Runs deterministic user-spoken commands; arbitrary LLM plans are not auto-executed. */
    private fun requestAgentPlan(task: String) {
        if (task.isBlank()) { say("Task ko thoda clearly bataiye."); return }
        if (!aiBrain.isConfigured()) { say("Pehle AI Brain Setup mein Gemini API key add kijiye."); return }
        val mine = ++request
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        status.text = "PLANNING"
        Thread {
            try {
                val plan = agentPlanner.plan(task)
                handler.post { if (mine == request) confirmAgentPlan(plan.actions) }
            } catch (e: Exception) {
                handler.post { if (mine == request) say("Safe task plan nahi ban paaya: " + (e.message ?: "try again")) }
            }
        }.start()
    }

    private fun confirmAgentPlan(actions: List<Action>) {
        val lines = actions.mapIndexed { index, action ->
            val detail = action.label ?: action.text ?: action.direction ?: action.packageName ?: ""
            (index + 1).toString() + ". " + action.action + if (detail.isBlank()) "" else " — " + detail
        }
        AlertDialog.Builder(this)
            .setTitle("SÉVYA action plan")
            .setMessage(lines.joinToString("\n") + "\n\nOnly continue if these actions look correct.")
            .setNegativeButton("Cancel") { _, _ -> say("Task cancel kar diya.") }
            .setPositiveButton("Approve & run") { _, _ ->
                status.text = "EXECUTING"
                Thread {
                    val result = AgentActionExecutor({ SevyaAccessibilityService.current() }, { appCatalog.find(it)?.packageName }).execute(actions)
                    handler.post { say(result) }
                }.start()
            }.show()
    }

    private fun dispatchAgentCommand(input: String): Boolean {
        val routed = taskRouter.route(input)
        when (routed.kind) {
            TaskKind.OPEN_APP -> {
                val app = appCatalog.find(routed.appQuery.orEmpty())
                if (app == null) say("Is naam ka installed app nahi mila.")
                else {
                    val launch = packageManager.getLaunchIntentForPackage(app.packageName)
                    if (launch == null) say(app.label + " open nahi ho paaya.")
                    else {
                        stop()
                        startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        log("SÉVYA: " + app.label + " opened.")
                    }
                }
                return true
            }
            TaskKind.SCREEN_READ -> {
                val service = SevyaAccessibilityService.current()
                say(service?.readVisibleText() ?: "Pehle Settings mein SÉVYA device control accessibility permission enable kijiye.")
                return true
            }
            TaskKind.SCREEN_TAP, TaskKind.SCREEN_TYPE, TaskKind.SCROLL, TaskKind.NAVIGATE_BACK -> {
                val service = SevyaAccessibilityService.current()
                if (service == null) {
                    say("Pehle Settings mein SÉVYA device control accessibility permission enable kijiye.")
                } else {
                    val action = when (routed.kind) {
                        TaskKind.SCREEN_TAP -> Action(Action.TAP, text = routed.target)
                        TaskKind.SCREEN_TYPE -> Action(Action.TYPE, text = routed.target)
                        TaskKind.SCROLL -> Action(Action.SCROLL, direction = if (routed.target.orEmpty().contains("up") || routed.target.orEmpty().contains("upar")) "up" else "down")
                        else -> Action(Action.PRESS_BACK)
                    }
                    say(service.execute(action))
                }
                return true
            }
            else -> return false
        }
    }
    private fun showAiSetup() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 12, 32, 0)
        }
        val keyInput = EditText(this).apply {
            hint = if (aiBrain.isConfigured()) "API key saved (blank = keep current)" else "Gemini API key"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        val modelInput = EditText(this).apply {
            setText(aiBrain.model())
            hint = "Gemini model"
            setSingleLine(true)
        }
        panel.addView(TextView(this).apply { text = "Gemini API key (encrypted on this phone)" })
        panel.addView(keyInput)
        panel.addView(TextView(this).apply { text = "Model name" })
        panel.addView(modelInput)
        AlertDialog.Builder(this)
            .setTitle("SÉVYA AI Brain")
            .setMessage("Free-tier access depends on Google's current limits. Your key stays in Android Keystore-encrypted app storage.")
            .setView(panel)
            .setPositiveButton("Save") { _, _ ->
                try {
                    val entered = keyInput.text.toString().trim()
                    if (entered.isNotEmpty()) aiBrain.saveApiKey(entered)
                    aiBrain.saveModel(modelInput.text.toString())
                    say(if (aiBrain.isConfigured()) "AI setup save ho gaya. Ab mujhse kuch bhi poochhiye." else "Gemini API key add kijiye.")
                } catch (e: Exception) {
                    say("AI setup save nahi hua. Model name aur key check kijiye.")
                }
            }
            .setNeutralButton("Remove key") { _, _ ->
                aiBrain.clearApiKey()
                say("Saved Gemini key remove kar di.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun askAi(message: String) {
        if (!aiBrain.isConfigured()) {
            say("Is sawaal ka jawab dene ke liye pehle AI Brain Setup mein free Gemini API key add kijiye.")
            return
        }
        online { aiBrain.ask(message) }
    }

    private fun open(url: String) {
        stop()
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (e: ActivityNotFoundException) { say("Browser nahi mila.") }
    }

    private fun fetch(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "SevyaAssistant/0.2 (personal Android app)")
        try { return JSONObject(c.inputStream.bufferedReader().use { it.readText() }) }
        finally { c.disconnect() }
    }

    private fun online(work: () -> String) {
        val mine = ++request
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        speaking = true
        status.text = "SEARCHING"
        Thread {
            val answer = try { work() } catch (e: Exception) { "Internet se jaankari nahi mil paayi. Connection check kijiye." }
            handler.post { if (mine == request) say(answer) }
        }.start()
    }

    private fun wiki(query: String) = online {
        val result = fetch("https://en.wikipedia.org/w/api.php?action=query&format=json&generator=search&gsrlimit=1&prop=extracts&exintro=1&explaintext=1&exsentences=2&gsrsearch=" + Uri.encode(query))
        val pages = result.optJSONObject("query")?.optJSONObject("pages")
        if (pages == null) "Wikipedia par kuch nahi mila. Google bolkar search kijiye."
        else {
            val page = pages.getJSONObject(pages.keys().next())
            "Wikipedia ke hisaab se, " + page.getString("title") + ": " + page.optString("extract").take(500)
        }
    }

    private fun weather(command: String) {
        val skip = setOf("mausam", "weather", "ka", "ki", "ke", "in", "of", "the", "batao", "aaj", "kaisa", "hai", "kya", "mein", "me", "today")
        val city = command.split(" ").filter { it.isNotBlank() && it !in skip }.joinToString(" ")
        if (city.isEmpty()) { say("Shehar ka naam bhi boliye, jaise: Delhi ka mausam."); return }
        online {
            val places = fetch("https://geocoding-api.open-meteo.com/v1/search?count=1&name=" + Uri.encode(city)).optJSONArray("results")
            if (places == null) city + " naam ki jagah nahi mili."
            else {
                val place = places.getJSONObject(0)
                val now = fetch("https://api.open-meteo.com/v1/forecast?current=temperature_2m,relative_humidity_2m&latitude=" +
                    place.getDouble("latitude") + "&longitude=" + place.getDouble("longitude")).getJSONObject("current")
                place.getString("name") + " mein abhi " + now.getDouble("temperature_2m") + " degree Celsius hai, humidity " +
                    now.getInt("relative_humidity_2m") + " percent. Data Open Meteo se."
            }
        }
    }

    private fun instagram(command: String) {
        val skip = setOf("instagram", "kholo", "open", "par", "pe", "karo", "profile", "ki", "ka", "search", "dikhao", "on")
        val words = command.split(" ").filter { it.isNotBlank() && it !in skip }
        if (words.size > 1 || (words.size == 1 && !words[0].matches(Regex("[a-z0-9._]+")))) {
            say("Profile ke liye exact username boliye, jaise: instagram par username kholo.")
            return
        }
        val page = Uri.parse("https://www.instagram.com/" + (words.firstOrNull()?.plus("/") ?: ""))
        stop()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, page).setPackage("com.instagram.android"))
        } catch (e: ActivityNotFoundException) {
            say("Instagram app nahi khul paayi.")
        }
    }

    private fun contact(name: String): Pair<String, String>? {
        if (!granted(Manifest.permission.READ_CONTACTS)) { say("Pehle contacts ki permission dijiye."); return null }
        val found = LinkedHashMap<String, String>()
        contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
            Phone.DISPLAY_NAME + " LIKE ?", arrayOf("%" + name.trim() + "%"), Phone.IS_SUPER_PRIMARY + " DESC")?.use {
            while (it.moveToNext()) {
                val n = it.getString(0) ?: continue
                val number = it.getString(1) ?: continue
                if (n !in found) found[n] = number
            }
        }
        val exact = found.entries.firstOrNull { it.key.equals(name.trim(), true) }
        if (exact != null) return exact.key to exact.value
        if (found.size == 1) return found.entries.first().toPair()
        say(if (found.isEmpty()) name + " naam ka contact nahi mila."
            else "Kai contacts mile: " + found.keys.take(3).joinToString(", ") + ". Poora naam lekar dobara boliye.")
        return null
    }

    private fun lastDigits(number: String) = number.filter { it.isDigit() }.takeLast(4).toList().joinToString(" ")

    private fun call(name: String) {
        val (n, number) = contact(name) ?: return
        if (!granted(Manifest.permission.CALL_PHONE)) { say("Pehle phone ki permission dijiye."); return }
        pending = {
            stop()
            startActivity(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null)))
        }
        say(n + ", number ke aakhri ank " + lastDigits(number) + ". Call karoon? Haan ya nahi.")
    }

    private fun sms(name: String, body: String) {
        if (body.isBlank()) { say("Message ke saath poora boliye, jaise: " + name + " ko message bhejo ki main aa raha hoon."); return }
        val (n, number) = contact(name) ?: return
        if (!granted(Manifest.permission.SEND_SMS)) { say("Pehle SMS ki permission dijiye."); return }
        pending = {
            try {
                @Suppress("DEPRECATION")
                val manager = if (Build.VERSION.SDK_INT >= 31) getSystemService(SmsManager::class.java) else SmsManager.getDefault()
                val parts = manager.divideMessage(body)
                val done = PendingIntent.getBroadcast(this, 0, Intent("com.priyanshu.sevya.SMS_SENT").setPackage(packageName), PendingIntent.FLAG_IMMUTABLE)
                val sent = ArrayList<PendingIntent?>()
                for (i in parts.indices) sent.add(if (i == parts.size - 1) done else null)
                @Suppress("UNCHECKED_CAST")
                manager.sendMultipartTextMessage(number, null, parts, sent as ArrayList<PendingIntent>, null)
                say("Bhej rahi hoon.")
            } catch (e: Exception) {
                say("SMS nahi bhej paayi.")
            }
        }
        say(n + ", number ke aakhri ank " + lastDigits(number) + ". Message: " + body + ". Bhejoon? Haan ya nahi.")
    }
}
