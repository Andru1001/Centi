package io.github.andru1001.centi.ocr

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Viernes de la semana [week] (1 = semana que contiene [cycleStart], normalizada a su lunes). */
fun weekToDate(cycleStart: LocalDate, week: Int): LocalDate =
    cycleStart.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .plusWeeks((week - 1).toLong())
        .plusDays(4)
