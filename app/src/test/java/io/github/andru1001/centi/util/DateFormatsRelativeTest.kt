package io.github.andru1001.centi.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DateFormatsRelativeTest {
    private val today = LocalDate.of(2026, 12, 15)

    @Test
    fun relativeDue_cases() {
        assertEquals("Hoy", DateFormats.relativeDue(today, today))
        assertEquals("Mañana", DateFormats.relativeDue(today.plusDays(1), today))
        assertEquals("En 3 días", DateFormats.relativeDue(today.plusDays(3), today))
        assertEquals("Venció ayer", DateFormats.relativeDue(today.minusDays(1), today))
        assertEquals("Vencida hace 2 días", DateFormats.relativeDue(today.minusDays(2), today))
    }

    @Test
    fun shortDate_format() {
        assertEquals("16 dic", DateFormats.shortDate(LocalDate.of(2026, 12, 16)))
        assertEquals("5 ene", DateFormats.shortDate(LocalDate.of(2027, 1, 5)))
    }
}
