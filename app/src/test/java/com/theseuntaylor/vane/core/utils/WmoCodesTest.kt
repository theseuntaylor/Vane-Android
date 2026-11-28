package com.theseuntaylor.vane.core.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Ways the WMO code lookup could fail:
 * - Two entries share a code, so one description can never be found.
 * - A code Open-Meteo sends is missing, so the app shows no description.
 * - An unknown code crashes instead of returning nothing.
 * - Hail codes 96 and 99 are swapped (they're listed out of order).
 */
class WmoCodesTest {

    // Every weather code Open-Meteo documents.
    private val openMeteoCodes = listOf(
        0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99,
    )

    @Test
    fun `codes are unique`() {
        val codes = WmoCodes.entries.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test
    fun `every Open-Meteo code has an entry`() {
        openMeteoCodes.forEach { assertEquals(it, WmoCodes.getByValue(it)?.code) }
    }

    @Test
    fun `hail codes map to the right storm`() {
        assertEquals(WmoCodes.THUNDERSTORM_WITH_SLIGHT_HAIL, WmoCodes.getByValue(96))
        assertEquals(WmoCodes.THUNDERSTORM_WITH_HEAVY_HAIL, WmoCodes.getByValue(99))
    }

    @Test
    fun `unknown codes give nothing`() {
        listOf(-1, 4, 50, 100).forEach { assertNull("code $it", WmoCodes.getByValue(it)) }
    }
}
