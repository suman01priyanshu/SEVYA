package com.priyanshu.sevya.ui

enum class Screen { HOME, CHAT }

/** One chat bubble. A message with [weather] set is drawn as a weather card instead of text. */
data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val timeMs: Long,
    val weather: WeatherUi? = null
)

data class DayForecast(val label: String, val low: Int, val high: Int, val code: Int)

data class WeatherUi(
    val city: String = "Sangrur",
    val region: String = "",
    val loading: Boolean = true,
    val error: String? = null,
    val tempC: Int? = null,
    val code: Int = 0,
    val isDay: Boolean = true,
    val humidity: Int? = null,
    val windKmh: Int? = null,
    val updatedMs: Long = 0L,
    /** The next three days, starting tomorrow. */
    val days: List<DayForecast> = emptyList()
) {
    val place: String get() = if (region.isBlank()) city else "$city, $region"
}

data class RecentItem(val title: String, val subtitle: String)
