package com.priyanshu.sevya

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Reads only newly posted WhatsApp and Instagram notifications.
 * It does not inspect SMS, call notifications, or notification history.
 */
class MessageReader : NotificationListenerService() {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var last = ""

    private val allowedPackages = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.instagram.android"
    )

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { code ->
            ready = code == TextToSpeech.SUCCESS
            if (ready) tts?.language = Locale("hi", "IN")
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        if (!getSharedPreferences("sevya", MODE_PRIVATE).getBoolean("read", false)) return
        if (notification.packageName !in allowedPackages) return
        if (notification.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.notification.extras
        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (sender.isBlank() || body.isBlank()) return

        val line = "$sender ka message: ${body.take(300)}"
        if (line == last) return
        last = line
        announce(line)
    }

    private fun announce(line: String) {
        Handler(Looper.getMainLooper()).post {
            val screen = MainActivity.visible
            if (screen != null) screen.incoming(line)
            else if (ready) tts?.speak(line, TextToSpeech.QUEUE_ADD, null, "message")
        }
    }
}
