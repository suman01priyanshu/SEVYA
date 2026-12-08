package com.priyanshu.sevya

import android.net.TrafficStats
import android.os.Handler
import android.os.Looper
import com.priyanshu.sevya.ui.UiState
import com.priyanshu.sevya.ui.UiText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Publishes the device's local clock and measured total network traffic to [UiState] every second. */
class LiveStatusMonitor {
    private val handler = Handler(Looper.getMainLooper())
    private var previousRx = TrafficStats.getTotalRxBytes()
    private var previousTx = TrafficStats.getTotalTxBytes()
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            val now = Date()
            UiState.date.value = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(now)
            UiState.clockTime.value = SimpleDateFormat("hh:mm:ss", Locale.getDefault()).format(now)
            UiState.clockSuffix.value = SimpleDateFormat("a", Locale.getDefault()).format(now).uppercase()
            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()
            UiState.network.value =
                if (previousRx >= 0L && previousTx >= 0L && rx >= previousRx && tx >= previousTx) {
                    "↓ ${UiText.rate(rx - previousRx)}  ↑ ${UiText.rate(tx - previousTx)}"
                } else {
                    "Network stats unavailable"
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
}
