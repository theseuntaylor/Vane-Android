package com.theseuntaylor.vane.feature.alerts.domain

import com.theseuntaylor.vane.core.remote.model.Minutely15
import com.theseuntaylor.vane.core.remote.model.PrecipitationNowcast
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Ways the rain and snow check could fail, so an alert comes too early, too late, twice or never:
 * - A slot that has already ended still counts.
 * - Rain that has already started is reported as upcoming (an alert while it's raining).
 * - Rain further ahead than 90 minutes is reported, or rain at exactly 90 minutes is missed.
 * - Drizzle or fog triggers an alert.
 * - Sleet (a rain code with snowfall) is reported as rain, not snow.
 * - Thunderstorms aren't reported.
 * - The forecast's UTC offset is ignored, so the start time is hours off.
 * - A later, heavier slot is picked instead of the first wet one.
 * - A missing code, a short list or a malformed time crashes the check.
 */
class UpcomingPrecipitationTest {

    // Open-Meteo times are local to the place; this one is UTC+2.
    private val offsetSeconds = 2 * 60 * 60
    private val firstSlot = "2026-11-28T14:00"

    private fun millisAt(local: String) =
        LocalDateTime.parse(local).toInstant(ZoneOffset.ofTotalSeconds(offsetSeconds)).toEpochMilli()

    private val now = millisAt(firstSlot)

    /** Consecutive 15-minute slots from [firstSlot], one per weather code. */
    private fun nowcast(vararg codes: Int?, snowfall: List<Double?> = codes.map { 0.0 }): PrecipitationNowcast {
        val start = LocalDateTime.parse(firstSlot)
        return PrecipitationNowcast(
            utcOffsetSeconds = offsetSeconds,
            minutely15 = Minutely15(
                time = codes.indices.map { start.plusMinutes(15L * it).toString() },
                weatherCode = codes.toList(),
                snowfall = snowfall,
            ),
        )
    }

    private fun upcoming(kind: PrecipitationKind, local: String) =
        NowcastResult.Upcoming(UpcomingPrecipitation(kind, millisAt(local)))

    @Test
    fun `dry slots are dry`() {
        assertEquals(NowcastResult.Dry, nowcast(0, 1, 2, 3, 3, 2).findUpcomingPrecipitation(now))
    }

    @Test
    fun `rain in 30 minutes is upcoming, at the slot's start in the place's offset`() {
        assertEquals(upcoming(PrecipitationKind.RAIN, "2026-11-28T14:30"), nowcast(3, 3, 61).findUpcomingPrecipitation(now))
    }

    @Test
    fun `rain in the slot under way is already falling`() {
        assertEquals(NowcastResult.AlreadyFalling, nowcast(63, 63).findUpcomingPrecipitation(now + 5 * 60_000))
    }

    @Test
    fun `a wet slot that has ended doesn't count`() {
        // 14:00-14:15 was wet; at 14:15 it's over and the rest is dry.
        assertEquals(NowcastResult.Dry, nowcast(61, 3, 3).findUpcomingPrecipitation(millisAt("2026-11-28T14:15")))
    }

    @Test
    fun `rain at exactly 90 minutes counts, and later doesn't`() {
        val dryThenRain = { dry: Int -> nowcast(*(List(dry) { 3 } + 61).toTypedArray()) }
        // Slot 6 starts at 15:30, 90 minutes from now.
        assertEquals(upcoming(PrecipitationKind.RAIN, "2026-11-28T15:30"), dryThenRain(6).findUpcomingPrecipitation(now))
        assertEquals(NowcastResult.Dry, dryThenRain(7).findUpcomingPrecipitation(now))
    }

    @Test
    fun `drizzle and fog don't count`() {
        assertEquals(NowcastResult.Dry, nowcast(45, 48, 51, 53, 55, 56, 57).findUpcomingPrecipitation(now))
    }

    @Test
    fun `snow codes are snow`() {
        listOf(71, 73, 75, 77, 85, 86).forEach {
            assertEquals("code $it", upcoming(PrecipitationKind.SNOW, "2026-11-28T14:15"), nowcast(3, it).findUpcomingPrecipitation(now))
        }
    }

    @Test
    fun `rain with snowfall is sleet, reported as snow`() {
        val sleet = nowcast(3, 66, snowfall = listOf(0.0, 0.2))
        assertEquals(upcoming(PrecipitationKind.SNOW, "2026-11-28T14:15"), sleet.findUpcomingPrecipitation(now))
    }

    @Test
    fun `thunderstorms are reported`() {
        listOf(95, 96, 99).forEach {
            assertEquals("code $it", upcoming(PrecipitationKind.THUNDERSTORM, "2026-11-28T14:15"), nowcast(3, it).findUpcomingPrecipitation(now))
        }
    }

    @Test
    fun `the first wet slot wins over a heavier later one`() {
        assertEquals(upcoming(PrecipitationKind.RAIN, "2026-11-28T14:15"), nowcast(3, 61, 95, 75).findUpcomingPrecipitation(now))
    }

    @Test
    fun `missing codes, short lists and bad times are skipped`() {
        val gaps = PrecipitationNowcast(
            utcOffsetSeconds = offsetSeconds,
            minutely15 = Minutely15(
                time = listOf("2026-11-28T14:00", "not a time", "2026-11-28T14:30", "2026-11-28T14:45"),
                weatherCode = listOf(null, 61, 3),
                snowfall = emptyList(),
            ),
        )
        assertEquals(NowcastResult.Dry, gaps.findUpcomingPrecipitation(now))
    }
}
