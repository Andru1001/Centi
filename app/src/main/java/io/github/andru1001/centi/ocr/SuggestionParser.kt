package io.github.andru1001.centi.ocr

import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import java.text.Normalizer
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate

/** Extrae título, tipo, materia, fechas y horas de texto OCR. Kotlin puro (sin Android). */
object SuggestionParser {
    const val MAX = 3

    fun parse(text: String, today: LocalDate): Suggestions =
        parse(text.lines().map { OcrLine(it) }, today)

    fun parse(lines: List<OcrLine>, today: LocalDate): Suggestions {
        val cleaned = lines
            .map { OcrLine(it.text.replace(WHITESPACE, " ").trim(), it.height) }
            .filter { it.text.isNotEmpty() }
        if (cleaned.isEmpty()) return Suggestions.EMPTY
        val norms = cleaned.map { normalize(it.text) }

        // Las fechas de líneas con "fecha/entrega/vence..." van primero.
        val order = cleaned.indices.sortedBy { if (DEADLINE_WORDS.containsMatchIn(norms[it])) 0 else 1 }
        val dates = order
            .flatMap { findDates(norms[it], today) }
            .distinct()
            .take(MAX)

        val minutes = cleaned.indices
            .flatMap { findTimes(norms[it]) }
            .distinct()
            .take(MAX)

        val types = findTypes(cleaned.joinToString("\n") { it.text })
        val subjects = findSubjects(cleaned, norms)
        val titles = findTitles(cleaned, norms)
        val weeks = cleaned.indices
            .flatMap { i -> WEEK.findAll(norms[i]).map { it.groupValues[1].toInt() }.toList() }
            .filter { it in 1..60 }
            .distinct()
            .take(MAX)
        val values = cleaned.indices
            .flatMap { findValues(cleaned[it].text, norms[it]) }
            .distinct()
            .take(MAX)

        val subtasks = findSubtasks(cleaned, norms)

        val result = Suggestions(titles, types, subjects, dates, minutes, weeks, values, subtasks)
        return if (result.isEmpty) Suggestions.EMPTY else result
    }

    // ---------------------------------------------------------------- normalización

    /** Minúsculas y sin diacríticos, carácter a carácter: conserva la longitud del original. */
    internal fun normalize(s: String): String = buildString(s.length) {
        for (c in s) {
            val decomposed = Normalizer.normalize(c.toString(), Normalizer.Form.NFD)
            append(decomposed[0].lowercaseChar())
        }
    }

    private val WHITESPACE = Regex("\\s+")
    private val DEADLINE_WORDS = Regex("fecha|entrega|vence|limite|hasta|deadline")

    // ---------------------------------------------------------------- fechas

    private val WEEKDAYS = mapOf(
        "lunes" to DayOfWeek.MONDAY,
        "martes" to DayOfWeek.TUESDAY,
        "miercoles" to DayOfWeek.WEDNESDAY,
        "jueves" to DayOfWeek.THURSDAY,
        "viernes" to DayOfWeek.FRIDAY,
        "sabado" to DayOfWeek.SATURDAY,
        "domingo" to DayOfWeek.SUNDAY,
    )
    private const val WEEKDAY_ALT = "lunes|martes|miercoles|jueves|viernes|sabado|domingo"

    private val MONTHS = mapOf(
        "enero" to 1, "ene" to 1, "febrero" to 2, "feb" to 2, "marzo" to 3, "mar" to 3,
        "abril" to 4, "abr" to 4, "mayo" to 5, "may" to 5, "junio" to 6, "jun" to 6,
        "julio" to 7, "jul" to 7, "agosto" to 8, "ago" to 8,
        "septiembre" to 9, "setiembre" to 9, "sept" to 9, "sep" to 9, "set" to 9,
        "octubre" to 10, "oct" to 10, "noviembre" to 11, "nov" to 11, "diciembre" to 12, "dic" to 12,
    )
    private const val MONTH_ALT =
        "enero|ene|febrero|feb|marzo|mar|abril|abr|mayo|may|junio|jun|julio|jul|agosto|ago|" +
            "septiembre|setiembre|sept|sep|set|octubre|oct|noviembre|nov|diciembre|dic"

    private val DATE_NUMERIC = Regex("(?<!\\d)(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?(?!\\d)")
    private val DATE_DOTTED = Regex("(?<!\\d)(\\d{1,2})\\.(\\d{1,2})\\.(\\d{2,4})(?!\\d)")
    private val DATE_TEXT_MONTH = Regex(
        "(?:($WEEKDAY_ALT),?\\s+)?(?<!\\d)(\\d{1,2})\\s*(?:de\\s+)?($MONTH_ALT)\\b\\.?" +
            "(?:\\s*(?:de|del)?\\s*(\\d{4}))?",
    )
    private val DATE_WEEKDAY_NUMBER = Regex("\\b($WEEKDAY_ALT)\\s+(\\d{1,2})\\b(?![:/.\\-]\\d)")
    private val DATE_DAY_AFTER_TOMORROW = Regex("\\bpasado manana\\b")
    private val DATE_TODAY = Regex("\\bhoy\\b")
    private val DATE_TOMORROW = Regex("\\bmanana\\b")
    private val DATE_NEXT_WEEKDAY = Regex("\\b(?:el|este|proximo)\\s+($WEEKDAY_ALT)\\b")

    /** Fechas de una línea ya normalizada, en orden de aparición. */
    private fun findDates(norm: String, today: LocalDate): List<LocalDate> {
        val found = mutableListOf<Pair<Int, LocalDate>>()
        val consumed = mutableListOf<IntRange>()
        fun free(r: IntRange) = consumed.none { it.first <= r.last && r.first <= it.last }
        fun add(r: IntRange, date: LocalDate?) {
            if (date == null) return
            consumed += r
            found += r.first to date
        }

        for (m in DATE_NUMERIC.findAll(norm)) {
            if (!free(m.range)) continue
            val year = yearOf(m.groupValues[3])
            if (m.groupValues[3].isNotEmpty() && year == null) continue
            consumed += m.range // una numérica inválida (32/13) tampoco debe reinterpretarse
            add(m.range, resolve(m.groupValues[1].toInt(), m.groupValues[2].toInt(), year, today))
        }
        for (m in DATE_DOTTED.findAll(norm)) {
            if (!free(m.range)) continue
            val year = yearOf(m.groupValues[3]) ?: continue
            add(m.range, resolve(m.groupValues[1].toInt(), m.groupValues[2].toInt(), year, today))
        }
        for (m in DATE_TEXT_MONTH.findAll(norm)) {
            if (!free(m.range)) continue
            val year = yearOf(m.groupValues[4])
            consumed += m.range
            add(m.range, resolve(m.groupValues[2].toInt(), MONTHS.getValue(m.groupValues[3]), year, today))
        }
        for (m in DATE_WEEKDAY_NUMBER.findAll(norm)) {
            if (!free(m.range)) continue
            val dow = WEEKDAYS.getValue(m.groupValues[1])
            add(m.range, weekdayWithNumber(dow, m.groupValues[2].toInt(), today))
        }
        for (m in DATE_DAY_AFTER_TOMORROW.findAll(norm)) {
            if (free(m.range)) add(m.range, today.plusDays(2))
        }
        for (m in DATE_TODAY.findAll(norm)) {
            if (free(m.range)) add(m.range, today)
        }
        for (m in DATE_TOMORROW.findAll(norm)) {
            if (!free(m.range)) continue
            // "de la mañana" / "la mañana" es parte del día, no "mañana" = día siguiente.
            if (norm.substring(0, m.range.first).endsWith("la ")) continue
            add(m.range, today.plusDays(1))
        }
        for (m in DATE_NEXT_WEEKDAY.findAll(norm)) {
            if (!free(m.range)) continue
            val dow = WEEKDAYS.getValue(m.groupValues[1])
            var d = today.plusDays(1)
            while (d.dayOfWeek != dow) d = d.plusDays(1)
            add(m.range, d)
        }
        return found.sortedBy { it.first }.map { it.second }
    }

    private fun yearOf(raw: String): Int? = when (raw.length) {
        4 -> raw.toInt()
        2 -> 2000 + raw.toInt()
        else -> null
    }

    /** Sin año: este año, salvo que quede a más de 14 días en el pasado (entonces el siguiente). */
    private fun resolve(day: Int, month: Int, year: Int?, today: LocalDate): LocalDate? = try {
        if (year != null) {
            LocalDate.of(year, month, day)
        } else {
            val thisYear = LocalDate.of(today.year, month, day)
            if (thisYear.isBefore(today.minusDays(14))) LocalDate.of(today.year + 1, month, day) else thisYear
        }
    } catch (_: DateTimeException) {
        null
    }

    /** Primera fecha >= hoy (hasta 12 meses) con ese día del mes y de la semana; si no, la siguiente con ese día del mes. */
    private fun weekdayWithNumber(dow: DayOfWeek, dayOfMonth: Int, today: LocalDate): LocalDate? {
        if (dayOfMonth !in 1..31) return null
        for (i in 0..366) {
            val d = today.plusDays(i.toLong())
            if (d.dayOfMonth == dayOfMonth && d.dayOfWeek == dow) return d
        }
        for (i in 0..62) {
            val d = today.plusDays(i.toLong())
            if (d.dayOfMonth == dayOfMonth) return d
        }
        return null
    }

    // ---------------------------------------------------------------- horas

    private const val MERIDIEM = "a\\.?\\s?m\\.?|p\\.?\\s?m\\.?"
    private const val NOT_PART_OF_NUMBER = "(?<![\\d:.])"
    private val TIME_PERIOD_OF_DAY =
        Regex("$NOT_PART_OF_NUMBER(\\d{1,2})(?::(\\d{2}))?\\s+de la (manana|tarde|noche)\\b")
    private val TIME_COLON = Regex("$NOT_PART_OF_NUMBER(\\d{1,2}):(\\d{2})(?!\\d)(?:\\s*($MERIDIEM)(?![a-z]))?")
    private val TIME_H_MINUTES = Regex("$NOT_PART_OF_NUMBER(\\d{1,2})h(\\d{2})(?!\\d)")
    private val TIME_MERIDIEM = Regex("$NOT_PART_OF_NUMBER(\\d{1,2})\\s*($MERIDIEM)(?![a-z])")
    private val TIME_H = Regex("$NOT_PART_OF_NUMBER(\\d{1,2})\\s*h(?:rs?)?\\b")

    private fun to24h(hour: Int, minute: Int, meridiem: String?): Int? {
        if (minute !in 0..59) return null
        var h = hour
        if (meridiem != null && hour in 1..12) {
            h = hour % 12 + if (meridiem.startsWith("p")) 12 else 0
        }
        if (h !in 0..23) return null
        return h * 60 + minute
    }

    /** Minutos del día de una línea ya normalizada, en orden de aparición. */
    private fun findTimes(norm: String): List<Int> {
        val found = mutableListOf<Pair<Int, Int>>()
        val consumed = mutableListOf<IntRange>()
        fun free(r: IntRange) = consumed.none { it.first <= r.last && r.first <= it.last }
        fun add(r: IntRange, minute: Int?) {
            if (minute == null) return
            consumed += r
            found += r.first to minute
        }

        for (m in TIME_PERIOD_OF_DAY.findAll(norm)) {
            if (!free(m.range)) continue
            var h = m.groupValues[1].toInt()
            val min = m.groupValues[2].ifEmpty { "0" }.toInt()
            val period = m.groupValues[3]
            if (h !in 0..23) continue
            if (period == "noche" && h == 12) h = 0
            else if (period != "manana" && h < 12) h += 12
            add(m.range, to24h(h, min, null))
        }
        for (m in TIME_COLON.findAll(norm)) {
            if (!free(m.range)) continue
            val mer = m.groupValues[3].ifEmpty { null }
            add(m.range, to24h(m.groupValues[1].toInt(), m.groupValues[2].toInt(), mer))
        }
        for (m in TIME_H_MINUTES.findAll(norm)) {
            if (!free(m.range)) continue
            add(m.range, to24h(m.groupValues[1].toInt(), m.groupValues[2].toInt(), null))
        }
        for (m in TIME_MERIDIEM.findAll(norm)) {
            if (!free(m.range)) continue
            val hour = m.groupValues[1].toInt()
            if (hour !in 1..12) continue
            add(m.range, to24h(hour, 0, m.groupValues[2]))
        }
        for (m in TIME_H.findAll(norm)) {
            if (!free(m.range)) continue
            add(m.range, to24h(m.groupValues[1].toInt(), 0, null))
        }
        return found.sortedBy { it.first }.map { it.second }
    }

    // ---------------------------------------------------------------- tipo

    private fun words(vararg alternatives: String): List<Regex> =
        alternatives.map { Regex("\\b(?:$it)\\b") }

    private val EE_WORDS = words(
        "examen(?:es)?", "parcial(?:es)?", "evaluacion(?:es)?", "pruebas?", "quiz(?:es)?",
    )
    private val FINAL_WORD = Regex("\\bfinal(?:es)?\\b")
    private val NOT_FINAL_PREFIX = listOf("trabajo", "informe", "proyecto", "entrega")
    private val PR_WORDS = words("practicas? calificadas?", "practicas?", "pc\\s?\\d")
    private val TA_WORDS = words(
        "tareas?", "entregas?", "trabajos?", "informes?", "proyectos?", "ensayos?", "monografias?",
    )
    private val TA_ABBREVIATION = Regex("\\bTA\\s?\\d*\\b") // distingue mayúsculas: sobre el original
    private val CONGRESO_WORDS = words(
        "congresos?", "conferencias?", "seminarios?", "simposios?", "jornadas?", "webinars?",
    )
    private val CHARLA_WORDS = words("charlas?", "ponencias?")
    private val TALLER_WORDS = words("talleres", "taller", "workshops?")

    private class Score(var points: Double = 0.0, var first: Int = Int.MAX_VALUE) {
        fun hit(at: Int, weight: Double = 1.0) {
            points += weight
            if (at < first) first = at
        }
    }

    private fun findTypes(original: String): List<EventType> {
        val norm = normalize(original)
        val ee = Score()
        val pr = Score()
        val ta = Score()
        val congreso = Score()
        val charla = Score()
        val taller = Score()
        for (r in EE_WORDS) r.findAll(norm).forEach { ee.hit(it.range.first) }
        for (m in FINAL_WORD.findAll(norm)) {
            val before = norm.substring(0, m.range.first).trimEnd()
            if (NOT_FINAL_PREFIX.none { before.endsWith(it) }) ee.hit(m.range.first, 0.5)
        }
        for (r in PR_WORDS) r.findAll(norm).forEach { pr.hit(it.range.first) }
        for (r in TA_WORDS) r.findAll(norm).forEach { ta.hit(it.range.first) }
        TA_ABBREVIATION.findAll(original).forEach { ta.hit(it.range.first) }
        for (r in CONGRESO_WORDS) r.findAll(norm).forEach { congreso.hit(it.range.first) }
        for (r in CHARLA_WORDS) r.findAll(norm).forEach { charla.hit(it.range.first) }
        for (r in TALLER_WORDS) r.findAll(norm).forEach { taller.hit(it.range.first) }

        return listOf(
            EventType.EE to ee,
            EventType.PR to pr,
            EventType.TA to ta,
            EventType.CONGRESO to congreso,
            EventType.CHARLA to charla,
            EventType.TALLER to taller,
        ).filter { it.second.points > 0 }
            .sortedWith(compareByDescending<Pair<EventType, Score>> { it.second.points }.thenBy { it.second.first })
            .map { it.first }
    }

    private fun hasTypeKeyword(norm: String): Boolean =
        (EE_WORDS + PR_WORDS + TA_WORDS + CONGRESO_WORDS + CHARLA_WORDS + TALLER_WORDS)
            .any { it.containsMatchIn(norm) }

    // ---------------------------------------------------------------- materia

    private val SUBJECT_LABEL = Regex("\\b(?:curso|asignatura|materia|catedra)\\s*[:\\-\\u2013]\\s*(.+)")

    private fun findSubjects(lines: List<OcrLine>, norms: List<String>): List<String> =
        lines.indices.mapNotNull { i ->
            val group = SUBJECT_LABEL.find(norms[i])?.groups?.get(1) ?: return@mapNotNull null
            lines[i].text.substring(group.range.first, group.range.last + 1)
                .trim()
                .trimEnd('.', ',', ';', ':', ' ')
                .ifEmpty { null }
                ?.let { if (isShouting(it)) sentenceCase(it) else it }
        }.distinct().take(MAX)

    // ---------------------------------------------------------------- semanas y valores

    private val WEEK = Regex("\\bsemana\\s+(\\d{1,2})\\b")
    private const val NUMBER = "(\\d{1,3}(?:[.,]\\d+)?)"
    private val VALUE_PERCENT = Regex(
        "(?<![\\d.,])$NUMBER\\s*%(?:\\s*(de la nota|de la calificacion)" +
            "(?:\\s+(?:de|del)\\s+([\\p{L}\\d ]{2,30}?))?)?(?=[)\\s.,;]|$)",
    )
    private val VALUE_POINTS = Regex("(?<![\\d.,])$NUMBER\\s*(?:p\\.|pts?\\.?|puntos)(?!\\w)")

    private fun findValues(original: String, norm: String): List<ValueSuggestion> {
        val found = mutableListOf<Pair<Int, ValueSuggestion>>()
        for (m in VALUE_PERCENT.findAll(norm)) {
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
            if (v > 100.0) continue
            val label = m.groupValues[2]
            val ofGroup = m.groups[3]
            val noun = if (label.contains("calificacion")) "calificación" else "nota"
            val of = when {
                ofGroup != null ->
                    "$noun de " + original.substring(ofGroup.range.first, ofGroup.range.last + 1).trim()
                label.isNotEmpty() -> noun
                else -> ""
            }
            found += m.range.first to ValueSuggestion(ValueKind.PERCENT, v, of)
        }
        for (m in VALUE_POINTS.findAll(norm)) {
            val v = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
            found += m.range.first to ValueSuggestion(ValueKind.POINTS, v, "")
        }
        return found.sortedBy { it.first }.map { it.second }
    }

    // ---------------------------------------------------------------- título

    private val NON_TITLE_START = Regex("^(?:curso|asignatura|materia|periodo|fecha|hora|docente|profesor|aula)\\b")
    private val DATE_TIME_NOISE = listOf(
        DATE_NUMERIC, DATE_DOTTED, DATE_TEXT_MONTH, DATE_WEEKDAY_NUMBER, DATE_DAY_AFTER_TOMORROW,
        DATE_TODAY, DATE_TOMORROW, TIME_PERIOD_OF_DAY, TIME_COLON, TIME_H_MINUTES, TIME_MERIDIEM, TIME_H,
    )
    private val ROMAN = Regex("^[IVX]+$")

    private fun letters(s: String) = s.count { it.isLetter() }

    private fun upperRatio(s: String): Double {
        val l = letters(s)
        return if (l == 0) 0.0 else s.count { it.isLetter() && it.isUpperCase() }.toDouble() / l
    }

    private fun isShouting(s: String) = upperRatio(s) > 0.7

    private fun sentenceCase(s: String): String {
        val lowered = s.split(' ').joinToString(" ") { w -> if (ROMAN.matches(w)) w else w.lowercase() }
        return lowered.replaceFirstChar { it.uppercase() }
    }

    private val BULLET = Regex("^(?:[\\u2022\\u00b7\\u25aa\\u25cf\\u25cb\\u25e6*\\-\\u2013\\u2014]|o)\\s+")
    private val NUMBERED_HEADING = Regex("^\\d+[.)]?\\s*\\p{L}+$")
    private val DELIVERABLE_NOISE = listOf(WEEK, VALUE_PERCENT, VALUE_POINTS) + DATE_TIME_NOISE
    private val EMPTY_PARENS = Regex("\\(\\s*\\)")

    private class TitleLine(val text: String, val norm: String, val height: Float, val deliverable: Boolean)

    /** Quita de [text] los fragmentos que [norm] reconoce con [regexes] (misma longitud en ambos). */
    private fun stripMatches(text: String, norm: String, regexes: List<Regex>): String {
        val cut = BooleanArray(text.length)
        for (r in regexes) for (m in r.findAll(norm)) for (k in m.range) cut[k] = true
        val sb = StringBuilder()
        for (k in text.indices) if (!cut[k]) sb.append(text[k])
        return sb.toString().replace(EMPTY_PARENS, " ").replace(WHITESPACE, " ")
            .trim().trim('-', '\u2013', '\u2014', ':', ',', ';', '.', ' ').trim()
    }

    private fun findTitles(lines: List<OcrLine>, norms: List<String>): List<String> {
        val prepared = lines.indices.map { i ->
            val raw = lines[i].text
            val bullet = BULLET.find(raw)
            if (bullet == null) {
                TitleLine(raw, norms[i], lines[i].height, false)
            } else {
                val body = raw.substring(bullet.range.last + 1).trim()
                val bodyNorm = norms[i].substring(bullet.range.last + 1).trim()
                val marked = WEEK.containsMatchIn(bodyNorm) || VALUE_PERCENT.containsMatchIn(bodyNorm) ||
                    DATE_NUMERIC.containsMatchIn(bodyNorm) || DATE_TEXT_MONTH.containsMatchIn(bodyNorm) ||
                    DEADLINE_WORDS.containsMatchIn(bodyNorm)
                if (marked) {
                    // Entregable: título sin la parte de semana/fecha/porcentaje.
                    val t = stripMatches(body, normalize(body), DELIVERABLE_NOISE)
                    TitleLine(t, normalize(t), lines[i].height, true)
                } else {
                    TitleLine(body, bodyNorm, lines[i].height, false)
                }
            }
        }

        fun acceptable(l: TitleLine): Boolean {
            val text = l.text
            val norm = l.norm
            if (text.length !in 4..80) return false
            val letterCount = letters(text)
            if (letterCount < 3 || letterCount * 2 <= text.length) return false
            if (NON_TITLE_START.containsMatchIn(norm)) return false
            if (NUMBERED_HEADING.containsMatchIn(norm)) return false
            if (norm.contains("http") || norm.contains("www.") || norm.contains("@")) return false
            var stripped = norm
            for (r in DATE_TIME_NOISE) stripped = stripped.replace(r, " ")
            return letters(stripped) >= 3
        }

        val deliverables = prepared.filter { it.deliverable && acceptable(it) }.map { it.text }
        val candidates = prepared.filter { !it.deliverable && acceptable(it) }
        if (candidates.isEmpty()) return deliverables.distinct().take(MAX)

        val heights = candidates.map { it.height }.filter { it > 0f }.sorted()
        val median = when {
            heights.isEmpty() -> 0f
            heights.size % 2 == 1 -> heights[heights.size / 2]
            else -> (heights[heights.size / 2 - 1] + heights[heights.size / 2]) / 2f
        }

        val scored = candidates.mapIndexed { position, l ->
            var points = 0
            if (l.height > 0f && median > 0f && l.height >= 1.3f * median) points += 3
            if (isShouting(l.text) && l.text.contains(' ')) points += 3
            if (hasTypeKeyword(l.norm)) points += 2
            if (position < 3) points += 1
            if (l.text.length in 10..50) points += 1
            Triple(l, points, position)
        }
        val ranked = scored
            .sortedWith(compareByDescending<Triple<TitleLine, Int, Int>> { it.second }.thenBy { it.third })
            .map { (l, _, _) -> if (isShouting(l.text)) sentenceCase(l.text) else l.text }
        // Título principal, luego entregables, luego el resto.
        return (ranked.take(1) + deliverables + ranked.drop(1)).distinct().take(MAX)
    }

    // ---------------------------------------------------------------- subtareas

    private const val MAX_SUBTASKS = 8
    private val POINTS_TRAILER = Regex("^[)\\s.,;]*$")
    private val NOT_STEP_TITLE = Regex("^(?:total|nota|puntaje|puntos)\\b")

    /**
     * Líneas "Póster 8 p." seguidas bajo un entregable (o al menos dos seguidas) se proponen como pasos.
     * Una línea que no es de puntos cierra la racha y, si parece un título, pasa a ser el entregable padre.
     */
    internal fun findSubtasks(lines: List<OcrLine>, norms: List<String>): List<SubtaskSuggestion> {
        val out = ArrayList<SubtaskSuggestion>()
        var parent: String? = null
        var run = ArrayList<SubtaskSuggestion>()

        fun close() {
            if (run.isNotEmpty() && (parent != null || run.size >= 2)) out += run
            run = ArrayList()
        }

        for (i in lines.indices) {
            val raw = lines[i].text
            val bullet = BULLET.find(raw)
            val body = if (bullet != null) raw.substring(bullet.range.last + 1).trim() else raw
            val bodyNorm = if (bullet != null) norms[i].substring(bullet.range.last + 1).trim() else norms[i]

            val m = VALUE_POINTS.findAll(bodyNorm).lastOrNull()
            if (m != null && POINTS_TRAILER.matches(bodyNorm.substring(m.range.last + 1))) {
                val title = stripMatches(body, bodyNorm, listOf(VALUE_POINTS))
                val tn = normalize(title)
                if (letters(title) >= 3 && title.length <= 40 && !NOT_STEP_TITLE.containsMatchIn(tn)) {
                    val points = m.groupValues[1].replace(',', '.').toDoubleOrNull()
                    run += SubtaskSuggestion(title, points, parent)
                } else {
                    close()
                    parent = null
                }
                continue
            }

            close()
            val marked = bullet != null && (
                WEEK.containsMatchIn(bodyNorm) || VALUE_PERCENT.containsMatchIn(bodyNorm) ||
                    DATE_NUMERIC.containsMatchIn(bodyNorm) || DATE_TEXT_MONTH.containsMatchIn(bodyNorm) ||
                    DEADLINE_WORDS.containsMatchIn(bodyNorm)
                )
            val candidate = if (marked) stripMatches(body, bodyNorm, DELIVERABLE_NOISE) else body.trim()
            val cn = normalize(candidate)
            parent = if (
                candidate.length in 4..60 && letters(candidate) >= 3 &&
                !NON_TITLE_START.containsMatchIn(cn) && !NUMBERED_HEADING.containsMatchIn(cn)
            ) {
                if (isShouting(candidate)) sentenceCase(candidate) else candidate
            } else {
                null
            }
        }
        close()

        val seen = HashSet<String>()
        return out.filter { seen.add(normalize(it.title)) }.take(MAX_SUBTASKS)
    }
}
