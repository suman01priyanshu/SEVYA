package com.priyanshu.sevya

import android.Manifest
import android.app.TimePickerDialog
import android.app.AlertDialog
import android.app.Dialog
import android.app.PendingIntent
import android.content.*
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.*
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.OpenableColumns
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
import com.priyanshu.sevya.agent.AiContext
import com.priyanshu.sevya.agent.AiReply
import com.priyanshu.sevya.agent.ToolCalls
import com.priyanshu.sevya.agent.AgentPlanner
import com.priyanshu.sevya.agent.AgentActionExecutor
import com.priyanshu.sevya.agent.Action
import com.priyanshu.sevya.accessibility.SevyaAccessibilityService
import com.priyanshu.sevya.intelligence.Devanagari
import com.priyanshu.sevya.intelligence.InstalledAppCatalog
import com.priyanshu.sevya.intelligence.NameKey
import com.priyanshu.sevya.intelligence.QuickCommand
import com.priyanshu.sevya.intelligence.QuickCommands
import com.priyanshu.sevya.intelligence.TaskKind
import com.priyanshu.sevya.intelligence.TaskRouter
import com.priyanshu.sevya.documents.DocumentReader
import com.priyanshu.sevya.agent.SensitiveActions
import com.priyanshu.sevya.ui.ChatLog
import com.priyanshu.sevya.ui.ChatMessage
import com.priyanshu.sevya.ui.DemoData
import com.priyanshu.sevya.ui.RecentActivity
import com.priyanshu.sevya.ui.RecentItem
import com.priyanshu.sevya.ui.Screen
import com.priyanshu.sevya.ui.SevyaApp
import com.priyanshu.sevya.ui.UiActions
import com.priyanshu.sevya.ui.UiState
import com.priyanshu.sevya.ui.WeatherCodes
import com.priyanshu.sevya.ui.WeatherParser
import com.priyanshu.sevya.ui.WeatherUi
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    companion object {
        var visible: MainActivity? = null
        private const val REQUEST_OCR_IMAGE = 702
        private const val REQUEST_DOCUMENT = 703
        private const val MAX_MESSAGES = 120
        private const val THINKING = "…"
    }

    /** The text shown in the status pill; the screens read it from [UiState]. */
    private var status: String
        get() = UiState.status.value
        set(value) { UiState.status.value = value }
    private val liveStatusMonitor = LiveStatusMonitor()
    private var demoMode = false
    private lateinit var tts: TextToSpeech
    private lateinit var aiBrain: AiBrain
    private lateinit var phone: PhoneActions
    private lateinit var appCatalog: InstalledAppCatalog
    private lateinit var agentPlanner: AgentPlanner
    private val taskRouter = TaskRouter()
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private val listenTask = Runnable { listenNow() }
    private var ttsReady = false
    private var active = false
        set(value) { field = value; UiState.voiceOn.value = value }
    private var speaking = false
    private var errors = 0
    private var request = 0
    /** Utterances handed to the speech engine that have not finished yet, with their length in characters. */
    private val activeSpeech = LinkedHashMap<String, Int>()
    private var streamingAnswer = false
    private var spokenUpTo = 0
    private var useOnDevice = false
    private var userVoice: Voice? = null
    private var hindiVoice: Voice? = null
    private var englishVoice: Voice? = null
    private val speechWatchdog = Runnable {
        // The engine never said it finished: do not leave SÉVYA stuck "speaking" and deaf.
        activeSpeech.clear()
        if (ttsReady) tts.stop()
        if (!streamingAnswer) { speaking = false; next(300) }
    }
    private var pending: (() -> Unit)? = null

    private val smsResult = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            say(if (resultCode == RESULT_OK) "SMS bhej diya gaya." else "SMS nahi gaya. SIM, balance aur default SMS SIM check kijiye.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        aiBrain = AiBrain(this)
        phone = PhoneActions(this)
        appCatalog = InstalledAppCatalog(this)
        agentPlanner = AgentPlanner(aiBrain)
        UiState.aiReady.value = aiBrain.isConfigured()
        UiState.muted.value = getSharedPreferences("sevya_voice", MODE_PRIVATE).getBoolean("muted", false)
        loadSavedConversation()
        refreshRecent()
        applyLaunchIntent(intent)

        val actions = UiActions(
            toggleVoice = { if (active) stop() else start() },
            send = { handle(it) },
            replay = { replay(it) },
            toggleMute = { toggleMute() },
            attach = { showAttachMenu() },
            openImage = { openImageForOcr() },
            openPdf = { openDocumentForReading(pdfOnly = true) },
            openDocument = { openDocumentForReading() },
            readScreen = { readScreenOcr() },
            phoneControl = { showPhoneControl() },
            callSms = { showCallSmsMenu() },
            reminders = { showReminderDialog() },
            tools = { showToolsScreen() },
            settings = { showSettingsScreen() },
            menu = { showSettingsMenu() },
            history = { showRecentActivity() },
            changeCity = { showDashboardWeatherCityDialog() },
            refreshWeather = { refreshDashboardWeather(force = true) }
        )
        setContent { SevyaApp(actions) }

        tts = TextToSpeech(this) { code ->
            ttsReady = code == TextToSpeech.SUCCESS
            if (ttsReady) chooseVoices()
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { handler.post { if (id != null && activeSpeech.containsKey(id)) armWatchdog() } }
            override fun onDone(id: String?) { finished(id ?: "") }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { finished(id ?: "") }
        })
        val filter = IntentFilter("com.priyanshu.sevya.SMS_SENT")
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(smsResult, filter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(smsResult, filter)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun screenButton(caption: String, action: () -> Unit): Button =
        Button(this).apply {
            text = caption
            isAllCaps = false
            textSize = 13f
            minHeight = 0
            minimumHeight = dp(46)
            setPadding(dp(14), dp(7), dp(14), dp(7))
            setTextColor(Color.parseColor("#55E7FF"))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#102337"))
                setStroke(dp(1), Color.parseColor("#294B63"))
            }
            setOnClickListener { action() }
        }

    private fun showSectionScreen(title: String, subtitle: String, content: LinearLayout.() -> Unit) {
        val dialog = Dialog(this)
        val shell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(14))
            setBackgroundColor(Color.parseColor("#050B18"))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(TextView(this).apply {
            text = title
            textSize = 23f
            setTextColor(Color.parseColor("#55E7FF"))
            setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        })
        titles.addView(TextView(this).apply {
            text = subtitle
            textSize = 11f
            setTextColor(Color.parseColor("#8CA5BC"))
        })
        header.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(screenButton("Close") { dialog.dismiss() })
        shell.addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.content()
        scroll.addView(body)
        shell.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        dialog.setContentView(shell)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.parseColor("#050B18")))
        dialog.show()
        dialog.window?.setLayout(-1, -1)
    }

    private fun addScreenAction(parent: LinearLayout, title: String, description: String, action: () -> Unit) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#0D1B2B"))
                setStroke(dp(1), Color.parseColor("#203D52"))
            }
            setOnClickListener { action() }
        }
        card.addView(TextView(this).apply {
            text = title
            textSize = 15f
            setTextColor(Color.WHITE)
            setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        })
        card.addView(TextView(this).apply {
            text = description
            textSize = 11f
            setTextColor(Color.parseColor("#8CA5BC"))
            setPadding(0, dp(4), 0, 0)
        })
        parent.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
    }

    private fun showToolsScreen() {
        showSectionScreen("SÉVYA Tools", "Read, inspect and control with permission") {
            addScreenAction(this, "Read an image", "Extract text from a photo using OCR") { openImageForOcr() }
            addScreenAction(this, "Read PDF / document", "Open PDF, DOCX or text files") { openDocumentForReading() }
            addScreenAction(this, "Read current screen", "Read text using the enabled Accessibility service") { readScreenOcr() }
            addScreenAction(this, "Live weather", "Current conditions and a 3-day forecast") { showDashboardWeatherCityDialog() }
            addScreenAction(this, "Installed apps", "Browse apps available to launch") { showInstalledApps() }
            addScreenAction(this, "Call a contact", "Choose a contact; confirmation is required") { showCallDialog() }
            addScreenAction(this, "Send an SMS", "Review recipient and message before sending") { showSmsDialog() }
            addScreenAction(this, "Battery status", "Read the phone's current battery level") {
                val level = getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                say("Battery " + level + " percent hai.")
            }
        }
    }

    private fun showSettingsScreen() {
        showSectionScreen("Settings", "Configure SÉVYA on this device") {
            addScreenAction(this, "Device readiness", "Check AI, microphone, voice, offline speech and permissions") { showDeviceReadiness() }
            addScreenAction(this, "AI Brain · Gemini", "Add or update your Gemini API key") { showAiSetup() }
            addScreenAction(this, "Voice & offline speech", "Choose an installed Hindi or English voice") { showVoiceSetup() }
            addScreenAction(this, "Speech recognition language", "Switch between Hindi and English") { showRecognitionLanguageSetup() }
            addScreenAction(this, "Accessibility device control", "Open Android settings to enable SÉVYA") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            addScreenAction(this, "App permissions", "Microphone, contacts, calls and SMS") { askPermissions() }
            addScreenAction(this, "Notification access", "Allow SÉVYA to read selected notifications") {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            addScreenAction(this, "Message and call announcements", "Toggle spoken notification reading") {
                val prefs = getSharedPreferences("sevya", MODE_PRIVATE)
                val enabled = !prefs.getBoolean("read", false)
                prefs.edit().putBoolean("read", enabled).apply()
                say(if (enabled) "Message reading enabled." else "Message reading disabled.")
            }
            addScreenAction(this, "Conversation memory", "Clear saved chat context from this phone") { confirmClearMemory() }
            addScreenAction(this, "Recent activity", "View or clear the local activity list") { showRecentActivity() }
        }
    }

    private fun showDeviceReadiness() {
        val notificationListeners = Settings.Secure.getString(
            contentResolver, "enabled_notification_listeners"
        ).orEmpty()
        val notificationEnabled = notificationListeners.split(':').any { entry ->
            ComponentName.unflattenFromString(entry)?.packageName == packageName
        }
        val micGranted = granted(Manifest.permission.RECORD_AUDIO)
        val accessibilityEnabled = SevyaAccessibilityService.isEnabled()
        val onDeviceSpeech = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        val currentVoice = if (::tts.isInitialized && ttsReady) tts.voice else null
        val voiceStatus = when {
            currentVoice == null -> "Not ready"
            currentVoice.isNetworkConnectionRequired -> "Available · network required"
            else -> "Available · offline voice"
        }
        val rows = listOf(
            "Gemini AI: " + if (aiBrain.isConfigured()) "API key saved" else "Not connected · add your API key",
            "Microphone: " + if (micGranted) "Permission granted" else "Permission needed",
            "Accessibility control: " + if (accessibilityEnabled) "Connected" else "Not enabled or service not connected",
            "Speech recognition: " + if (onDeviceSpeech) "On-device recognition supported" else "On-device recognition unavailable · system service may use network",
            "Text-to-speech: " + if (ttsReady) voiceStatus else "Voice engine starting or unavailable",
            "Notification access: " + if (notificationEnabled) "Enabled" else "Not enabled",
            "Calls: " + if (granted(Manifest.permission.CALL_PHONE)) "Permission granted" else "Permission needed",
            "SMS: " + if (granted(Manifest.permission.SEND_SMS)) "Permission granted" else "Permission needed"
        )
        AlertDialog.Builder(this)
            .setTitle("SÉVYA · Device readiness")
            .setMessage(rows.joinToString("\n\n"))
            .setPositiveButton("Open permissions") { _, _ -> askPermissions() }
            .setNeutralButton("Accessibility") { _, _ -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            .setNegativeButton("Close", null)
            .show()
    }

    /** Debug helpers for checking the layout: `--es sevya_screen chat`, `--es sevya_demo 1`. */
    private fun applyLaunchIntent(launch: Intent?) {
        if (launch == null) return
        when (launch.getStringExtra("sevya_screen")) {
            "chat" -> UiState.screen.value = Screen.CHAT
            "home" -> UiState.screen.value = Screen.HOME
        }
        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (debuggable && launch.getStringExtra("sevya_demo") == "1") {
            demoMode = true
            val now = System.currentTimeMillis()
            UiState.messages.clear()
            UiState.messages.addAll(DemoData.messages(now))
            UiState.weather.value = DemoData.weather(now)
            UiState.recent.clear()
            UiState.recent.add(RecentItem("Mass_Transfer.pdf", "Read · 2 min ago"))
            UiState.aiReady.value = true
        }
    }

    private fun showAttachMenu() {
        AlertDialog.Builder(this).setTitle("Attach")
            .setItems(arrayOf("Image (read text)", "PDF / document")) { _, which ->
                if (which == 0) openImageForOcr() else openDocumentForReading()
            }.setNegativeButton("Close", null).show()
    }

    private fun showCallSmsMenu() {
        AlertDialog.Builder(this).setTitle("Calls & SMS")
            .setItems(arrayOf("Call a contact", "Send an SMS")) { _, which ->
                if (which == 0) showCallDialog() else showSmsDialog()
            }.setNegativeButton("Close", null).show()
    }

    private fun showPhoneControl() {
        val items = arrayOf("Open an app", "Do a task with AI…", "Scroll down", "Scroll up", "Go back", "Accessibility settings")
        val enabled = SevyaAccessibilityService.current() != null
        AlertDialog.Builder(this)
            .setTitle(if (enabled) "Phone control" else "Phone control · accessibility is off")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showInstalledApps()
                    1 -> promptForTask()
                    2, 3, 4 -> {
                        val service = SevyaAccessibilityService.current()
                        if (service == null) {
                            say("Pehle Settings mein SÉVYA device control accessibility permission enable kijiye.")
                        } else {
                            confirmDirectAction(when (which) {
                                2 -> Action(Action.SCROLL, direction = "down")
                                3 -> Action(Action.SCROLL, direction = "up")
                                else -> Action(Action.PRESS_BACK)
                            }, service)
                        }
                    }
                    5 -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }.setNegativeButton("Close", null).show()
    }

    private fun promptForTask() {
        val field = EditText(this).apply { hint = "e.g. open Settings and turn on Wi-Fi"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Do a task")
            .setMessage("SÉVYA plans the steps and asks you to approve them before running.")
            .setView(field).setNegativeButton("Cancel", null)
            .setPositiveButton("Plan it") { _, _ ->
                val task = field.text.toString().trim()
                if (task.isNotBlank()) { log("Aap: task: " + task); requestAgentPlan(task) } else say("Task likhiye.")
            }.show()
    }

    private fun showReminderDialog() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val minutesField = EditText(this).apply {
            hint = "Minutes from now, e.g. 10"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
        }
        val noteField = EditText(this).apply { hint = "What should I remind you about?"; setSingleLine(true) }
        panel.addView(minutesField)
        panel.addView(noteField)
        AlertDialog.Builder(this).setTitle("Reminder")
            .setMessage("Phone ke clock app mein timer ya alarm set hoga.")
            .setView(panel)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Pick a time") { _, _ -> pickAlarmTime(noteField.text.toString().trim()) }
            .setPositiveButton("Set timer") { _, _ ->
                val minutes = minutesField.text.toString().trim().toIntOrNull()
                if (minutes == null || minutes <= 0) say("Kitne minute baad yaad dilaoon? Number likhiye.")
                else setTimer(minutes.coerceAtMost(1440), noteField.text.toString().trim())
            }.show()
    }

    private fun setTimer(minutes: Int, note: String) = say(phone.timer(minutes * 60, note))

    private fun pickAlarmTime(note: String) {
        val now = Calendar.getInstance()
        TimePickerDialog(this, { _, hour, minute -> setAlarm(hour, minute, note) },
            now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), false).show()
    }

    private fun setAlarm(hour: Int, minute: Int, note: String) = say(phone.alarm(hour, minute, note))

    private fun showInstalledApps() {
        val apps = appCatalog.listLaunchableApps()
        if (apps.isEmpty()) { say("Installed apps ki list nahi mil paayi."); return }
        AlertDialog.Builder(this).setTitle("Open an app")
            .setItems(apps.map { it.label }.toTypedArray()) { _, which ->
                val selected = apps[which]
                val launch = packageManager.getLaunchIntentForPackage(selected.packageName)
                if (launch == null) say(selected.label + " open nahi ho paaya.")
                else startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.setNegativeButton("Close", null).show()
    }

    private fun showCallDialog() {
        val field = EditText(this).apply { hint = "Contact name"; setSingleLine(true) }
        AlertDialog.Builder(this).setTitle("Call a contact")
            .setMessage("Contact ka naam likhiye. Call se pehle SÉVYA confirmation maangegi.")
            .setView(field).setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                val name = field.text.toString().trim()
                if (name.isNotBlank()) handle("call $name") else say("Contact ka naam likhiye.")
            }.show()
    }

    private fun showSmsDialog() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 8, 28, 0)
        }
        val contactField = EditText(this).apply { hint = "Contact name"; setSingleLine(true) }
        val messageField = EditText(this).apply { hint = "Message"; minLines = 2; maxLines = 4 }
        panel.addView(contactField)
        panel.addView(messageField)
        AlertDialog.Builder(this).setTitle("Send an SMS")
            .setMessage("SMS bhejne se pehle SÉVYA recipient aur message confirm karegi.")
            .setView(panel).setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ ->
                val name = contactField.text.toString().trim()
                val body = messageField.text.toString().trim()
                if (name.isNotBlank() && body.isNotBlank()) handle(name + " ko sms bhejo ki " + body)
                else say("Contact aur message dono likhiye.")
            }.show()
    }

    private fun showToolsMenu() {
        val tools = arrayOf("Read an image", "Read PDF / document", "Read current screen", "Check weather", "Battery status", "Current time")
        AlertDialog.Builder(this).setTitle("SÉVYA tools")
            .setItems(tools) { _, which ->
                when (which) {
                    0 -> openImageForOcr()
                    1 -> openDocumentForReading()
                    2 -> readScreenOcr()
                    3 -> showWeatherCityDialog()
                    4 -> say("Battery " + getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + " percent hai.")
                    5 -> say("Abhi " + SimpleDateFormat("h:mm:ss a", Locale.US).format(Date()) + " hua hai.")
                }
            }.setNegativeButton("Close", null).show()
    }

    private fun showWeatherCityDialog() {
        val cityInput = EditText(this).apply {
            hint = "Enter city, e.g. Ludhiana"
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("Live weather")
            .setMessage("Weather data is fetched online from Open-Meteo. Enter a city to look it up.")
            .setView(cityInput)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Check") { _, _ ->
                val city = cityInput.text.toString().trim()
                if (city.isNotBlank()) weather("weather $city")
                else say("Weather ke liye city ka naam dijiye.")
            }.show()
    }

    private fun showSettingsMenu() {
        val items = arrayOf(
            "Connect AI Brain · Gemini",
            "Voice & offline speech settings",
            "Speech language · Hindi / English",
            "Enable device control · Accessibility",
            "Grant microphone and phone permissions",
            "Enable message notifications access",
            "Read new messages and calls aloud",
            "Clear conversation memory"
        )
        AlertDialog.Builder(this)
            .setTitle("SÉVYA settings")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showAiSetup()
                    1 -> showVoiceSetup()
                    2 -> showRecognitionLanguageSetup()
                    3 -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    4 -> askPermissions()
                    5 -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    6 -> {
                        val prefs = getSharedPreferences("sevya", MODE_PRIVATE)
                        val enabled = !prefs.getBoolean("read", false)
                        prefs.edit().putBoolean("read", enabled).apply()
                        Toast.makeText(this, if (enabled) "Message reading enabled" else "Message reading disabled", Toast.LENGTH_SHORT).show()
                    }
                    7 -> confirmClearMemory()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }
    override fun onResume() {
        super.onResume()
        visible = this
        liveStatusMonitor.start()
        if (!demoMode) {
            UiState.aiReady.value = aiBrain.isConfigured()
            refreshRecent()
            refreshDashboardWeather()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        applyLaunchIntent(intent)
    }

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
            status = "READING IMAGE"
            MultiScriptOcr.process(image, { extracted ->
                val text = extracted.trim()
                if (text.isBlank()) say("Image mein readable text nahi mila.")
                else {
                    recordActivity("Read", "Image text")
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

    private fun openDocumentForReading(pdfOnly: Boolean = false) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, if (pdfOnly) arrayOf("application/pdf") else arrayOf(
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "text/plain"
            ))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try { startActivityForResult(intent, REQUEST_DOCUMENT) }
        catch (_: android.content.ActivityNotFoundException) { say("File picker available nahi hai.") }
    }

    private fun displayName(uri: Uri): String {
        val name = try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) { null }
        return name ?: uri.lastPathSegment ?: "Document"
    }

    private fun readDocument(uri: Uri) {
        status = "READING DOCUMENT"
        Thread {
            val extracted = try { DocumentReader.read(this, uri) }
            catch (e: Exception) { "ERROR: " + (e.message ?: "Document read nahi ho paaya.") }
            handler.post {
                if (extracted.startsWith("ERROR:")) {
                    say(extracted.removePrefix("ERROR:").trim())
                } else {
                    recordActivity("Read", displayName(uri))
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
        val voices = (tts.voices ?: emptySet()).filter {
            it.locale.language in setOf("hi", "en") && !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }
            .sortedWith(compareBy<Voice>(
                { if (it.name.contains("female", true) || it.name.contains("woman", true) || it.name.contains("fem", true)) 0 else 1 },
                { it.isNetworkConnectionRequired },
                { if (it.locale.language == "hi") 0 else 1 },
                { it.name }
            ))
        if (voices.isEmpty()) {
            say("Is phone ke TTS engine mein Hindi ya English voice available nahi hai. Google Speech Services mein voice data install kijiye.")
            return
        }
        val labels = (listOf("Auto · Hindi ke liye Hindi voice, Hinglish ke liye Indian English voice") +
            voices.map { it.name + " · " + it.locale.toLanguageTag() + " · " + if (it.isNetworkConnectionRequired) "Online" else "Offline" }).toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose SÉVYA voice")
            .setItems(labels) { _, index ->
                val prefs = getSharedPreferences("sevya_voice", MODE_PRIVATE)
                if (index == 0) {
                    prefs.edit().remove("voice_name").apply()
                    userVoice = null
                    say("Auto voice select ho gayi. Ab main Hindi aur Hinglish ke liye alag voice use karungi.")
                    return@setItems
                }
                val selected = voices[index - 1]
                if (tts.setVoice(selected) == TextToSpeech.SUCCESS) {
                    userVoice = selected
                    prefs.edit().putString("voice_name", selected.name).apply()
                    val mode = if (selected.isNetworkConnectionRequired) "online" else "offline"
                    say("Voice update ho gayi. " + selected.locale.displayLanguage + " voice selected, " + mode + " mode.")
                } else say("Ye voice select nahi ho paayi.")
            }.setNegativeButton("Cancel", null).show()
    }

    override fun onPause() { visible = null; stop(); liveStatusMonitor.stop(); super.onPause() }
    override fun onDestroy() {
        unregisterReceiver(smsResult); recognizer?.destroy(); tts.shutdown(); phone.close(); super.onDestroy()
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun askPermissions() = requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO,
        Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE, Manifest.permission.SEND_SMS), 1)

    private fun log(t: String) {
        UiState.messages.add(ChatLog.fromLogLine(t, System.currentTimeMillis()))
        while (UiState.messages.size > MAX_MESSAGES) UiState.messages.removeAt(0)
        saveConversation()
    }

    private fun saveConversation() {
        getSharedPreferences("sevya_chat", MODE_PRIVATE).edit()
            .putString("messages", ChatLog.encode(UiState.messages)).apply()
    }

    private fun loadSavedConversation() {
        if (UiState.messages.isNotEmpty()) return
        val saved = ChatLog.decode(getSharedPreferences("sevya_chat", MODE_PRIVATE).getString("messages", null))
        if (saved.isNotEmpty()) UiState.messages.addAll(saved.takeLast(MAX_MESSAGES))
        else UiState.messages.add(ChatMessage(false,
            "Namaste Priyanshu! Main SÉVYA hoon. Aap message type kar sakte hain ya voice se baat shuru kar sakte hain.",
            System.currentTimeMillis()))
    }

    /** Adds a line to "Recent Activity", e.g. recordActivity("Read", "Mass_Transfer.pdf"). */
    private fun recordActivity(verb: String, title: String) {
        val prefs = getSharedPreferences("sevya_activity", MODE_PRIVATE)
        val entry = RecentActivity.encode(verb, title, System.currentTimeMillis())
        prefs.edit().putString("items", RecentActivity.add(prefs.getString("items", "") ?: "", entry)).apply()
        refreshRecent()
    }

    private fun refreshRecent() {
        val saved = getSharedPreferences("sevya_activity", MODE_PRIVATE).getString("items", "") ?: ""
        val now = System.currentTimeMillis()
        val items = saved.lineSequence().mapNotNull { RecentActivity.parse(it, now) }.take(5).toList()
        UiState.recent.clear()
        UiState.recent.addAll(items)
    }

    private fun showRecentActivity() {
        val saved = getSharedPreferences("sevya_activity", MODE_PRIVATE).getString("items", "") ?: ""
        val now = System.currentTimeMillis()
        val history = saved.lineSequence().mapNotNull { RecentActivity.parse(it, now) }
            .joinToString("\n\n") { it.title + "\n" + it.subtitle }
            .ifBlank { "Abhi koi activity record nahi hui." }
        AlertDialog.Builder(this).setTitle("Recent activity")
            .setMessage(history)
            .setPositiveButton("Close", null)
            .setNeutralButton("Clear history") { _, _ ->
                say("Recent activity clear kar di.")
                getSharedPreferences("sevya_activity", MODE_PRIVATE).edit().clear().apply()
                refreshRecent()
            }.show()
    }

    private fun showDashboardWeatherCityDialog() {
        val prefs = getSharedPreferences("sevya_weather", MODE_PRIVATE)
        val field = EditText(this).apply {
            setSingleLine(true)
            hint = "Enter city"
            setText(prefs.getString("city", "Sangrur"))
        }
        AlertDialog.Builder(this).setTitle("Dashboard weather city")
            .setMessage("Weather card ke liye apna city select kijiye.")
            .setView(field)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val city = field.text.toString().trim()
                if (city.isNotBlank()) {
                    prefs.edit().putString("city", city).apply()
                    refreshDashboardWeather(city, force = true)
                } else say("City ka naam likhiye.")
            }.show()
    }

    private fun savedCity(): String =
        getSharedPreferences("sevya_weather", MODE_PRIVATE).getString("city", "Sangrur") ?: "Sangrur"

    /** Blocking: looks up the city and its forecast. Call from a background thread. */
    private fun loadWeather(city: String): WeatherUi {
        val places = fetch(WeatherParser.geocodeUrl(city)).optJSONArray("results")
        if (places == null || places.length() == 0) throw IllegalArgumentException("City not found")
        val place = places.getJSONObject(0)
        val forecast = fetch(WeatherParser.forecastUrl(place.getDouble("latitude"), place.getDouble("longitude")))
        return WeatherParser.parse(place, forecast, System.currentTimeMillis())
    }

    private fun refreshDashboardWeather(city: String = savedCity(), force: Boolean = false) {
        if (demoMode) return
        val current = UiState.weather.value
        val sameCity = current.city.equals(city, ignoreCase = true)
        if (!force && sameCity && current.tempC != null &&
            System.currentTimeMillis() - current.updatedMs < 10 * 60_000L) return
        UiState.weather.value = if (sameCity) current.copy(loading = true) else WeatherUi(city = city)
        Thread {
            val result = try { loadWeather(city) } catch (_: Exception) { null }
            handler.post {
                val now = UiState.weather.value
                UiState.weather.value = result
                    ?: if (now.tempC != null && now.city.equals(city, ignoreCase = true)) now.copy(loading = false)
                    else WeatherUi(city = city, loading = false, error = "Weather unavailable")
            }
        }.start()
    }

    private fun start() {
        if (!granted(Manifest.permission.RECORD_AUDIO)) { askPermissions(); return }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { say("Is phone par voice recognition nahi mila."); return }
        active = true; errors = 0
        say("Ji Priyanshu, boliye.")
    }

    private fun stop() {
        request++; active = false; speaking = false; pending = null
        activeSpeech.clear(); streamingAnswer = false
        handler.removeCallbacks(speechWatchdog)
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        if (ttsReady) tts.stop()
        UiState.level.floatValue = 0f
        status = "READY"
    }

    fun say(t: String, record: Boolean = true) {
        if (record) log("SEVYA: " + t)
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        streamingAnswer = false
        val spoken = if (UiState.muted.value) "" else SpeechText.forSpeech(t)
        if (!ttsReady || spoken.isBlank()) { speaking = false; next(300); return }
        speaking = true; status = "SPEAKING"
        if (!queueSpeech(spoken, flush = true)) { speaking = false; next(300) }
    }

    /** Reads a chat message aloud again without adding it to the chat. */
    private fun replay(text: String) {
        val spoken = SpeechText.forSpeech(text)
        if (!ttsReady || spoken.isBlank()) return
        if (UiState.muted.value) {
            Toast.makeText(this, "Voice is muted", Toast.LENGTH_SHORT).show()
            return
        }
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        streamingAnswer = false
        speaking = true; status = "SPEAKING"
        if (!queueSpeech(spoken, flush = true)) { speaking = false; next(300) }
    }

    /** Picks the voices: your saved choice, or automatically a Hindi voice for Devanagari and an Indian-English voice for Hinglish. */
    private fun chooseVoices() {
        val installed = tts.voices.orEmpty().filter {
            !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }
        fun female(v: Voice) = v.name.contains("female", true) || v.name.contains("woman", true) || v.name.contains("fem", true)
        fun pick(list: List<Voice>) = list.firstOrNull { female(it) && !it.isNetworkConnectionRequired }
            ?: list.firstOrNull { female(it) }
            ?: list.firstOrNull { !it.isNetworkConnectionRequired }
            ?: list.firstOrNull()
        val saved = getSharedPreferences("sevya_voice", MODE_PRIVATE).getString("voice_name", null)
        userVoice = saved?.let { name -> installed.firstOrNull { it.name == name } }
        hindiVoice = pick(installed.filter { it.locale.language == "hi" })
        englishVoice = pick(installed.filter { it.locale.language == "en" && it.locale.country == "IN" })
        val first = userVoice ?: englishVoice ?: hindiVoice
        if (first != null) tts.voice = first else tts.language = Locale.forLanguageTag("hi-IN")
    }

    private fun applyVoiceFor(text: String) {
        val wanted = userVoice ?: if (Devanagari.containsDevanagari(text)) hindiVoice else (englishVoice ?: hindiVoice)
        if (wanted != null && tts.voice?.name != wanted.name) tts.voice = wanted
    }

    /** Hands text to the speech engine. [flush] = true replaces whatever is being said. Returns false if the engine refused. */
    private fun queueSpeech(spoken: String, flush: Boolean): Boolean {
        applyVoiceFor(spoken)
        if (flush) activeSpeech.clear()
        val id = UUID.randomUUID().toString()
        activeSpeech[id] = spoken.length
        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        if (tts.speak(spoken, mode, null, id) != TextToSpeech.SUCCESS) { activeSpeech.remove(id); return false }
        armWatchdog()
        return true
    }

    private fun armWatchdog() {
        handler.removeCallbacks(speechWatchdog)
        handler.postDelayed(speechWatchdog, 8000L + activeSpeech.values.sum() * 150L)
    }

    /** Speaks the finished sentences of an answer that is still arriving (or, with [final], whatever is left). */
    private fun speakStreamed(text: String, final: Boolean) {
        if (UiState.muted.value || !ttsReady) { spokenUpTo = text.length; return }
        val (chunks, upTo) = SpeechChunks.next(text, spokenUpTo, final)
        spokenUpTo = upTo
        for (chunk in chunks) {
            val spoken = SpeechText.forSpeech(chunk)
            if (spoken.isBlank()) continue
            speaking = true; status = "SPEAKING"
            queueSpeech(spoken, flush = false)
        }
    }

    private fun toggleMute() {
        val muted = !UiState.muted.value
        UiState.muted.value = muted
        getSharedPreferences("sevya_voice", MODE_PRIVATE).edit().putBoolean("muted", muted).apply()
        if (muted && ttsReady) tts.stop()
    }

    fun incoming(t: String) { if (pending == null) say(t) else log(t) }

    private fun finished(id: String) {
        handler.post {
            if (activeSpeech.remove(id) == null) return@post
            if (activeSpeech.isEmpty()) {
                handler.removeCallbacks(speechWatchdog)
                if (!streamingAnswer) { speaking = false; next(400) }
            } else armWatchdog()
        }
    }

    private fun next(delay: Long) {
        handler.removeCallbacks(listenTask)
        if (active) handler.postDelayed(listenTask, delay) else status = "READY"
    }

    private fun listenNow() {
        if (!active || speaking) return
        recognizer?.destroy()
        val onDeviceAvailable = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        // Google's system recognizer understands Hindi far better; the offline one is only the fallback.
        val onDevice = useOnDevice && onDeviceAvailable
        val r = if (onDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            else SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) { status = if (onDevice) "LISTENING · ON-DEVICE" else "LISTENING · SYSTEM SERVICE" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) { UiState.level.floatValue = ((v + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() { UiState.level.floatValue = 0f; status = "THINKING" }
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(type: Int, p: Bundle?) {}
            override fun onResults(results: Bundle?) {
                errors = 0
                val said = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (said.isNullOrBlank()) next(500) else handle(said)
            }
            override fun onError(error: Int) {
                UiState.level.floatValue = 0f
                errors++
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    log("Microphone ki permission nahi hai. Settings > App permissions mein allow kijiye.")
                    stop(); return
                }
                // Switch engine when this one cannot work: no offline language pack, or no internet.
                if (onDevice && (VoiceErrors.isLanguageProblem(error) || VoiceErrors.isOnlineProblem(error))) useOnDevice = false
                else if (!onDevice && onDeviceAvailable && VoiceErrors.isOnlineProblem(error)) useOnDevice = true
                if (errors > 8) {
                    log(VoiceErrors.message(error) + " Dobara mic dabaiye.")
                    stop()
                } else {
                    status = VoiceErrors.status(error)
                    next(if (VoiceErrors.isQuiet(error)) 300 else 900)
                }
            }
        })
        val language = getSharedPreferences("sevya_voice", MODE_PRIVATE).getString("recognition_language", "hi-IN")
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        if (onDevice) intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        r.startListening(intent)
    }

    private fun handle(raw: String) {
        log("Aap: " + raw)
        if (raw.trim().lowercase() !in listOf("haan", "han", "ha", "haa", "yes", "haan karo", "yes karo", "stop", "ruko", "band karo", "bas")) {
            recordActivity("Asked", raw)
        }
        // Hindi speech arrives in Devanagari; commands are matched on a Roman copy, the AI gets the original.
        val spoken = Devanagari.containsDevanagari(raw)
        val t = Devanagari.toRoman(raw).trim().replace(Regex("^(suno )?(sevya|seva|savya|sevia|sewa)\\b[ ,]*", RegexOption.IGNORE_CASE), "")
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
        val quick = QuickCommands.parse(t, minuteOfDay())
        if (quick != null) {
            // A message you dictated in Devanagari must be sent as you said it, not transliterated.
            val original = if (quick is QuickCommand.WhatsApp && spoken)
                quick.copy(message = originalTail(raw, quick.message)) else quick
            say(execute(original)); return
        }
        val messageMatch = Regex("^(.+?) ko (?:sms|message|msg) (?:bhejo|likho|karo)(?: ki)? ?(.*)$", RegexOption.IGNORE_CASE).find(t)
        val callMatch = Regex("^(.+?) ko (?:call|phone)(?: karo| lagao| lagaon)?$").find(low) ?: Regex("^call (.+)$").find(low)
        if (dispatchAgentCommand(t)) return
        when {
            low.isEmpty() -> say("Ji Priyanshu.")
            low.contains("instagram") -> instagram(low)
            messageMatch != null -> sms(messageMatch.groupValues[1], if (spoken) originalTail(raw, messageMatch.groupValues[2]) else messageMatch.groupValues[2])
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
            else -> askAi(if (spoken) raw.trim() else t)
        }
    }

    /** The last words of [raw] that correspond to [romanTail] (word for word, since conversion never changes the word count). */
    private fun originalTail(raw: String, romanTail: String): String {
        val count = romanTail.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        val words = raw.trim().split(Regex("\\s+"))
        return if (count == 0) "" else words.takeLast(count).joinToString(" ")
    }


    /** Runs deterministic user-spoken commands; arbitrary LLM plans are not auto-executed. */
    private fun requestAgentPlan(task: String) {
        if (task.isBlank()) { say("Task ko thoda clearly bataiye."); return }
        if (!aiBrain.isConfigured()) { say("Pehle AI Brain Setup mein Gemini API key add kijiye."); return }
        val mine = ++request
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        status = "PLANNING"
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
                status = "EXECUTING"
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
                val (opened, message) = launchApp(routed.appQuery.orEmpty())
                if (opened) log("SÉVYA: " + message) else say(message)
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
        // A confirmation dialog is not sufficient protection for external side effects:
        // block sensitive screen buttons before offering the user an approval prompt.
        val tapLabel = action.text ?: action.label ?: action.value.orEmpty()
        if (action.action == Action.TAP && SensitiveActions.isSensitive(tapLabel)) {
            say("Ye sensitive button hai. SÉVYA ise automatically tap nahi karegi.")
            return
        }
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
                status = "EXECUTING"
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
        status = "CAPTURING SCREEN"
        service.captureScreenText { extracted ->
            handler.post {
                if (extracted.isBlank()) say("Screen par readable text nahi mila.")
                else {
                    recordActivity("Read", "Screen text")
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
                UiState.messages.clear()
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
                    UiState.aiReady.value = aiBrain.isConfigured()
                    if (aiBrain.isConfigured()) {
                        online { aiBrain.ask("Connection test: reply briefly in Hinglish that SÉVYA is connected and ready.", remember = false) }
                    } else say("Gemini API key add kijiye.")
                } catch (e: Exception) {
                    say("AI setup save nahi hua. Model name aur key check kijiye.")
                }
            }
            .setNeutralButton("Remove key") { _, _ ->
                aiBrain.clearApiKey()
                UiState.aiReady.value = false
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
        val mine = ++request
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        speaking = true
        status = "SEARCHING"
        streamingAnswer = true
        spokenUpTo = 0
        activeSpeech.clear()
        if (ttsReady) tts.stop()
        val stamp = System.currentTimeMillis()
        UiState.messages.add(ChatMessage(false, THINKING, stamp))
        while (UiState.messages.size > MAX_MESSAGES) UiState.messages.removeAt(0)
        val context = aiContext()
        Thread {
            val reply = try {
                aiBrain.askStreaming(message, context) { partial ->
                    handler.post {
                        if (mine == request) { setStreamText(stamp, partial); speakStreamed(partial, final = false) }
                    }
                }
            } catch (_: Exception) {
                val problem = "AI se jawab padhne mein dikkat aayi. Dobara try kijiye."
                AiReply(problem, problem = problem)
            }
            handler.post { finishAi(mine, message, stamp, reply) }
        }.start()
    }

    private fun finishAi(mine: Int, message: String, stamp: Long, reply: AiReply) {
        if (mine != request) {
            // Stopped or replaced meanwhile: keep any partial text, never run phone actions or speak.
            if (reply.text.isBlank() || reply.problem != null) dropStream(stamp) else setStreamText(stamp, reply.text)
            saveConversation()
            return
        }
        if (reply.problem != null) {
            streamingAnswer = false
            setStreamText(stamp, reply.text)
            saveConversation()
            say(reply.text, record = false)
            return
        }
        val results = ToolCalls.parseAll(reply.calls).map { execute(it) }
        val finalText = (listOf(reply.text) + results).filter { it.isNotBlank() }.joinToString("\n")
            .ifBlank { "Yeh kaam main abhi nahi kar paayi. Thoda alag tareeke se boliye." }
        setStreamText(stamp, finalText)
        saveConversation()
        Thread { aiBrain.remember(message, finalText) }.start()
        // Whatever was not spoken while the answer was arriving, plus the confirmations of phone actions.
        streamingAnswer = false
        speakStreamed(finalText, final = true)
        if (activeSpeech.isEmpty()) { speaking = false; next(400) }
    }

    private fun setStreamText(stamp: Long, text: String) {
        val index = UiState.messages.indexOfLast { it.timeMs == stamp && !it.fromUser }
        if (index >= 0) UiState.messages[index] = UiState.messages[index].copy(text = text)
    }

    private fun dropStream(stamp: Long) {
        val index = UiState.messages.indexOfLast { it.timeMs == stamp && !it.fromUser }
        if (index >= 0) UiState.messages.removeAt(index)
    }

    /** Date, battery and weather that are sent along so Gemini can answer "kal kitne baje..." questions correctly. */
    private fun aiContext(): String {
        val battery = getSystemService(BatteryManager::class.java)
        val percent = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val weather = UiState.weather.value
        val weatherLine = if (!weather.loading && weather.error == null && weather.tempC != null)
            weather.city + " " + weather.tempC + "°C, " + WeatherCodes.describe(weather.code) else null
        return AiContext.build(java.time.ZonedDateTime.now(), percent, battery?.isCharging == true, weatherLine)
    }

    private fun minuteOfDay(): Int = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }

    /** Runs one phone action and returns the sentence to say. */
    private fun execute(command: QuickCommand): String = when (command) {
        is QuickCommand.Timer -> phone.timer(command.seconds, command.label)
        is QuickCommand.Alarm -> phone.alarm(command.hour, command.minute, command.label)
        is QuickCommand.WhatsApp -> sendWhatsApp(command.contact, command.message)
        is QuickCommand.Torch -> phone.torch(command.on)
        is QuickCommand.Volume -> phone.volume(command.action, command.percent)
        is QuickCommand.OpenApp -> launchApp(command.name).second
        is QuickCommand.Clarify -> command.question
    }

    private fun sendWhatsApp(who: String, message: String): String {
        val looksLikeNumber = who.count { it.isDigit() } >= 8 && who.all { it.isDigit() || it in "+ -()" }
        if (looksLikeNumber) return phone.whatsApp(who, who, message)
        return when (val found = findContact(who)) {
            is ContactLookup.Found -> phone.whatsApp(found.name, found.number, message)
            is ContactLookup.Problem -> found.message
        }
    }

    /** Opens an installed app by name. Returns whether it opened, and the sentence to say or log. */
    private fun launchApp(query: String): Pair<Boolean, String> {
        val app = appCatalog.find(query) ?: return false to "Is naam ka installed app nahi mila."
        val launch = packageManager.getLaunchIntentForPackage(app.packageName)
            ?: return false to (app.label + " open nahi ho paaya.")
        stop()
        startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true to (app.label + " khol diya.")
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

    private fun online(after: (() -> Unit)? = null, work: () -> String) {
        val mine = ++request
        handler.removeCallbacks(listenTask)
        recognizer?.cancel()
        speaking = true
        status = "SEARCHING"
        Thread {
            val answer = try { work() } catch (e: Exception) { "Internet se jaankari nahi mil paayi. Connection check kijiye." }
            handler.post { if (mine == request) { say(answer); after?.invoke() } }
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
        val city = WeatherParser.cityFrom(command).ifEmpty { savedCity() }
        var card: WeatherUi? = null
        online(after = {
            card?.let { UiState.messages.add(ChatMessage(false, "", System.currentTimeMillis(), weather = it)) }
        }) {
            val loaded = try { loadWeather(city) } catch (_: IllegalArgumentException) {
                return@online city + " naam ki jagah nahi mili."
            }
            card = loaded
            WeatherParser.summary(loaded)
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

    private sealed class ContactLookup {
        class Found(val name: String, val number: String) : ContactLookup()
        class Problem(val message: String) : ContactLookup()
    }

    private fun findContact(name: String): ContactLookup {
        if (!granted(Manifest.permission.READ_CONTACTS)) return ContactLookup.Problem("Pehle contacts ki permission dijiye.")
        val found = LinkedHashMap<String, String>()
        contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
            Phone.DISPLAY_NAME + " LIKE ?", arrayOf("%" + name.trim() + "%"), Phone.IS_SUPER_PRIMARY + " DESC")?.use {
            while (it.moveToNext()) {
                val n = it.getString(0) ?: continue
                val number = it.getString(1) ?: continue
                if (n !in found) found[n] = number
            }
        }
        if (found.isEmpty()) {
            // The spelling may differ ("मनप्रीत" / "Manprit" / "Manpreet"): compare spelling-insensitive keys.
            contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use {
                while (it.moveToNext()) {
                    val n = it.getString(0) ?: continue
                    val number = it.getString(1) ?: continue
                    if (n !in found && NameKey.matches(name, n)) found[n] = number
                }
            }
        }
        val exact = found.entries.firstOrNull { it.key.equals(name.trim(), true) }
        if (exact != null) return ContactLookup.Found(exact.key, exact.value)
        if (found.size == 1) return found.entries.first().let { ContactLookup.Found(it.key, it.value) }
        return ContactLookup.Problem(
            if (found.isEmpty()) name + " naam ka contact nahi mila."
            else "Kai contacts mile: " + found.keys.take(3).joinToString(", ") + ". Poora naam lekar dobara boliye.")
    }

    private fun contact(name: String): Pair<String, String>? = when (val result = findContact(name)) {
        is ContactLookup.Found -> result.name to result.number
        is ContactLookup.Problem -> { say(result.message); null }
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
