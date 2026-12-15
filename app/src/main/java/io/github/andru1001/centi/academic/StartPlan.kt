package io.github.andru1001.centi.academic

import java.time.LocalDate

/** Fecha sugerida de inicio de un trabajo según su peso. Solo para académicas pendientes con porcentaje. */
object StartPlan {
    fun leadDays(weightPercent: Double?): Int? = when {
        weightPercent == null -> null
        weightPercent >= 25.0 -> 14
        weightPercent >= 15.0 -> 7
        weightPercent >= 5.0 -> 3
        else -> null
    }

    fun startDate(due: LocalDate, weightPercent: Double?): LocalDate? =
        leadDays(weightPercent)?.let { due.minusDays(it.toLong()) }

    /** max(startDate, createdOn): no se sugiere empezar antes de que la tarea existiera. */
    fun effectiveStart(due: LocalDate, weightPercent: Double?, createdOn: LocalDate?): LocalDate? {
        val s = startDate(due, weightPercent) ?: return null
        return if (createdOn != null && createdOn.isAfter(s)) createdOn else s
    }

    /** startDate <= today < due. */
    fun inWindow(due: LocalDate, weightPercent: Double?, today: LocalDate): Boolean {
        val s = startDate(due, weightPercent) ?: return false
        return !today.isBefore(s) && today.isBefore(due)
    }
}
