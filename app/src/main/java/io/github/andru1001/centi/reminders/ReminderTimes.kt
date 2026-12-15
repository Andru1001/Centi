package io.github.andru1001.centi.reminders

import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Todos los desplazamientos posibles (para cancelar). Siempre < 10 por el requestCode. */
val ALL_REMINDER_OFFSETS = listOf(7, 3, 2, 1)
val REMINDER_TIME: LocalTime = LocalTime.of(9, 0)

/** Días de aviso según el peso de la tarea (REQ §9). */
fun reminderOffsets(type: EventType, valueKind: ValueKind, value: Double?, weighted: Boolean): List<Int> = when {
    !weighted -> listOf(2, 1)
    !type.isAcademic -> listOf(1)
    valueKind != ValueKind.PERCENT || value == null -> listOf(1)
    value >= 25.0 -> listOf(7, 3, 1)
    value >= 10.0 -> listOf(3, 1)
    else -> listOf(1)
}

/**
 * Devuelve pares (offset en días, instante) a las 9:00 locales de [dueDate] menos offset,
 * solo para los que están en el futuro respecto a [now].
 */
fun computeTriggers(
    dueDate: LocalDate,
    offsets: List<Int>,
    now: Instant,
    zone: ZoneId,
): List<Pair<Int, Instant>> =
    offsets.mapNotNull { offset ->
        val trigger = ZonedDateTime.of(dueDate.minusDays(offset.toLong()), REMINDER_TIME, zone).toInstant()
        if (trigger.isAfter(now)) offset to trigger else null
    }
