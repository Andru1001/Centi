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

class CardFormatsTest {
    @org.junit.Test
    fun cardDateAndWeekday() {
        org.junit.Assert.assertEquals("Viernes 9 de octubre", DateFormats.cardDate(LocalDate.of(2026, 10, 9)))
        org.junit.Assert.assertEquals("jue", DateFormats.weekdayShort(LocalDate.of(2026, 10, 8)))
    }

    @org.junit.Test
    fun valueCorner() {
        val k = io.github.andru1001.centi.data.ValueKind.PERCENT
        org.junit.Assert.assertEquals("20%" to "de la nota", ValueFormats.corner(k, 20.0, "", true, "EE"))
        org.junit.Assert.assertEquals("5%" to "de la nota EVC", ValueFormats.corner(k, 5.0, "de la nota EVC", true, "TI"))
        org.junit.Assert.assertEquals(
            "2p" to "puntos",
            ValueFormats.corner(io.github.andru1001.centi.data.ValueKind.POINTS, 2.0, "", true, "PR"),
        )
        org.junit.Assert.assertEquals(
            "TA" to "sin peso",
            ValueFormats.corner(io.github.andru1001.centi.data.ValueKind.NONE, null, "", true, "TA"),
        )
        org.junit.Assert.assertEquals("★" to "Evento", ValueFormats.corner(k, null, "", false, ""))
        org.junit.Assert.assertEquals("15% · nota de EVC", ValueFormats.label(k, 15.0, "nota de EVC"))
    }
}
