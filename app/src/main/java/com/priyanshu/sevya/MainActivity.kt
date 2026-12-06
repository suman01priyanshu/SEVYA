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
import android.speech.tts.Voice
import com.google.mlkit.vision.common.InputImage
import com.priyanshu.sevya.ocr.MultiScriptOcr
import com.priyanshu.sevya.agent.AiBrain
import com.priyanshu.sevya.agent.AgentPlanner
import com.priyanshu.sevya.agent.AgentActionExecutor
import com.priyanshu.sevya.agent.Action
import com.priyanshu.sevya.accessibility.SevyaAccessibilityService
import com.priyanshu.sevya.intelligence.InstalledAppCatalog
import com.priyanshu.sevya.intelligence.TaskKind
import com.priyanshu.sevya.intelligence.TaskRouter
import com.priyanshu.sevya.documents.DocumentReader

class MainActivity : Activity() {
    companion object { var visible: MainActivity? = null; private const val REQUEST_OCR_IMAGE = 702; private const val REQUEST_DOCUMENT = 703 }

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
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val cyan = Color.parseColor("#55E7FF")
        val muted = Color.parseColor("#93A9C4")
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(24))
        }
        fun text(t: String, size: Float, color: String) = TextView(this).apply {
            text = t
            textSize = size
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(color))
            setPadding(0, dp(5), 0, dp(5))
            letterSpacing = if (size < 15f) 0.12f else 0.02f
        }.also { box.addView(it) }
        fun styledButton(t: String, action: () -> Unit, primary: Boolean = false): Button {
            return Button(this).apply {
                text = t
                isAllCaps = false
                textSize = 13f
                setTextColor(if (primary) Color.parseColor("#03111D") else cyan)
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (primary) Color.parseColor("#55E7FF") else Color.parseColor("#122538"))
                    if (!primary) setStroke(dp(1), Color.parseColor("#31556C"))
                }
                setPadding(dp(12), dp(4), dp(12), dp(4))
                setOnClickListener { action() }
            }
        }
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        brand.addView(TextView(this).apply {
            text = "SÉVYA"
            textSize = 31f
            letterSpacing = 0.20f
            gravity = Gravity.CENTER
            setTextColor(cyan)
            typeface = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
        })
        brand.addView(TextView(this).apply {
            text = "PRIYANSHU'S ASSISTANT"
            textSize = 10f
            letterSpacing = 0.22f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#D1B779"))
        })
        box.addView(brand, LinearLayout.LayoutParams(-1, dp(66)))
        status = text("●  SYSTEM READY", 12f, "#55E7FF")
        val avatar = HologramAvatarView(this)
        box.addView(avatar, LinearLayout.LayoutParams(dp(270), dp(270)).apply { gravity = Gravity.CENTER })
        text("YOUR PERSONAL AI COMPANION", 10f, "#8CAFC4")
        text("Talk naturally. Ask anything. Get things done.", 13f, "#DDEAF4")

        val primaryRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        primaryRow.addView(styledButton("Start voice", { start() }, true), LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(7) })
        primaryRow.addView(styledButton("Stop", { stop() }), LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(7) })
        box.addView(primaryRow, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(14) })

        val settingsTitle = TextView(this).apply {
            text = "ASSISTANT SETTINGS"
            textSize = 10f
            letterSpacing = 0.16f
            setTextColor(muted)
            setPadding(0, dp(18), 0, dp(7))
        }
        box.addView(settingsTitle)
        fun settingsButton(label: String, action: () -> Unit) {
            val btn = styledButton(label, action)
            box.addView(btn, LinearLayout.LayoutParams(-1, dp(44)).apply { bottomMargin = dp(7) })
        }
        settingsButton("Connect AI Brain  ·  Gemini") { showAiSetup() }
        settingsButton("Read image with OCR") { openImageForOcr() }
        settingsButton("Read PDF / document · PDF, DOCX, TXT") { openDocumentForReading() }
        settingsButton("Read current screen · OCR") { readScreenOcr() }
        settingsButton("Voice & offline speech settings") { showVoiceSetup() }
        settingsButton("Speech language · Hindi / English") { showRecognitionLanguageSetup() }
        settingsButton("Clear conversation memory") { confirmClearMemory() }
        settingsButton("Enable device control  ·  Accessibility") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        settingsButton("Grant microphone and phone permissions") { askPermissions() }
        settingsButton("Enable message notifications access") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }

        val prefs = getSharedPreferences("sevya", MODE_PRIVATE)
        box.addView(Switch(this).apply {
            text = "Read new messages and calls aloud"
            textSize = 13f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("read", false)
            setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean("read", on).apply() }
        }, LinearLayout.LayoutParams(-1, dp(48)))
        val activityLabel = TextView(this).apply {
            text = "CONVERSATION"
            textSize = 10f
            letterSpacing = 0.16f
            setTextColor(muted)
            setPadding(0, dp(16), 0, dp(7))
        }
        box.addView(activityLabel)
        logView = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.START
            setTextColor(Color.parseColor("#EAF6FF"))
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#0D1B2B"))
                setStroke(dp(1), Color.parseColor("#20394C"))
            }
            minHeight = dp(76)
        }
        box.addView(logView, LinearLayout.LayoutParams(-1, -2))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#050B18"), Color.parseColor("#091A2A"), Color.parseColor("#050B18"))
            )
            fitsSystemWindows = true
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(box) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(9), dp(14), dp(14))
            setBackgroundColor(Color.parseColor("#071321"))
        }
        val commandInput = EditText(this).apply {
            hint = "Message SÉVYA or write: task: open YouTube"
            setHintTextColor(Color.parseColor("#7D94A9"))
            setTextColor(Color.WHITE)
            textSize = 14f
            maxLines = 3
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = getDrawable(R.drawable.bg_command)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        }
        composer.addView(commandInput, LinearLayout.LayoutParams(0, dp(52), 1f))
        val send = styledButton("Send", {
            val message = commandInput.text.toString().trim()
            if (message.isNotEmpty()) {
                commandInput.text.clear()
                handle(message)
            }
        }, true)
        composer.addView(send, LinearLayout.LayoutParams(dp(72), dp(48)).apply { marginStart = dp(8) })
        root.addView(composer)
        setContentView(root)
        logView.text = getSharedPreferences("sevya_chat", MODE_PRIVATE).getString("log", "") ?: ""

        tts = TextToSpeech(this) { code ->
            ttsReady = code == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts.language = Locale.forLanguageTag("hi-IN")
                val savedVoice = getSharedPreferences("sevya_voice", MODE_PRIVATE).getString("voice_name", null)
                if (savedVoice != null) tts.voices?.firstOrNull { it.name == savedVoice }?.let { tts.voice = it }
            }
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

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_DOCUMENT && resultCode == RESULT_OK) {
            val documentUri = data?.data ?: return
            readDocument(documentUri)
            return
        }
        if (requestCode != REQUEST_OCR_IMAGE || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
        try {
            val image = InputImage.fromFilePath(this, uri)
            status.text = "READING IMAGE"
            MultiScriptOcr.process(image, { extracted ->
                val text = extracted.trim()
                if (text.isBlank()) say("Image mein readable text nahi mila.")
                else {
                    log("OCR TEXT:\n" + text.take(2500))
                    if (aiBrain.isConfigured()) askAi("Read this extracted image text and help me understand it:\n" + text.take(5000))
                    else say("Image ka text padh liya. Gemini connect karne par main iska meaning bhi samjha sakti hoon. " + text.take(350))
                }
            }, { say("Image OCR nahi ho paaya. Dusri clear image try kijiye.") })
        } catch (_: Exception) {
            say("Image open nahi ho paayi. Gallery se JPG ya PNG choose kijiye.")
        }
    }

    private fun openImageForOcr() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try { startActivityForResult(intent, REQUEST_OCR_IMAGE) }
        catch (_: android.content.ActivityNotFoundException) { say("File picker available nahi hai.") }
    }

    private fun openDocumentForReading() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "text/plain"
            ))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try { startActivityForResult(intent, REQUEST_DOCUMENT) }
        catch (_: android.content.ActivityNotFoundException) { say("File picker available nahi hai.") }
    }

    private fun readDocument(uri: Uri) {
        status.text = "READING DOCUMENT"
        Thread {
            val extracted = try { DocumentReader.read(this, uri) }
            catch (e: Exception) { "ERROR: " + (e.message ?: "Document read nahi ho paaya.") }
            handler.post {
                if (extracted.startsWith("ERROR:")) {
                    say(extracted.removePrefix("ERROR:").trim())
                } else {
                    log("DOCUMENT TEXT:\n" + extracted.take(2500))
                    if (aiBrain.isConfigured()) {
                        askAi("Read and explain this document. Give a clear summary and important points:\n" + extracted.take(6000))
                    } else {
                        say("Document read ho gaya. Gemini connect karne par main iska summary aur meaning bhi samjha sakti hoon. " + extracted.take(350))
                    }
                }
            }
        }.start()
    }

    private fun showVoiceSetup() {
        if (!ttsReady) { say("Voice engine abhi ready nahi hua. Ek baar phir try kijiye."); return }
        val voices = (tts.voices ?: emptySet()).filter { it.locale.language in setOf("hi", "en") }
            .sortedWith(compareBy<Voice>({ if (it.name.contains("female", true) || it.name.contains("woman", true)) 0 else 1 }, { it.locale.language }, { it.name }))
        if (voices.isEmpty()) {
            say("Is phone ke TTS engine mein Hindi ya English voice available nahi hai. Google Speech Services mein voice data install kijiye.")
            return
        }
        val labels = voices.map { it.name + " · " + it.locale.toLanguageTag() + " · " + if (it.isNetworkConnectionRequired) "Online" else "Offline" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose SÉVYA voice")
            .setItems(labels) { _, index ->
                val selected = voices[index]
                if (tts.setVoice(selected) == TextToSpeech.SUCCESS) {
                    getSharedPreferences("sevya_voice", MODE_PRIVATE).edit().putString("voice_name", selected.name).apply()
                    say("Voice update ho gayi. " + selected.locale.displayLanguage + " mein baat kar sakti hoon.")
                } else say("Ye voice select nahi ho paayi.")
            }.setNegativeButton("Cancel", null).show()
    }

    override fun onPause() { visible = null; stop(); super.onPause() }
    override fun onDestroy() {
        unregisterReceiver(smsResult); recognizer?.destroy(); tts.shutdown(); super.onDestroy()
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun askPermissions() = requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO,
        Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE, Manifest.permission.SEND_SMS), 1)

    private fun log(t: String) {
        val updated = (t + "\n\n" + logView.text).take(3000)
        logView.text = updated
        getSharedPreferences("sevya_chat", MODE_PRIVATE).edit().putString("log", updated).apply()
    }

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
        val r = if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else SpeechRecognizer.createSpeechRecognizer(this)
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
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, getSharedPreferences("sevya_voice", MODE_PRIVATE).getString("recognition_language", "hi-IN"))
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true))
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
                val explicitlyAskedForScreen = task.contains("screen", true) ||
                    task.contains("screenshot", true) || task.contains("current display", true) ||
                    task.contains("is page par", true) || task.contains("ye page", true)
                val screenContext = if (explicitlyAskedForScreen) SevyaAccessibilityService.current()?.readVisibleText() else null
                val plan = agentPlanner.plan(task, screenContext)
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
                    confirmDirectAction(action, service)
                }
                return true
            }
            else -> return false
        }
    }

    /** Direct screen-control commands always require a visible confirmation. */
    private fun confirmDirectAction(action: Action, service: SevyaAccessibilityService) {
        val detail = action.text ?: action.direction ?: ""
        val description = when (action.action) {
            Action.TAP -> "Tap screen item: " + detail
            Action.TYPE -> "Type into the currently focused field: " + detail
            Action.SCROLL -> "Scroll " + (action.direction ?: "down")
            Action.PRESS_BACK -> "Press the Android Back button"
            else -> "Run " + action.action
        }
        AlertDialog.Builder(this)
            .setTitle("Confirm device action")
            .setMessage(description + "\n\nSÉVYA will perform this action on the currently open app.")
            .setNegativeButton("Cancel") { _, _ -> say("Action cancel kar diya.") }
            .setPositiveButton("Approve") { _, _ ->
                status.text = "EXECUTING"
                Thread {
                    val result = service.execute(action)
                    handler.post { say(result) }
                }.start()
            }
            .show()
    }

    private fun readScreenOcr() {
        val service = SevyaAccessibilityService.current()
        if (service == null) {
            say("Pehle Settings mein SÉVYA Accessibility permission enable kijiye.")
            return
        }
        status.text = "CAPTURING SCREEN"
        service.captureScreenText { extracted ->
            handler.post {
                if (extracted.isBlank()) say("Screen par readable text nahi mila.")
                else {
                    log("SCREEN OCR:\n" + extracted.take(2500))
                    if (aiBrain.isConfigured()) askAi("Explain the following text read from my current screen:\n" + extracted)
                    else say("Screen ka text padh liya. " + extracted.take(400))
                }
            }
        }
    }


    private fun showRecognitionLanguageSetup() {
        val choices = arrayOf("Hindi (India)", "English (India)")
        val tags = arrayOf("hi-IN", "en-IN")
        val prefs = getSharedPreferences("sevya_voice", MODE_PRIVATE)
        val selected = if (prefs.getString("recognition_language", "hi-IN") == "en-IN") 1 else 0
        AlertDialog.Builder(this).setTitle("Speech recognition language")
            .setSingleChoiceItems(choices, selected) { dialog, which ->
                prefs.edit().putString("recognition_language", tags[which]).apply()
                dialog.dismiss()
                say(if (which == 0) "Hindi speech selected." else "English speech selected.")
            }.setNegativeButton("Cancel", null).show()
    }

    private fun confirmClearMemory() {
        AlertDialog.Builder(this).setTitle("Clear conversation memory?")
            .setMessage("This deletes SÉVYA's saved chat context on this phone. It cannot be undone.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Clear") { _, _ ->
                aiBrain.clearHistory()
                getSharedPreferences("sevya_chat", MODE_PRIVATE).edit().clear().apply()
                logView.text = "Conversation memory cleared."
                say("Conversation memory clear kar di.")
            }.show()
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
                    if (aiBrain.isConfigured()) {
                        online { aiBrain.ask("Connection test: reply briefly in Hinglish that SÉVYA is connected and ready.") }
                    } else say("Gemini API key add kijiye.")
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
