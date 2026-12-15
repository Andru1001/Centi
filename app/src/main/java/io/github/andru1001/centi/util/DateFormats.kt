package io.github.andru1001.centi.util

import java.time.LocalDate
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

    /** Etiqueta de sección: "Vencidos", "Hoy", "Mañana" o fecha larga. */
    fun sectionLabel(date: LocalDate, today: LocalDate): String = when {
        date.isBefore(today) -> "Vencidos"
        date == today -> "Hoy"
        date == today.plusDays(1) -> "Mañana"
        else -> longDate(date)
    }
}
