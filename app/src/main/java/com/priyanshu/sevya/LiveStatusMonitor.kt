package com.priyanshu.sevya

import android.net.TrafficStats
import android.os.Handler
import android.os.Looper
import com.priyanshu.sevya.ui.UiText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Publishes the device's local clock and measured total network traffic deltas to the home screen. */
class LiveStatusMonitor(
    private val dateView: UiText,
    private val clockView: UiText,
    private val networkView: UiText
) {
    private val handler = Handler(Looper.getMainLooper())
    private var previousRx = TrafficStats.getTotalRxBytes()
    private var previousTx = TrafficStats.getTotalTxBytes()
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            val now = Date()
            dateView.text = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(now)
            clockView.text = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(now)
            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()
            if (previousRx >= 0L && previousTx >= 0L && rx >= previousRx && tx >= previousTx) {
                networkView.text = "↓ ${rate(rx - previousRx)}  ↑ ${rate(tx - previousTx)}"
            } else {
                networkView.text = "Network stats unavailable"
            }
            previousRx = rx
            previousTx = tx
            handler.postDelayed(this, 1000L)
        }
    }

    fun start() {
        if (running) return
        running = true
        previousRx = TrafficStats.getTotalRxBytes()
        previousTx = TrafficStats.getTotalTxBytes()
        handler.post(tick)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(tick)
    }

    private fun rate(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB/s", bytes / 1048576.0)
        bytes >= 1024L -> String.format(Locale.US, "%.0f KB/s", bytes / 1024.0)
        else -> "$bytes B/s"
    }
}
