package com.priyanshu.sevya

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.PendingIntent
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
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
    private lateinit var dashboardWeatherTitle: TextView
    private lateinit var dashboardWeatherDetails: TextView
    private lateinit var recentActivityView: TextView
    private var chatTranscriptView: TextView? = null
    private lateinit var liveStatusMonitor: LiveStatusMonitor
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
        val muted = Color.parseColor("#8CA5BC")
        val backgroundColor = Color.parseColor("#050B18")
        val cardColor = Color.parseColor("#0D1B2B")
        val strokeColor = Color.parseColor("#203D52")

        fun rounded(color: Int, stroke: Int = 0, radius: Int = 18) =
            android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(radius).toFloat()
                setColor(color)
                if (stroke != 0) setStroke(dp(1), stroke)
            }

        fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                if (bold) setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            }

        fun actionButton(value: String, primary: Boolean = false, action: () -> Unit) =
            Button(this).apply {
                text = value
                isAllCaps = false
                textSize = 12f
                minHeight = 0
                minimumHeight = 0
                setPadding(dp(12), dp(3), dp(12), dp(3))
                setTextColor(if (primary) Color.parseColor("#03111D") else cyan)
                background = rounded(if (primary) cyan else Color.parseColor("#122538"),
                    if (primary) 0 else Color.parseColor("#31556C"), 14)
                setOnClickListener { action() }
            }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(8))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#050B18"), Color.parseColor("#091A2A"), backgroundColor)
            )
            fitsSystemWindows = true
        }

        // Compact brand header keeps the assistant identity visible without pushing chat below the fold.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(5), dp(4), dp(10))
        }
        val brandColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brandColumn.addView(label("SÉVYA", 25f, cyan, true))
        brandColumn.addView(label("PRIYANSHU'S ASSISTANT", 9f, Color.parseColor("#D1B779")).apply {
            letterSpacing = 0.16f
        })
        header.addView(brandColumn, LinearLayout.LayoutParams(0, -2, 1f))
        status = label("● READY", 10f, cyan, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rounded(Color.parseColor("#102B38"), Color.parseColor("#24556A"), 30)
        }
        header.addView(status)
        val settingsTop = actionButton("⋮") { showSettingsMenu() }
        header.addView(settingsTop, LinearLayout.LayoutParams(dp(46), dp(42)).apply { marginStart = dp(7) })
        root.addView(header)

        // Live system strip: local date/time and measured device network throughput.
        val liveStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = rounded(Color.parseColor("#0A1928"), strokeColor, 16)
        }
        val liveDate = label("", 10f, muted)
        val liveClock = label("--:--:--", 19f, cyan, true)
        val liveClockColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(liveDate)
            addView(liveClock)
        }
        liveStrip.addView(liveClockColumn, LinearLayout.LayoutParams(0, -2, 1f))
        val networkLabel = label("↓ --  ↑ --", 10f, Color.parseColor("#B8D5E7"), true)
        liveStrip.addView(networkLabel)
        root.addView(liveStrip, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        liveStatusMonitor = LiveStatusMonitor(liveDate, liveClock, networkLabel)

        // Compact live-weather dashboard card. City is configurable and cached locally.
        val weatherCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(9), dp(13), dp(9))
            background = rounded(Color.parseColor("#0A1928"), strokeColor, 16)
        }
        val weatherTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val weatherHeading = label("LIVE WEATHER", 9f, muted, true)
        weatherTop.addView(weatherHeading, LinearLayout.LayoutParams(0, -2, 1f))
        weatherTop.addView(actionButton("City") { showDashboardWeatherCityDialog() })
        weatherTop.addView(actionButton("Refresh") { refreshDashboardWeather() },
            LinearLayout.LayoutParams(-2, dp(34)).apply { marginStart = dp(5) })
        dashboardWeatherTitle = label("Sangrur · Loading…", 15f, cyan, true)
        dashboardWeatherTitle.setPadding(0, dp(4), 0, dp(2))
        dashboardWeatherDetails = label("Current temperature and forecast will appear here.", 10f, Color.parseColor("#B8D5E7"))
        weatherCard.addView(weatherTop)
        weatherCard.addView(dashboardWeatherTitle)
        weatherCard.addView(dashboardWeatherDetails)
        root.addView(weatherCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        // Holographic identity card.
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(7), dp(12), dp(7))
            background = rounded(Color.parseColor("#0A1928"), strokeColor, 22)
        }
        val avatar = ImageView(this).apply {
            setImageResource(R.drawable.sevya_avatar)
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "SÉVYA holographic female avatar"
        }
        hero.addView(avatar, LinearLayout.LayoutParams(dp(116), dp(126)))
        val heroText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        heroText.addView(label("Your AI companion", 15f, Color.WHITE, true))
        heroText.addView(label("I'm here. What shall we do?", 11f, muted).apply {
            setPadding(0, dp(5), 0, dp(9))
        })
        heroText.addView(actionButton("Start voice", true) { start() },
            LinearLayout.LayoutParams(-2, dp(40)))
        hero.addView(heroText, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val conversationHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(7))
        }
        conversationHeader.addView(label("CONVERSATION", 10f, muted, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        conversationHeader.addView(actionButton("History") { showRecentActivity() })
        root.addView(conversationHeader)
        recentActivityView = label("", 9f, Color.parseColor("#8CA5BC"))
        val recentSaved = getSharedPreferences("sevya_activity", MODE_PRIVATE).getString("items", "") ?: ""
        recentActivityView.text = recentSaved.lineSequence().take(2).joinToString("   •   ")
        root.addView(recentActivityView, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(5); leftMargin = dp(2); rightMargin = dp(2)
        })

        logView = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.START
            setTextColor(Color.parseColor("#EAF6FF"))
            setPadding(dp(15), dp(15), dp(15), dp(15))
            background = rounded(cardColor, strokeColor, 18)
            minHeight = dp(150)
            text = "Namaste Priyanshu! Main SÉVYA hoon.\n\nAap message type kar sakte hain ya voice se baat shuru kar sakte hain."
            setLineSpacing(dp(3).toFloat(), 1.05f)
        }
        val conversationScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 0, 0, dp(4))
            addView(logView, android.view.ViewGroup.LayoutParams(-1, -2))
        }
        root.addView(conversationScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        // One-tap actions are visible; advanced controls stay in the settings sheet.
        val quickActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        }
        quickActions.addView(actionButton("Image") { openImageForOcr() },
            LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(3) })
        quickActions.addView(actionButton("PDF / File") { openDocumentForReading() },
            LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        quickActions.addView(actionButton("Screen") { readScreenOcr() },
            LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        quickActions.addView(actionButton("Weather") { showWeatherCityDialog() },
            LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(3) })
        root.addView(quickActions)

        // Second row completes the eight-tile quick-action grid.
        val quickActionsSecond = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(7))
        }
        quickActionsSecond.addView(actionButton("Apps") { showInstalledApps() },
            LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(3) })
        quickActionsSecond.addView(actionButton("Call") { showCallDialog() },
            LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        quickActionsSecond.addView(actionButton("SMS") { showSmsDialog() },
            LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        quickActionsSecond.addView(actionButton("Tools") { showToolsMenu() },
            LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(3) })
        root.addView(quickActionsSecond)

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = rounded(Color.parseColor("#0B1725"), Color.parseColor("#29465B"), 20)
        }
        val commandInput = EditText(this).apply {
            hint = "Message SÉVYA…"
            setHintTextColor(Color.parseColor("#71889D"))
            setTextColor(Color.WHITE)
            textSize = 14f
            maxLines = 3
            setPadding(dp(12), dp(8), dp(8), dp(8))
            background = null
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        }
        composer.addView(commandInput, LinearLayout.LayoutParams(0, dp(48), 1f))
        val micButton = actionButton("Mic") { if (active) stop() else start() }
        composer.addView(micButton, LinearLayout.LayoutParams(dp(54), dp(44)).apply { marginStart = dp(4) })
        val sendButton = actionButton("Send", true) {
            val message = commandInput.text.toString().trim()
            if (message.isNotEmpty()) {
                commandInput.text.clear()
                handle(message)
            }
        }
        composer.addView(sendButton, LinearLayout.LayoutParams(dp(66), dp(44)).apply { marginStart = dp(5) })
        root.addView(composer, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) })

        // Persistent five-destination navigation for the phone layout.
        val bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(2))
            background = rounded(Color.parseColor("#081523"), Color.parseColor("#1D394E"), 16)
        }
        fun navItem(caption: String, onTap: () -> Unit) {
            bottomNav.addView(actionButton(caption, caption == "SÉVYA", onTap),
                LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                    marginStart = dp(2); marginEnd = dp(2)
                })
        }
        navItem("Home") { conversationScroll.smoothScrollTo(0, 0) }
        navItem("Chat") { showChatScreen() }
        navItem("SÉVYA") { if (active) stop() else start() }
        navItem("Tools") { showToolsScreen() }
        navItem("Settings") { showSettingsScreen() }
        root.addView(bottomNav, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })

        setContentView(root)
        val savedLog = getSharedPreferences("sevya_chat", MODE_PRIVATE).getString("log", "") ?: ""
        if (savedLog.isNotBlank()) logView.text = savedLog
        refreshDashboardWeather()

        tts = TextToSpeech(this) { code ->
            ttsReady = code == TextToSpeech.SUCCESS
            if (ttsReady) {
                val availableVoices = tts.voices.orEmpty().filter { it.locale.language in setOf("hi", "en") }
                val savedVoice = getSharedPreferences("sevya_voice", MODE_PRIVATE).getString("voice_name", null)
                val isFemaleNamedVoice: (Voice) -> Boolean = { voice ->
                    voice.name.contains("female", true) || voice.name.contains("woman", true) || voice.name.contains("fem", true)
                }
                val selectedVoice = savedVoice?.let { name -> availableVoices.firstOrNull { it.name == name } }
                    ?: availableVoices.firstOrNull { isFemaleNamedVoice(it) && !it.isNetworkConnectionRequired }
                    ?: availableVoices.firstOrNull { isFemaleNamedVoice(it) }
                    ?: availableVoices.firstOrNull { !it.isNetworkConnectionRequired && it.locale.language == "hi" }
                    ?: availableVoices.firstOrNull { !it.isNetworkConnectionRequired }
                    ?: availableVoices.firstOrNull { it.locale.language == "hi" }
                if (selectedVoice != null) {
                    tts.voice = selectedVoice
                    tts.language = selectedVoice.locale
                } else {
                    tts.language = Locale.forLanguageTag("hi-IN")
                }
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
        dialog.setOnDismissListener { chatTranscriptView = null }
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

    private fun showChatScreen() {
        showSectionScreen("Chat with SÉVYA", "Type a command or use voice") {
            val identity = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(18).toFloat()
                    setColor(Color.parseColor("#0A1928"))
                    setStroke(dp(1), Color.parseColor("#285D83"))
                }
            }
            val chatAvatar = ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.sevya_avatar)
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = "SÉVYA female holographic avatar"
            }
            identity.addView(chatAvatar, LinearLayout.LayoutParams(dp(58), dp(58)))
            val identityText = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, 0, 0)
            }
            identityText.addView(TextView(this@MainActivity).apply {
                text = "SÉVYA"
                textSize = 19f
                setTextColor(Color.parseColor("#55E7FF"))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            identityText.addView(TextView(this@MainActivity).apply {
                text = "Online · Your AI companion"
                textSize = 11f
                setTextColor(Color.parseColor("#B8D5E7"))
            })
            identity.addView(identityText)
            addView(identity, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            val transcript = TextView(this@MainActivity).apply {
                text = logView.text
                textSize = 14f
                setTextColor(Color.parseColor("#EAF6FF"))
                setPadding(dp(14), dp(14), dp(14), dp(14))
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(Color.parseColor("#0D1B2B"))
                    setStroke(dp(1), Color.parseColor("#203D52"))
                }
            }
            chatTranscriptView = transcript
            addView(transcript, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
            val input = EditText(this@MainActivity).apply {
                hint = "Message SÉVYA…"
                setTextColor(Color.WHITE)
                setHintTextColor(Color.parseColor("#71889D"))
                textSize = 15f
                minLines = 2
                maxLines = 4
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#0B1725"))
                    setStroke(dp(1), Color.parseColor("#29465B"))
                }
            }
            addView(input, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
            val actions = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            actions.addView(screenButton(if (active) "Stop voice" else "Start voice") {
                if (active) stop() else start()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
            actions.addView(screenButton("Send") {
                val message = input.text.toString().trim()
                if (message.isNotEmpty()) {
                    input.text.clear()
                    handle(message)
                    transcript.text = logView.text
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(5) })
            addView(actions)
        }
    }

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
    override fun onResume() { super.onResume(); visible = this; if (::liveStatusMonitor.isInitialized) liveStatusMonitor.start(); if (::dashboardWeatherTitle.isInitialized) refreshDashboardWeather() }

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
        val labels = voices.map { it.name + " · " + it.locale.toLanguageTag() + " · " + if (it.isNetworkConnectionRequired) "Online" else "Offline" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose SÉVYA voice")
            .setItems(labels) { _, index ->
                val selected = voices[index]
                if (tts.setVoice(selected) == TextToSpeech.SUCCESS) {
                    tts.language = selected.locale
                    getSharedPreferences("sevya_voice", MODE_PRIVATE).edit().putString("voice_name", selected.name).apply()
                    val mode = if (selected.isNetworkConnectionRequired) "online" else "offline"
                    say("Voice update ho gayi. " + selected.locale.displayLanguage + " voice selected, " + mode + " mode.")
                } else say("Ye voice select nahi ho paayi.")
            }.setNegativeButton("Cancel", null).show()
    }

    override fun onPause() { visible = null; stop(); if (::liveStatusMonitor.isInitialized) liveStatusMonitor.stop(); super.onPause() }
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
        chatTranscriptView?.text = updated
        val activityPrefs = getSharedPreferences("sevya_activity", MODE_PRIVATE)
        val stamp = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
        val entry = stamp + " · " + t.replace(Regex("\\s+"), " ").take(100)
        val previous = activityPrefs.getString("items", "") ?: ""
        val items = (listOf(entry) + previous.lineSequence().filter { it.isNotBlank() }.toList()).distinct().take(20)
        val history = items.joinToString("\n")
        activityPrefs.edit().putString("items", history).apply()
        if (::recentActivityView.isInitialized) {
            recentActivityView.text = items.take(2).joinToString("   •   ")
        }
    }

    private fun showRecentActivity() {
        val items = getSharedPreferences("sevya_activity", MODE_PRIVATE)
            .getString("items", "") ?: ""
        val history = if (items.isBlank()) "Abhi koi activity record nahi hui." else items
        AlertDialog.Builder(this).setTitle("Recent activity")
            .setMessage(history)
            .setPositiveButton("Close", null)
            .setNeutralButton("Clear history") { _, _ ->
                say("Recent activity clear kar di.")
                getSharedPreferences("sevya_activity", MODE_PRIVATE).edit().clear().apply()
                if (::recentActivityView.isInitialized) recentActivityView.text = "No recent activity yet."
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
                    refreshDashboardWeather(city)
                } else say("City ka naam likhiye.")
            }.show()
    }

    private fun refreshDashboardWeather(city: String =
        getSharedPreferences("sevya_weather", MODE_PRIVATE).getString("city", "Sangrur") ?: "Sangrur") {
        if (!::dashboardWeatherTitle.isInitialized || !::dashboardWeatherDetails.isInitialized) return
        dashboardWeatherTitle.text = "$city · Updating…"
        dashboardWeatherDetails.text = "Fetching current conditions and 3-day forecast."
        Thread {
            val result = try {
                val places = fetch("https://geocoding-api.open-meteo.com/v1/search?count=1&name=" + Uri.encode(city))
                    .optJSONArray("results")
                if (places == null || places.length() == 0) throw IllegalArgumentException("City not found")
                val place = places.getJSONObject(0)
                val forecast = fetch("https://api.open-meteo.com/v1/forecast?current=temperature_2m,relative_humidity_2m,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=3&timezone=auto&latitude=" +
                    place.getDouble("latitude") + "&longitude=" + place.getDouble("longitude"))
                val current = forecast.getJSONObject("current")
                val daily = forecast.getJSONObject("daily")
                val today = daily.getJSONArray("time").getString(0)
                val high = daily.getJSONArray("temperature_2m_max").getDouble(0).toInt()
                val low = daily.getJSONArray("temperature_2m_min").getDouble(0).toInt()
                val rain = daily.getJSONArray("precipitation_probability_max").optInt(0)
                val date = try { SimpleDateFormat("EEE", Locale.ENGLISH).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(today)!!) }
                    catch (_: Exception) { "Today" }
                val title = place.getString("name") + " · " + current.getDouble("temperature_2m").toInt() + "°C"
                val details = "Humidity " + current.getInt("relative_humidity_2m") + "%  ·  Wind " +
                    current.getDouble("wind_speed_10m").toInt() + " km/h\n" +
                    "$date  $low° / $high°  ·  Rain $rain%  ·  Open-Meteo"
                title to details
            } catch (_: Exception) {
                city + " · Weather unavailable" to "Internet ya city name check kijiye. Tap Refresh to retry."
            }
            handler.post {
                if (::dashboardWeatherTitle.isInitialized && ::dashboardWeatherDetails.isInitialized) {
                    dashboardWeatherTitle.text = result.first
                    dashboardWeatherDetails.text = result.second
                }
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
        val onDeviceAvailable = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        val r = if (onDeviceAvailable) SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            else SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) { status.text = if (onDeviceAvailable) "LISTENING · ON-DEVICE" else "LISTENING · SYSTEM SERVICE" }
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
        // A confirmation dialog is not sufficient protection for external side effects:
        // block sensitive screen buttons before offering the user an approval prompt.
        val sensitiveTarget = Regex(
            "\\b(send|submit|pay|payment|buy|purchase|order|delete|remove|transfer|confirm|post|publish|share|call|checkout)\\b",
            RegexOption.IGNORE_CASE
        )
        val tapLabel = action.text ?: action.label ?: action.value.orEmpty()
        if (action.action == Action.TAP && sensitiveTarget.containsMatchIn(tapLabel)) {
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
                val forecast = fetch("https://api.open-meteo.com/v1/forecast?current=temperature_2m,relative_humidity_2m,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=3&timezone=auto&latitude=" +
                    place.getDouble("latitude") + "&longitude=" + place.getDouble("longitude"))
                val now = forecast.getJSONObject("current")
                val daily = forecast.getJSONObject("daily")
                val dates = daily.getJSONArray("time")
                val highs = daily.getJSONArray("temperature_2m_max")
                val lows = daily.getJSONArray("temperature_2m_min")
                val rain = daily.getJSONArray("precipitation_probability_max")
                val days = (0 until dates.length()).joinToString("\n") { i ->
                    val date = dates.getString(i)
                    val day = try { SimpleDateFormat("EEE", Locale.ENGLISH).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)!!) }
                        catch (_: Exception) { date }
                    day + ": " + lows.getDouble(i).toInt() + "° / " + highs.getDouble(i).toInt() +
                        "° · Rain " + rain.optInt(i) + "%"
                }
                place.getString("name") + " · LIVE WEATHER\n" +
                    "Now: " + now.getDouble("temperature_2m") + "°C\n" +
                    "Humidity: " + now.getInt("relative_humidity_2m") + "% · Wind: " +
                    now.getDouble("wind_speed_10m") + " km/h\n\n3-DAY FORECAST\n" + days +
                    "\n\nSource: Open-Meteo."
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
