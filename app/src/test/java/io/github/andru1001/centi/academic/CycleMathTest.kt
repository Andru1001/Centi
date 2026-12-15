package io.github.andru1001.centi.academic

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CycleMathTest {
    private val start = 20689L // lunes 24-ago-2026

    @Test fun start_isMonday() = assertEquals(LocalDate.of(2026, 8, 24), CycleMath.monday(start))

    @Test fun friday_weeks() {
        assertEquals(LocalDate.of(2026, 9, 11), CycleMath.fridayOfWeek(start, 3))
        assertEquals(LocalDate.of(2026, 10, 2), CycleMath.fridayOfWeek(start, 6))
        assertEquals(LocalDate.of(2026, 12, 11), CycleMath.fridayOfWeek(start, 16))
    }

    @Test fun weekOf() {
        assertEquals(7, CycleMath.weekOf(start, 16, LocalDate.of(2026, 10, 9)))
        assertEquals(null, CycleMath.weekOf(start, 16, LocalDate.of(2026, 8, 20)))
        assertEquals(0, CycleMath.rawWeek(start, LocalDate.of(2026, 8, 20)))
    }

    @Test fun end_isSunday() = assertEquals(LocalDate.of(2026, 12, 13), CycleMath.endDate(start, 16))

    @Test fun status() {
        assertEquals(CycleStatus.After, CycleMath.status(start, 16, LocalDate.of(2026, 12, 15)))
        assertEquals(CycleStatus.Before(4), CycleMath.status(start, 16, LocalDate.of(2026, 8, 20)))
        assertEquals(CycleStatus.During(1, 1 / 112f), CycleMath.status(start, 16, LocalDate.of(2026, 8, 24)))
        assertEquals(CycleStatus.During(16, 1f), CycleMath.status(start, 16, LocalDate.of(2026, 12, 13)))
    }

    @Test fun doneWindow() {
        val w = CycleMath.doneWindow(start, 16)
        assertEquals(LocalDate.of(2026, 8, 10), w.start)
        assertEquals(LocalDate.of(2027, 1, 10), w.endInclusive)
    }
}
