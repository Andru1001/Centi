package io.github.andru1001.centi.reminders

import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ReminderTimesTest {
    private val lima = ZoneId.of("America/Lima")
    private val madrid = ZoneId.of("Europe/Madrid")

    private fun at(zone: ZoneId, date: LocalDate, hour: Int, minute: Int = 0): Instant =
        LocalDateTime.of(date, LocalTime.of(hour, minute)).atZone(zone).toInstant()

    private val now = at(lima, LocalDate.of(2026, 10, 1), 10)

    private fun offsets(type: EventType, kind: ValueKind, value: Double?, weighted: Boolean = true) =
        reminderOffsets(type, kind, value, weighted)

    // ---- offsets según el peso

    @Test fun heavyExam_7_3_1() = assertEquals(listOf(7, 3, 1), offsets(EventType.EE, ValueKind.PERCENT, 30.0))
    @Test fun exactly25_7_3_1() = assertEquals(listOf(7, 3, 1), offsets(EventType.EE, ValueKind.PERCENT, 25.0))
    @Test fun just24_3_1() = assertEquals(listOf(3, 1), offsets(EventType.EE, ValueKind.PERCENT, 24.9))
    @Test fun exactly10_3_1() = assertEquals(listOf(3, 1), offsets(EventType.EE, ValueKind.PERCENT, 10.0))
    @Test fun just9_1() = assertEquals(listOf(1), offsets(EventType.EE, ValueKind.PERCENT, 9.99))
    @Test fun noValue_1() = assertEquals(listOf(1), offsets(EventType.EE, ValueKind.PERCENT, null))
    @Test fun points_1() = assertEquals(listOf(1), offsets(EventType.EE, ValueKind.POINTS, 50.0))
    @Test fun event_1() = assertEquals(listOf(1), offsets(EventType.CHARLA, ValueKind.NONE, null))
    @Test fun unweightedExam_2_1() =
        assertEquals(listOf(2, 1), offsets(EventType.EE, ValueKind.PERCENT, 30.0, weighted = false))
    @Test fun unweightedEvent_2_1() =
        assertEquals(listOf(2, 1), offsets(EventType.CHARLA, ValueKind.NONE, null, weighted = false))

    // ---- disparadores

    @Test
    fun threeTriggersAtNineLocal() {
        val result = computeTriggers(LocalDate.of(2026, 10, 20), listOf(7, 3, 1), now, lima)
        assertEquals(listOf(7, 3, 1), result.map { it.first })
        assertEquals(
            listOf(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 17), LocalDate.of(2026, 10, 19)),
            result.map { it.second.atZone(lima).toLocalDate() },
        )
        result.forEach { assertEquals(LocalTime.of(9, 0), it.second.atZone(lima).toLocalTime()) }
    }

    @Test
    fun pastOffsetsAreDropped() {
        val result = computeTriggers(LocalDate.of(2026, 10, 4), listOf(7, 3, 1), now, lima)
        assertEquals(listOf(1), result.map { it.first })
        assertEquals(at(lima, LocalDate.of(2026, 10, 3), 9), result[0].second)
    }

    @Test
    fun tomorrowAfterNine_hasNoTriggers() {
        assertTrue(computeTriggers(LocalDate.of(2026, 10, 2), listOf(1), now, lima).isEmpty())
    }

    @Test
    fun triggersStayAtNineLocalAcrossDstChange() {
        // En Madrid el horario cambia el 25/10/2026 (CEST -> CET).
        val due = LocalDate.of(2026, 10, 26)
        val result = computeTriggers(due, listOf(2, 1), at(madrid, LocalDate.of(2026, 10, 1), 12), madrid)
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
