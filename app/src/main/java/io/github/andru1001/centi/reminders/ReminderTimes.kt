package io.github.andru1001.centi.reminders

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

val REMINDER_OFFSETS_DAYS = listOf(2, 1)
val REMINDER_TIME: LocalTime = LocalTime.of(9, 0)

/**
 * Devuelve pares (offset en días, instante) a las 9:00 locales de [dueDate] menos offset,
 * solo para los que están en el futuro respecto a [now].
 */
fun computeTriggers(dueDate: LocalDate, now: Instant, zone: ZoneId): List<Pair<Int, Instant>> =
    REMINDER_OFFSETS_DAYS.mapNotNull { offset ->
        val trigger = ZonedDateTime.of(dueDate.minusDays(offset.toLong()), REMINDER_TIME, zone).toInstant()
        if (trigger.isAfter(now)) offset to trigger else null
    }
