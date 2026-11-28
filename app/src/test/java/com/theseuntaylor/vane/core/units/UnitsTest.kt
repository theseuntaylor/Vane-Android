package com.theseuntaylor.vane.core.units

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

/**
 * Ways unit conversion and time formatting could fail:
 * - Celsius is converted when it should pass through, or Fahrenheit uses the wrong formula.
 * - Temperatures are truncated instead of rounded, or negative values round the wrong way.
 * - The degree sign is missing, or a unit letter is added.
 * - Wind uses a rounded mile (1.6 km) or a wrong m/s factor, or the wrong label.
 * - Light rain in inches shows as 0.0 because it keeps one decimal.
 * - Decimals ignore the user's locale (a comma in German).
 * - A 12- or 24-hour choice in Settings is ignored, or "follow the system" ignores the device.
 * - Midnight shows as "0:00 AM" on a 12-hour clock.
 * - A malformed time crashes instead of being shown as it came.
 */
class UnitsTest {

    private val defaultLocale = Locale.getDefault()

    @Before
    fun useUsLocale() = Locale.setDefault(Locale.US)

    @After
    fun restoreLocale() = Locale.setDefault(defaultLocale)

    private val celsius = Units(temperature = TemperatureUnit.CELSIUS)
    private val fahrenheit = Units(temperature = TemperatureUnit.FAHRENHEIT)

    @Test
    fun `celsius passes through, rounded`() {
        assertEquals(21, celsius.temperatureValue(21.4))
        assertEquals(22, celsius.temperatureValue(21.5))
        assertEquals(-3, celsius.temperatureValue(-2.6))
    }

    @Test
    fun `fahrenheit uses the exact formula`() {
        assertEquals(32, fahrenheit.temperatureValue(0.0))
        assertEquals(212, fahrenheit.temperatureValue(100.0))
        assertEquals(-40, fahrenheit.temperatureValue(-40.0))
        // 21.7 °C is 71.06 °F.
        assertEquals(71, fahrenheit.temperatureValue(21.7))
    }

    @Test
    fun `temperature has a degree sign and no unit letter`() {
        assertEquals("21°", celsius.formatTemperature(21.0))
        assertEquals("70°", fahrenheit.formatTemperature(21.0))
        assertEquals("-5°", celsius.formatTemperature(-5.0))
    }

    @Test
    fun `wind speed in each unit, with its label`() {
        assertEquals("16.1" to "km/h", Units(windSpeed = WindSpeedUnit.KILOMETRES_PER_HOUR).windSpeedValue(16.09344))
        // An exact mile: 16.09344 km is 10 miles, where 1.6 km would give 10.1.
        assertEquals("10.0" to "mph", Units(windSpeed = WindSpeedUnit.MILES_PER_HOUR).windSpeedValue(16.09344))
        assertEquals("10.0" to "m/s", Units(windSpeed = WindSpeedUnit.METRES_PER_SECOND).windSpeedValue(36.0))
    }

    @Test
    fun `precipitation in millimetres keeps one decimal`() {
        assertEquals("0.3" to "mm", Units(precipitation = PrecipitationUnit.MILLIMETRES).precipitationValue(0.3))
    }

    @Test
    fun `light rain in inches doesn't show as zero`() {
        val inches = Units(precipitation = PrecipitationUnit.INCHES)
        assertEquals("0.01" to "in", inches.precipitationValue(0.3))
        assertEquals("1.00" to "in", inches.precipitationValue(25.4))
    }

    @Test
    fun `decimals follow the default locale`() {
        Locale.setDefault(Locale.GERMANY)
        assertEquals("2,5" to "km/h", Units().windSpeedValue(2.5))
    }

    @Test
    fun `a clock that follows the system uses the device's setting`() {
        val system = Units(clock = ClockFormat.SYSTEM)
        assertEquals("14:30", system.formatTime("2026-11-16T14:30", deviceUses24Hour = true, Locale.US))
        assertEquals("2:30 PM", system.formatTime("2026-11-16T14:30", deviceUses24Hour = false, Locale.US))
    }

    @Test
    fun `a clock chosen in Settings overrides the device`() {
        assertEquals("2:30 PM", Units(clock = ClockFormat.TWELVE_HOUR).formatTime("2026-11-16T14:30", deviceUses24Hour = true, Locale.US))
        assertEquals("14:30", Units(clock = ClockFormat.TWENTY_FOUR_HOUR).formatTime("2026-11-16T14:30", deviceUses24Hour = false, Locale.US))
    }

    @Test
    fun `midnight and noon on a 12-hour clock`() {
        val twelve = Units(clock = ClockFormat.TWELVE_HOUR)
        assertEquals("12:00 AM", twelve.formatTime("2026-11-16T00:00", deviceUses24Hour = false, Locale.US))
        assertEquals("12:00 PM", twelve.formatTime("2026-11-16T12:00", deviceUses24Hour = false, Locale.US))
        assertEquals("00:05", Units(clock = ClockFormat.TWENTY_FOUR_HOUR).formatTime("2026-11-16T00:05", deviceUses24Hour = false, Locale.US))
    }

    @Test
    fun `clock times saved by the widget format the same way`() {
        assertEquals("9:00 PM", Units(clock = ClockFormat.TWELVE_HOUR).formatClockTime("21:00", deviceUses24Hour = true, Locale.US))
        assertEquals("21:00", Units().formatClockTime("21:00", deviceUses24Hour = true, Locale.US))
    }

    @Test
    fun `a malformed time is shown as it came`() {
        assertEquals("soon", Units().formatTime("soon", deviceUses24Hour = true, Locale.US))
        assertEquals("2026-11-16", Units().formatTime("2026-11-16", deviceUses24Hour = true, Locale.US))
        assertEquals("25:00", Units().formatClockTime("25:00", deviceUses24Hour = true, Locale.US))
    }
}
