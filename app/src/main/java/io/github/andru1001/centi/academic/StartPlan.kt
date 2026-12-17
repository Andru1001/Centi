package io.github.andru1001.centi.academic

import java.time.LocalDate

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

    fun effectiveStart(due: LocalDate, weightPercent: Double?, createdOn: LocalDate?): LocalDate? {
        val s = startDate(due, weightPercent) ?: return null
        return if (createdOn != null && createdOn.isAfter(s)) createdOn else s
    }

    fun inWindow(due: LocalDate, weightPercent: Double?, today: LocalDate): Boolean {
        val s = startDate(due, weightPercent) ?: return false
        return !today.isBefore(s) && today.isBefore(due)
    }
}
