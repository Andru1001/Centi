package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.DateRule
import java.time.LocalDate

data class SessionSlot(val dayOfWeek: Int, val startMinute: Int)
data class EstimatedDate(val date: LocalDate, val minuteOfDay: Int)
data class EstimateTarget(val id: Long, val week: Int, val rule: DateRule, val epochDay: Long, val minute: Int)
data class DateChange(val id: Long, val date: LocalDate, val minuteOfDay: Int)

/** Fecha estimada de una evaluación de la semana N: 1.ª clase, 2.ª clase o viernes. */
object EstimatedDates {
    const val FRIDAY_MINUTE = 23 * 60 + 59

    private fun friday(startEpochDay: Long, week: Int) =
        EstimatedDate(CycleMath.fridayOfWeek(startEpochDay, week), FRIDAY_MINUTE)

    private fun onSession(startEpochDay: Long, week: Int, s: SessionSlot) =
        EstimatedDate(CycleMath.monday(startEpochDay).plusDays((week - 1) * 7L + (s.dayOfWeek - 1)), s.startMinute)

    fun forWeek(startEpochDay: Long, week: Int, sessions: List<SessionSlot>, rule: DateRule): EstimatedDate {
        val sorted = sessions.sortedWith(compareBy({ it.dayOfWeek }, { it.startMinute }))
        if (sorted.isEmpty()) return friday(startEpochDay, week)
        return when (rule) {
            DateRule.AUTO -> onSession(startEpochDay, week, sorted[0])
            DateRule.SECOND -> onSession(startEpochDay, week, sorted.getOrElse(1) { sorted[0] })
            DateRule.FRIDAY -> friday(startEpochDay, week)
        }
    }

    /** AUTO siempre (sin horario equivale al viernes), SECOND con ≥ 2 sesiones, FRIDAY solo con horario. */
    fun options(startEpochDay: Long, week: Int, sessions: List<SessionSlot>): List<Pair<DateRule, EstimatedDate>> {
        val out = mutableListOf(DateRule.AUTO to forWeek(startEpochDay, week, sessions, DateRule.AUTO))
        if (sessions.size >= 2) out += DateRule.SECOND to forWeek(startEpochDay, week, sessions, DateRule.SECOND)
        if (sessions.isNotEmpty()) out += DateRule.FRIDAY to forWeek(startEpochDay, week, sessions, DateRule.FRIDAY)
        return out
    }

    /** Solo las que cambian de día o de hora. */
    fun recompute(startEpochDay: Long, sessions: List<SessionSlot>, targets: List<EstimateTarget>): List<DateChange> =
        targets.mapNotNull { t ->
            val e = forWeek(startEpochDay, t.week, sessions, t.rule)
            if (e.date.toEpochDay() != t.epochDay || e.minuteOfDay != t.minute) DateChange(t.id, e.date, e.minuteOfDay) else null
        }
}
