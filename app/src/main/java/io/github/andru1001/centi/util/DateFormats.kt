package io.github.andru1001.centi.util

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateFormats {
    private val locale = Locale("es", "ES")
    private val longDate = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", locale)
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", locale)

    fun longDate(date: LocalDate): String = longDate.format(date)

    fun monthYear(date: LocalDate): String = monthYear.format(date)

    fun time(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)

    private val monthsShort = listOf(
        "ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic",
    )

    fun shortDate(date: LocalDate): String = "${date.dayOfMonth} ${monthsShort[date.monthValue - 1]}"

    private val weekdaysShort = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")

    fun cardDate(date: LocalDate): String {
        val names = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
        val months = listOf(
            "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto",
            "septiembre", "octubre", "noviembre", "diciembre",
        )
        return "${names[date.dayOfWeek.value - 1]} ${date.dayOfMonth} de ${months[date.monthValue - 1]}"
    }

    fun weekdayShort(date: LocalDate): String = weekdaysShort[date.dayOfWeek.value - 1]

    fun chipDate(date: LocalDate): String =
        "${weekdaysShort[date.dayOfWeek.value - 1]} ${shortDate(date)}"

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
