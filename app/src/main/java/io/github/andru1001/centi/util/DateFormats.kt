package io.github.andru1001.centi.util

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateFormats {
    private val locale = Locale("es", "ES")
    private val longDate = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", locale)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", locale)

    /** "lunes, 16 de diciembre" */
    fun longDate(date: LocalDate): String = longDate.format(date)

    /** "diciembre 2026" */
    fun monthYear(date: LocalDate): String = monthYear.format(date)

    /** "HH:mm" a partir de minutos del día. */
    fun time(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)

    private val monthsShort = listOf(
        "ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic",
    )

    /** "16 dic" */
    fun shortDate(date: LocalDate): String = "${date.dayOfMonth} ${monthsShort[date.monthValue - 1]}"

    private val weekdaysShort = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")

    /** "mié 16 dic" */
    fun chipDate(date: LocalDate): String =
        "${weekdaysShort[date.dayOfWeek.value - 1]} ${shortDate(date)}"

    /** Cuenta relativa: "Hoy", "Mañana", "En 3 días", "Venció ayer", "Vencida hace 2 días". */
    fun relativeDue(date: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, date)
        return when {
            days == 0L -> "Hoy"
            days == 1L -> "Mañana"
            days > 1L -> "En $days días"
            days == -1L -> "Venció ayer"
            else -> "Vencida hace ${-days} días"
        }
    }
}

object ValueFormats {
    /** "15", "2,5" */
    fun number(v: Double): String =
        if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString() else v.toString().replace('.', ',')

    fun label(event: io.github.andru1001.centi.data.Event): String? =
        label(event.valueKind, event.value, event.valueOf)

    /** "15 % · nota de EVC" o "8 pts · Examen parcial"; null si no hay valor. */
    fun label(kind: io.github.andru1001.centi.data.ValueKind, value: Double?, of: String): String? {
        if (value == null) return null
        val head = when (kind) {
            io.github.andru1001.centi.data.ValueKind.PERCENT -> "${number(value)} %"
            io.github.andru1001.centi.data.ValueKind.POINTS -> "${number(value)} pts"
            io.github.andru1001.centi.data.ValueKind.NONE -> return null
        }
        return if (of.isBlank()) head else "$head · ${of.trim()}"
    }
}
