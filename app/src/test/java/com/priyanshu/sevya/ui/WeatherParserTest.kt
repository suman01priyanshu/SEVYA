package com.priyanshu.sevya.ui

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherParserTest {
    private val place = JSONObject("""{"name":"Sangrur","admin1":"Punjab","latitude":30.2,"longitude":75.8}""")
    private val forecast = JSONObject(
        """{"current":{"temperature_2m":17.6,"relative_humidity_2m":78,"wind_speed_10m":8.2,"weather_code":2,"is_day":0},
        "daily":{"time":["2025-12-08","2025-12-09","2025-12-10","2025-12-11"],
        "temperature_2m_max":[24.1,26.3,25.4,24.0],"temperature_2m_min":[12.0,16.6,15.5,14.9],
        "weather_code":[2,0,0,1]}}"""
    )

    @Test fun parsesCurrentConditions() {
        val w = WeatherParser.parse(place, forecast, 1234L)
        assertEquals("Sangrur, Punjab", w.place)
        assertEquals(18, w.tempC)
        assertEquals(78, w.humidity)
        assertEquals(8, w.windKmh)
        assertEquals(2, w.code)
        assertEquals(false, w.isDay)
        assertEquals(1234L, w.updatedMs)
        assertEquals(false, w.loading)
    }

    @Test fun forecastStartsTomorrowAndHasThreeDays() {
        val w = WeatherParser.parse(place, forecast, 0L)
        assertEquals(listOf("Tue", "Wed", "Thu"), w.days.map { it.label })
        assertEquals(17, w.days[0].low)
        assertEquals(26, w.days[0].high)
        assertEquals(0, w.days[0].code)
    }

    @Test fun regionIsOptional() {
        val bare = JSONObject("""{"name":"Nowhere","latitude":1.0,"longitude":2.0}""")
        assertEquals("Nowhere", WeatherParser.parse(bare, forecast, 0L).place)
        val nulled = JSONObject("""{"name":"Nowhere","admin1":null,"latitude":1.0,"longitude":2.0}""")
        assertEquals("Nowhere", WeatherParser.parse(nulled, forecast, 0L).place)
    }

    @Test fun summaryMentionsNowAndTomorrow() {
        val text = WeatherParser.summary(WeatherParser.parse(place, forecast, 0L))
        assertTrue(text, text.startsWith("Sangrur mein abhi 18°C hai, Partly Cloudy"))
        assertTrue(text, text.contains("Kal: Clear Sky, 17°C / 26°C"))
    }

    @Test fun cityIsPulledOutOfTheSentence() {
        assertEquals("", WeatherParser.cityFrom("what's the weather today?"))
        assertEquals("delhi", WeatherParser.cityFrom("delhi ka mausam"))
        assertEquals("new delhi", WeatherParser.cityFrom("weather in new delhi"))
        assertEquals("ludhiana", WeatherParser.cityFrom("ludhiana ka mausam batao"))
        assertEquals("", WeatherParser.cityFrom("aaj ka mausam kaisa hai"))
    }

    @Test fun urlsAreEncoded() {
        assertTrue(WeatherParser.geocodeUrl(" New Delhi ").endsWith("name=New+Delhi"))
        val url = WeatherParser.forecastUrl(30.2, 75.8)
        assertTrue(url.contains("forecast_days=4"))
        assertTrue(url.contains("latitude=30.2&longitude=75.8"))
    }
}
