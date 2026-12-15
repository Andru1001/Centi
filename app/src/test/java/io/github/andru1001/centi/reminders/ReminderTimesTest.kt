package io.github.andru1001.centi.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderTimesTest {
    private val madrid = ZoneId.of("Europe/Madrid")

    private fun at(date: LocalDate, hour: Int, minute: Int = 0): Instant =
        LocalDateTime.of(date, java.time.LocalTime.of(hour, minute)).atZone(madrid).toInstant()

    private val today = LocalDate.of(2026, 12, 14)

    @Test
    fun eventInFiveDays_hasTwoTriggers() {
        val result = computeTriggers(today.plusDays(5), at(today, 10), madrid)
        assertEquals(listOf(2, 1), result.map { it.first })
    }

    @Test
    fun eventTomorrowAfterNineToday_hasNoTriggers() {
        val result = computeTriggers(today.plusDays(1), at(today, 10), madrid)
        assertTrue(result.isEmpty())
    }

    @Test
    fun eventDayAfterTomorrow_beforeNine_hasTwoTriggers() {
        val result = computeTriggers(today.plusDays(2), at(today, 8), madrid)
        assertEquals(listOf(2, 1), result.map { it.first })
    }

    @Test
    fun eventDayAfterTomorrow_afterNine_hasOnlyOneDayTrigger() {
        val result = computeTriggers(today.plusDays(2), at(today, 9, 30), madrid)
        assertEquals(listOf(1), result.map { it.first })
    }

    @Test
    fun triggersStayAtNineLocalAcrossDstChange() {
        // En Madrid el horario cambia el 25/10/2026 (CEST -> CET).
        val due = LocalDate.of(2026, 10, 26)
        val result = computeTriggers(due, at(LocalDate.of(2026, 10, 1), 12), madrid)
        assertEquals(2, result.size)
        result.forEach { (_, instant) ->
            val local = instant.atZone(madrid)
            assertEquals(9, local.hour)
            assertEquals(0, local.minute)
        }
        assertEquals(LocalDate.of(2026, 10, 24), result[0].second.atZone(madrid).toLocalDate())
        assertEquals(LocalDate.of(2026, 10, 25), result[1].second.atZone(madrid).toLocalDate())
    }
}
