package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HeavyWeekTest {
    private val start = 20689L // lunes 2026-08-24

    private fun t(type: EventType, d: String, w: Double) = LoadTask(type, LocalDate.parse(d), w)
    private fun weeks(vararg x: LoadTask) = HeavyWeek.weeks(x.toList(), start, 18)

    @Test
    fun twoBigExams() {
        val w = weeks(t(EventType.EE, "2026-11-05", 20.0), t(EventType.EE, "2026-11-06", 20.0))
        assertEquals(1, w.size)
        assertEquals(11, w[0].week)
        assertEquals(2, w[0].count)
        assertEquals(40.0, w[0].totalWeight, 0.0)
        assertEquals("2 exámenes", w[0].description)
        assertEquals("40", w[0].totalText)
    }

    @Test
    fun upcomingWindow() {
        val tasks = listOf(t(EventType.EE, "2026-11-05", 20.0), t(EventType.EE, "2026-11-06", 20.0))
        val monday = HeavyWeek.weeks(tasks, start, 18)[0].monday
        assertNotNull(HeavyWeek.upcoming(tasks, start, 18, monday.minusDays(7)))
        assertNotNull(HeavyWeek.upcoming(tasks, start, 18, monday.minusDays(1)))
        assertNull(HeavyWeek.upcoming(tasks, start, 18, monday.minusDays(8)))
        assertNull(HeavyWeek.upcoming(tasks, start, 18, monday))
    }

    @Test
    fun heavyBySum() {
        val w = weeks(t(EventType.TI, "2026-11-03", 15.0), t(EventType.PR, "2026-11-04", 15.0), t(EventType.LB, "2026-11-05", 10.0))
        assertEquals(1, w.size)
        assertEquals("3 evaluaciones", w[0].description)
    }

    @Test
    fun notHeavy() {
        assertTrue(weeks(t(EventType.EE, "2026-11-03", 25.0), t(EventType.TI, "2026-11-04", 10.0)).isEmpty())
        assertTrue(weeks(t(EventType.EE, "2026-11-03", 19.9), t(EventType.TI, "2026-11-04", 20.0)).isEmpty())
    }

    @Test
    fun twoTypes() {
        val w = weeks(t(EventType.EE, "2026-11-03", 20.0), t(EventType.TI, "2026-11-04", 20.0))
        assertEquals("1 examen y 1 trabajo", w[0].description)
        val w2 = weeks(t(EventType.TI, "2026-11-03", 20.0), t(EventType.EE, "2026-11-04", 25.0))
        assertEquals("1 examen y 1 trabajo", w2[0].description)
    }

    @Test
    fun outsideCycleIgnored() {
        assertTrue(weeks(t(EventType.EE, "2027-03-03", 30.0), t(EventType.EE, "2027-03-04", 30.0)).isEmpty())
    }
}
