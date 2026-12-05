package com.theseuntaylor.vane.feature.widget.data

import com.google.gson.Gson
import com.theseuntaylor.vane.core.remote.model.WeatherForecastResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Ways the widget's saved forecast could be wrong:
 * - The current hour is listed as "upcoming", or more than five hours are kept.
 * - Hour labels aren't "HH:mm", or hours come out of order.
 * - A response without hourly weather codes crashes instead of saving -1.
 * - Today's high and low aren't today's, or a response without daily values crashes.
 * - "Updated" uses the time the response was read, not when it was observed, so a stale
 *   cached forecast looks fresh offline; or the place's UTC offset is ignored.
 * - A malformed time crashes the widget refresh.
 * - The place's name or coordinates aren't carried over.
 */
class WidgetWeatherSnapshotTest {

    private fun response(
        currentTime: String = "2026-11-28T14:15",
        utcOffsetSeconds: Int = 3600,
        hours: List<String> = (10..22).map { "2026-11-28T%02d:00".format(it) },
        hourlyCodes: List<Int>? = hours.indices.map { if (it % 2 == 0) 3 else 61 },
        daily: String? = """{"temperature_2m_max": [12.5], "temperature_2m_min": [4.0]}""",
    ): WeatherForecastResponse {
        val temperatures = hours.indices.map { 5.0 + it }
        val codes = hourlyCodes?.let { ""","weather_code": $it""" } ?: ""
        val dailyJson = daily?.let { ""","daily": $it""" } ?: ""
        val json = """
            {"latitude": 51.5, "longitude": -0.12, "utc_offset_seconds": $utcOffsetSeconds,
             "current": {"time": "$currentTime", "temperature_2m": 9.4, "weather_code": 61},
             "hourly": {"time": ${hours.map { "\"$it\"" }}, "temperature_2m": $temperatures $codes}
             $dailyJson}
        """
        return Gson().fromJson(json, WeatherForecastResponse::class.java)
    }

    @Test
    fun `keeps the place, current conditions and today's high and low`() {
        val snapshot = response().toWidgetSnapshot("London")
        assertEquals("London", snapshot.locationName)
        assertEquals(51.5, snapshot.latitude, 0.0)
        assertEquals(-0.12, snapshot.longitude, 0.0)
        assertEquals(9.4, snapshot.temperature, 0.0)
        assertEquals(61, snapshot.weatherCode)
        assertEquals(12.5, snapshot.high, 0.0)
        assertEquals(4.0, snapshot.low, 0.0)
    }

    @Test
    fun `upcoming hours start after the current hour and stop at five`() {
        val hours = response(currentTime = "2026-11-28T14:15").toWidgetSnapshot("London").upcomingHours
        assertEquals(listOf("15:00", "16:00", "17:00", "18:00", "19:00"), hours.map { it.hour })
        // 15:00 is the sixth hour from 10:00, so its temperature is 5 + 5.
        assertEquals(10.0, hours.first().temperature, 0.0)
        assertEquals(61, hours.first().weatherCode)
    }

    @Test
    fun `late in the day there are fewer upcoming hours`() {
        val hours = response(currentTime = "2026-11-28T21:30").toWidgetSnapshot("London").upcomingHours
        assertEquals(listOf("22:00"), hours.map { it.hour })
    }

    @Test
    fun `hours without weather codes are saved as -1`() {
        val hours = response(hourlyCodes = null).toWidgetSnapshot("London").upcomingHours
        assertTrue(hours.isNotEmpty())
        assertTrue(hours.all { it.weatherCode == -1 })
    }

    @Test
    fun `empty daily values fall back to the hourly high and low`() {
        val snapshot = response(daily = """{"temperature_2m_max": [], "temperature_2m_min": []}""").toWidgetSnapshot("London")
        assertEquals(17.0, snapshot.high, 0.0)
        assertEquals(5.0, snapshot.low, 0.0)
    }

    @Test
    fun `updated time is when the forecast was observed, in the place's offset`() {
        val snapshot = response(currentTime = "2026-11-28T14:15", utcOffsetSeconds = 3600).toWidgetSnapshot("London")
        val observed = LocalDateTime.parse("2026-11-28T14:15").toInstant(ZoneOffset.ofHours(1)).toEpochMilli()
        assertEquals(observed, snapshot.updatedAtMillis)
    }

    @Test
    fun `a malformed current time falls back to now instead of crashing`() {
        val before = System.currentTimeMillis()
        val snapshot = response(currentTime = "soon").toWidgetSnapshot("London")
        assertTrue(snapshot.updatedAtMillis in before..System.currentTimeMillis())
    }

    @Test
    fun `today's high and low, or nothing without daily values`() {
        assertEquals(12.5 to 4.0, response().todayHighAndLow())
        assertNull(response(daily = null).todayHighAndLow())
        assertNull(response(daily = """{"temperature_2m_max": [], "temperature_2m_min": []}""").todayHighAndLow())
    }
}
