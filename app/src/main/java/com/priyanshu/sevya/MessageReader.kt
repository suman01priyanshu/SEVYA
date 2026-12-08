package com.priyanshu.sevya

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.util.Locale

class MessageReader : NotificationListenerService() {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var last = ""

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { code ->
            ready = code == TextToSpeech.SUCCESS
            if (ready) tts?.language = Locale("hi", "IN")
        }
    }

    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }

    override fun onNotificationPosted(sbnOrNull: StatusBarNotification?) {
        val sbn = sbnOrNull ?: return
        if (!getSharedPreferences("sevya", MODE_PRIVATE).getBoolean("read", false)) return
        val apps = setOf("com.whatsapp", "com.whatsapp.w4b", "com.instagram.android", Telephony.Sms.getDefaultSmsPackage(this))
        if (sbn.notification.category != Notification.CATEGORY_CALL && sbn.packageName !in apps) return
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = sbn.notification.extras
        if (sbn.notification.category == Notification.CATEGORY_CALL) {
            val caller = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
            val kind = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            if (kind.contains("incoming", true) && caller != last) { last = caller; announce(caller + " ka call aa raha hai") }
            return
        }
        val from = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        var body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return
        if (SecretMessageFilter.looksSensitive(body))
            body = "Is message mein code ho sakta hai, isliye nahi padh rahi."
        val line = from + " ka message: " + body.take(300)
        if (line == last) return
        last = line
        announce(line)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null && sbn.notification.category == Notification.CATEGORY_CALL) last = ""
    }

    private fun announce(line: String) {
        Handler(Looper.getMainLooper()).post {
            val screen = MainActivity.visible
            if (screen != null) screen.incoming(line)
            else if (ready) {
                val spoken = SpeechText.forSpeech(line)
                if (spoken.isNotBlank()) tts?.speak(spoken, TextToSpeech.QUEUE_ADD, null, "msg")
            }
        }
    }
}
