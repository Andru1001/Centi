package io.github.andru1001.centi.academic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StartPlanTest {
    @Test
    fun leadDays() {
        assertEquals(14, StartPlan.leadDays(25.0))
        assertEquals(7, StartPlan.leadDays(24.9))
        assertEquals(7, StartPlan.leadDays(15.0))
        assertEquals(3, StartPlan.leadDays(14.9))
        assertEquals(3, StartPlan.leadDays(5.0))
        assertNull(StartPlan.leadDays(4.9))
        assertNull(StartPlan.leadDays(null))
    }

    @Test
    fun startAndWindow() {
        val due = LocalDate.of(2026, 11, 20)
        assertEquals(LocalDate.of(2026, 11, 13), StartPlan.startDate(due, 20.0))
        assertNull(StartPlan.startDate(due, 2.0))
        assertTrue(StartPlan.inWindow(due, 20.0, LocalDate.of(2026, 11, 13)))
        assertTrue(StartPlan.inWindow(due, 20.0, LocalDate.of(2026, 11, 19)))
        assertFalse(StartPlan.inWindow(due, 20.0, LocalDate.of(2026, 11, 20)))
        assertFalse(StartPlan.inWindow(due, 20.0, LocalDate.of(2026, 11, 12)))
        assertFalse(StartPlan.inWindow(due, null, LocalDate.of(2026, 11, 15)))
    }

    @Test
    fun effectiveStart() {
        val due = LocalDate.of(2026, 11, 20)
        assertEquals(LocalDate.of(2026, 11, 16), StartPlan.effectiveStart(due, 20.0, LocalDate.of(2026, 11, 16)))
        assertEquals(LocalDate.of(2026, 11, 13), StartPlan.effectiveStart(due, 20.0, LocalDate.of(2026, 11, 1)))
        assertEquals(LocalDate.of(2026, 11, 13), StartPlan.effectiveStart(due, 20.0, null))
        assertNull(StartPlan.effectiveStart(due, 1.0, null))
    }
}
