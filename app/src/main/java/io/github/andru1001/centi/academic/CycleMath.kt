package io.github.andru1001.centi.academic

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

sealed interface CycleStatus {
    data class Before(val daysUntil: Int) : CycleStatus
    data class During(val week: Int, val progress: Float) : CycleStatus
    data object After : CycleStatus
}

/** Aritmética de semanas del ciclo. */
object CycleMath {
    fun monday(startEpochDay: Long): LocalDate =
        LocalDate.ofEpochDay(startEpochDay).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** floorDiv(días, 7) + 1; puede ser ≤ 0 antes del inicio. */
    fun rawWeek(startEpochDay: Long, date: LocalDate): Int {
        val days = ChronoUnit.DAYS.between(monday(startEpochDay), date)
        return Math.floorDiv(days, 7L).toInt() + 1
    }

    fun weekOf(startEpochDay: Long, weeks: Int, date: LocalDate): Int? =
        rawWeek(startEpochDay, date).takeIf { it in 1..weeks }

    fun fridayOfWeek(startEpochDay: Long, week: Int): LocalDate =
        monday(startEpochDay).plusDays((week - 1) * 7L + 4)

    /** Domingo de la última semana. */
    fun endDate(startEpochDay: Long, weeks: Int): LocalDate =
        monday(startEpochDay).plusDays(weeks * 7L - 1)

    fun status(startEpochDay: Long, weeks: Int, today: LocalDate): CycleStatus {
        val start = monday(startEpochDay)
        val end = endDate(startEpochDay, weeks)
        return when {
            today.isBefore(start) -> CycleStatus.Before(ChronoUnit.DAYS.between(today, start).toInt())
            today.isAfter(end) -> CycleStatus.After
            else -> {
                val days = ChronoUnit.DAYS.between(start, today).toInt()
                CycleStatus.During(days / 7 + 1, (days + 1) / (weeks * 7f))
            }
        }
    }

    /** Ventana en la que cuentan las tareas hechas del ciclo: [lunes − 14, fin + 28]. */
    fun doneWindow(startEpochDay: Long, weeks: Int): ClosedRange<LocalDate> =
        monday(startEpochDay).minusDays(14)..endDate(startEpochDay, weeks).plusDays(28)
}
