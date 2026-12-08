package com.priyanshu.sevya.ui

/** Sample conversation used to check the layout: `adb shell am start ... --es sevya_demo 1`. */
object DemoData {
    fun weather(nowMs: Long) = WeatherUi(
        city = "Sangrur", region = "Punjab", loading = false, tempC = 18, code = 2, isDay = false,
        humidity = 78, windKmh = 8, updatedMs = nowMs,
        days = listOf(
            DayForecast("Tue", 17, 26, 0),
            DayForecast("Wed", 16, 25, 0),
            DayForecast("Thu", 15, 24, 1)
        )
    )

    fun messages(nowMs: Long): List<ChatMessage> {
        val w = weather(nowMs)
        val minute = 60_000L
        return listOf(
            ChatMessage(true, "What's the weather today?", nowMs - 5 * minute),
            ChatMessage(false, WeatherParser.summary(w), nowMs - 5 * minute + 3_000),
            ChatMessage(false, "", nowMs - 5 * minute + 4_000, weather = w),
            ChatMessage(true, "Mere liye kal subah 6 baje ka reminder laga do", nowMs - 2 * minute),
            ChatMessage(false, "Theek hai Priyanshu, reminder set kar diya. Kal subah 6 baje yaad dilaungi 💙", nowMs - 2 * minute + 2_000)
        )
    }
}
