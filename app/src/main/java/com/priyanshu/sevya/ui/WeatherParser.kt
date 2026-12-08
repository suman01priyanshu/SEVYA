package com.priyanshu.sevya.ui

import com.priyanshu.sevya.agent.optText
import org.json.JSONObject
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Builds Open-Meteo requests and turns the answers into what the weather card shows. */
object WeatherParser {
    fun geocodeUrl(city: String): String =
        "https://geocoding-api.open-meteo.com/v1/search?count=1&name=" + URLEncoder.encode(city.trim(), "UTF-8")

    fun forecastUrl(latitude: Double, longitude: Double): String =
        "https://api.open-meteo.com/v1/forecast" +
            "?current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code,is_day" +
            "&daily=temperature_2m_max,temperature_2m_min,weather_code" +
            "&forecast_days=4&timezone=auto&latitude=$latitude&longitude=$longitude"

    private val FILLER = setOf(
        "mausam", "weather", "ka", "ki", "ke", "in", "of", "the", "batao", "bata", "do", "aaj", "kaisa", "kaisi",
        "hai", "kya", "mein", "me", "today", "todays", "whats", "what", "is", "how", "tell", "show", "dikhao",
        "abhi", "now", "current", "forecast", "temperature", "kal", "tomorrow", "please", "pls", "for", "outside",
        "kitna", "kitni", "hoga", "hogi", "tapman"
    )

    /** "What's the weather in Ludhiana today?" becomes "ludhiana"; empty when no city was named. */
    fun cityFrom(command: String): String =
        command.lowercase().replace(Regex("['\u2019]"), "").replace(Regex("[?!.,]"), " ").split(Regex("\\s+"))
            .filter { it.isNotBlank() && it !in FILLER }.joinToString(" ")

    fun parse(place: JSONObject, forecast: JSONObject, nowMs: Long): WeatherUi {
        val current = forecast.getJSONObject("current")
        val daily = forecast.getJSONObject("daily")
        val dates = daily.getJSONArray("time")
        val highs = daily.getJSONArray("temperature_2m_max")
        val lows = daily.getJSONArray("temperature_2m_min")
        val codes = daily.getJSONArray("weather_code")
        val days = (1 until dates.length()).take(3).map { i ->
            DayForecast(
                label = dayLabel(dates.getString(i)),
                low = lows.getDouble(i).roundToInt(),
                high = highs.getDouble(i).roundToInt(),
                code = codes.optInt(i)
            )
        }
        return WeatherUi(
            city = place.getString("name"),
            region = place.optText("admin1") ?: "",
            loading = false,
            tempC = current.getDouble("temperature_2m").roundToInt(),
            code = current.optInt("weather_code"),
            isDay = current.optInt("is_day", 1) == 1,
            humidity = current.optInt("relative_humidity_2m", -1).takeIf { it >= 0 },
            windKmh = current.getDouble("wind_speed_10m").roundToInt(),
            updatedMs = nowMs,
            days = days
        )
    }

    fun dayLabel(isoDate: String): String = try {
        LocalDate.parse(isoDate).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    } catch (_: Exception) {
        isoDate
    }

    /** The sentence shown in the chat and read aloud. */
    fun summary(w: WeatherUi): String {
        val temp = w.tempC ?: return w.city + " ka mausam abhi nahi mil paaya."
        val now = w.city + " mein abhi " + temp + "°C hai, " + WeatherCodes.describe(w.code) + " " +
            WeatherCodes.emoji(w.code, w.isDay)
        val tomorrow = w.days.firstOrNull()?.let {
            "\n\nKal: " + WeatherCodes.describe(it.code) + ", " + it.low + "°C / " + it.high + "°C " +
                WeatherCodes.emoji(it.code, true)
        } ?: ""
        return now + tomorrow
    }
}
