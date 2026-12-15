package io.github.andru1001.centi.ocr

import io.github.andru1001.centi.academic.CycleMath
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SuggestionParserTest {
    // Martes.
    private val today = LocalDate.of(2026, 12, 15)

    private fun parse(text: String) = SuggestionParser.parse(text, today)
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    // ------------------------------------------------------------------ fechas

    @Test fun date01_entregaWithoutYear() =
        assertEquals(listOf(d(2026, 12, 16)), parse("Entrega: 16/12").dates)

    @Test fun date02_withYear() {
        assertEquals(listOf(d(2026, 12, 16)), parse("16/12/2026").dates)
        assertEquals(listOf(d(2026, 12, 16)), parse("16-12-26").dates)
    }

    @Test fun date03_pastInJanuaryGoesToNextYear() =
        assertEquals(listOf(d(2027, 1, 5)), parse("5/1").dates)

    @Test fun date04_recentPastStaysInThisYear() =
        assertEquals(listOf(d(2026, 12, 10)), parse("10/12").dates)

    @Test fun date05_oldPastGoesToNextYear() =
        assertEquals(listOf(d(2027, 11, 20)), parse("20/11").dates)

    @Test fun date06_invalidDayMonth() = assertEquals(emptyList<LocalDate>(), parse("32/13").dates)

    @Test fun date07_feb29NotLeap() = assertEquals(emptyList<LocalDate>(), parse("29/02").dates)

    @Test fun date08_textMonth() {
        assertEquals(listOf(d(2026, 12, 16)), parse("16 de diciembre").dates)
        assertEquals(listOf(d(2026, 12, 16)), parse("16 dic").dates)
    }

    @Test fun date09_textMonthWithYear() =
        assertEquals(listOf(d(2027, 12, 16)), parse("16 de dic. de 2027").dates)

    @Test fun date10_january() = assertEquals(listOf(d(2027, 1, 3)), parse("3 de enero").dates)

    @Test fun date11_weekdayWithTextMonth() =
        assertEquals(listOf(d(2026, 12, 21)), parse("Lunes 21 de diciembre").dates)

    @Test fun date12_weekdayAndNumber() = assertEquals(listOf(d(2026, 12, 21)), parse("lunes 21").dates)

    @Test fun date13_weekdayWithAccent() = assertEquals(listOf(d(2026, 12, 16)), parse("miércoles 16").dates)

    @Test fun date14_today() = assertEquals(listOf(d(2026, 12, 15)), parse("hoy").dates)

    @Test fun date15_tomorrow() = assertEquals(listOf(d(2026, 12, 16)), parse("mañana").dates)

    @Test fun date16_dayAfterTomorrow() = assertEquals(listOf(d(2026, 12, 17)), parse("pasado mañana").dates)

    @Test fun date17_morningIsNotTomorrow() {
        val s = parse("a las 9 de la mañana")
        assertEquals(emptyList<LocalDate>(), s.dates)
        assertEquals(listOf(540), s.minutesOfDay)
    }

    @Test fun date18_nextFriday() = assertEquals(listOf(d(2026, 12, 18)), parse("el viernes").dates)

    @Test fun date19_sameWeekdayIsNextWeek() = assertEquals(listOf(d(2026, 12, 22)), parse("el martes").dates)

    @Test fun date20_thisThursday() = assertEquals(listOf(d(2026, 12, 17)), parse("este jueves").dates)

    @Test fun date21_noDuplicatesAndMaxThree() =
        assertEquals(
            listOf(d(2026, 12, 16), d(2026, 12, 17), d(2026, 12, 18)),
            parse("16/12, 16 de diciembre, 17/12, 18/12, 19/12").dates,
        )

    // ------------------------------------------------------------------ horas

    @Test fun time22_24h() = assertEquals(listOf(1439), parse("23:59").minutesOfDay)

    @Test fun time23_pm() {
        assertEquals(listOf(1439), parse("11:59 pm").minutesOfDay)
        assertEquals(listOf(1439), parse("11:59 p.m.").minutesOfDay)
    }

    @Test fun time24_midnight() = assertEquals(listOf(0), parse("12:00 am").minutesOfDay)

    @Test fun time25_noon() = assertEquals(listOf(720), parse("12 pm").minutesOfDay)

    @Test fun time26_am() = assertEquals(listOf(480), parse("8 am").minutesOfDay)

    @Test fun time27_h() = assertEquals(listOf(480), parse("8h").minutesOfDay)

    @Test fun time28_hMinutes() = assertEquals(listOf(1110), parse("18h30").minutesOfDay)

    @Test fun time29_invalid() = assertEquals(emptyList<Int>(), parse("25:00").minutesOfDay)

    @Test fun time30_night() = assertEquals(listOf(1260), parse("9 de la noche").minutesOfDay)

    @Test fun time31_dottedDateIsNotATime() {
        val s = parse("16.12.2026")
        assertEquals(listOf(d(2026, 12, 16)), s.dates)
        assertEquals(emptyList<Int>(), s.minutesOfDay)
    }

    @Test fun time32_hoursDurationIsNotATime() =
        assertEquals(emptyList<Int>(), parse("dura 2 horas").minutesOfDay)

    // ------------------------------------------------------------------ tipo

    @Test fun type33_exam() = assertEquals(listOf(EventType.EE), parse("EXAMEN PARCIAL").types)

    @Test fun type34_practicaCalificada() =
        assertEquals(listOf(EventType.PR), parse("Práctica Calificada 2").types)

    @Test fun type35_informeFinalIsTask() =
        assertEquals(listOf(EventType.TA), parse("Entrega del informe final").types)

    @Test fun type36_ta() = assertEquals(listOf(EventType.TA), parse("TA 3").types)

    @Test fun type37_webinar() = assertEquals(listOf(EventType.CONGRESO), parse("Webinar: IA en salud").types)

    @Test fun type38_both() {
        val types = parse("Seminario de tesis - entrega de avance").types
        assertTrue(EventType.CONGRESO in types)
        assertTrue(EventType.TA in types)
    }

    @Test fun type39b_charla() = assertEquals(listOf(EventType.CHARLA), parse("Charla: concreto 3D").types)

    @Test fun type39_empty() = assertEquals(emptyList<EventType>(), parse("").types)

    // ------------------------------------------------------------------ materia

    @Test fun subject40_curso() = assertEquals(listOf("Cálculo II"), parse("Curso: Cálculo II").subjects)

    @Test fun subject41_asignatura() =
        assertEquals(listOf("Física General"), parse("ASIGNATURA - Física General").subjects)

    // ------------------------------------------------------------------ título

    @Test fun title42_uppercaseLines() {
        val s = parse("UNIVERSIDAD NACIONAL\nEXAMEN PARCIAL DE CÁLCULO II\nFecha: 16/12/2026\nHora: 08:00")
        assertEquals("Examen parcial de cálculo II", s.titles[0])
        assertTrue("Universidad nacional" in s.titles)
        assertTrue(s.titles.none { it.startsWith("Fecha") || it.startsWith("Hora") })
    }

    @Test fun title43_dateLineIsNotATitle() = assertTrue(parse("16/12/2026 23:59").titles.isEmpty())

    @Test fun title44_biggerTextWins() {
        val lines = listOf(OcrLine("Facultad de ciencias", 20f), OcrLine("Trabajo final", 60f), OcrLine("Detalles", 20f))
        assertEquals("Trabajo final", SuggestionParser.parse(lines, today).titles[0])
    }

    @Test fun title45_emptyIsEmpty() {
        assertEquals(Suggestions.EMPTY, parse(""))
        assertFalse(parse("").count > 0)
    }

    // ------------------------------------------------------------------ semanas, valores, rúbrica

    private val rubric = """
        ASIGNATURA: TECNOLOGÍA DE LOS MATERIALES
        PERÍODO ACADÉMICO: 2026-2
        TRABAJO DE INVESTIGACIÓN
        3. Evaluación
        • Avance (exposición corta) – Semana 7 (5% de la nota de EVC)
        • Entrega final – Semana 13 (15% de la nota de EVC)
        o Póster 8 p.
        o Exposición 12 p.
    """.trimIndent()

    @Test fun value_percentWithOf() =
        assertEquals(
            listOf(ValueSuggestion(ValueKind.PERCENT, 5.0, "nota de EVC")),
            parse("Semana 7 (5% de la nota de EVC)").values,
        )

    @Test fun value_pointsAbbrev() =
        assertEquals(listOf(ValueSuggestion(ValueKind.POINTS, 8.0, "")), parse("Póster 8 p.").values)

    @Test fun value_pointsDecimalComma() =
        assertEquals(listOf(ValueSuggestion(ValueKind.POINTS, 2.5, "")), parse("vale 2,5 puntos").values)

    @Test fun value_percentPlain() =
        assertEquals(listOf(ValueSuggestion(ValueKind.PERCENT, 100.0, "")), parse("100%").values)

    @Test fun value_percentOfNota() =
        assertEquals(listOf(ValueSuggestion(ValueKind.PERCENT, 20.0, "nota")), parse("20% de la nota").values)

    @Test fun weeks_parsed() = assertEquals(listOf(7, 13), parse("Semana 7 y semana 13, semana 7").weeks)

    @Test fun fridayOfWeek_cycleMath() {
        val start = LocalDate.of(2026, 8, 17).toEpochDay()
        assertEquals(LocalDate.of(2026, 8, 21), CycleMath.fridayOfWeek(start, 1))
        assertEquals(LocalDate.of(2026, 10, 2), CycleMath.fridayOfWeek(start, 7))
        // Un inicio que no es lunes se normaliza al lunes de esa semana.
        assertEquals(LocalDate.of(2026, 8, 21), CycleMath.fridayOfWeek(LocalDate.of(2026, 8, 19).toEpochDay(), 1))
    }

    @Test fun rubric_integral() {
        val s = parse(rubric)
        assertEquals(listOf("Tecnología de los materiales"), s.subjects)
        assertEquals(listOf(7, 13), s.weeks)
        assertEquals(
            listOf(
                ValueSuggestion(ValueKind.PERCENT, 5.0, "nota de EVC"),
                ValueSuggestion(ValueKind.PERCENT, 15.0, "nota de EVC"),
                ValueSuggestion(ValueKind.POINTS, 8.0, ""),
            ),
            s.values,
        )
        assertEquals(EventType.TA, s.types[0])
        assertEquals("Trabajo de investigación", s.titles[0])
        assertTrue("Avance (exposición corta)" in s.titles)
        assertTrue("Entrega final" in s.titles)
        assertTrue(s.titles.none { it.contains("odo", ignoreCase = true) || it.contains("Evaluaci") })
        assertEquals(emptyList<LocalDate>(), s.dates)
    }

    // ------------------------------------------------------------------ subtareas

    @Test fun subtasks_fromRubric() {
        assertEquals(
            listOf(
                SubtaskSuggestion("Póster", 8.0, "Entrega final"),
                SubtaskSuggestion("Exposición", 12.0, "Entrega final"),
            ),
            parse(rubric).subtasks,
        )
    }

    @Test fun subtasks_withoutBullet() {
        val text = rubric.replace("o Póster", "Póster").replace("o Exposición", "Exposición")
        assertEquals(
            listOf(
                SubtaskSuggestion("Póster", 8.0, "Entrega final"),
                SubtaskSuggestion("Exposición", 12.0, "Entrega final"),
            ),
            parse(text).subtasks,
        )
    }

    @Test fun subtasks_totalExcluded() {
        val s = parse(rubric + "\nTotal 20 p.")
        assertEquals(listOf("Póster", "Exposición"), s.subtasks.map { it.title })
    }

    @Test fun subtasks_noParentNeedsTwo() {
        val two = parse("Informe 2,5 puntos\nVideo 3 p.").subtasks
        assertEquals(
            listOf(SubtaskSuggestion("Informe", 2.5, null), SubtaskSuggestion("Video", 3.0, null)),
            two,
        )
        assertEquals(emptyList<SubtaskSuggestion>(), parse("Póster 8 p.").subtasks)
    }
}

