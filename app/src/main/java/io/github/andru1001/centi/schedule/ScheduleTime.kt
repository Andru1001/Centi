package io.github.andru1001.centi.schedule

import java.text.Normalizer

/** Rango de horas en minutos del día; `end` ≤ 1439. */
data class TimeRange(val start: Int, val end: Int)

/** Rango encontrado y su posición dentro de `ScheduleTime.normalize(text)`. */
data class TimeMatch(val range: TimeRange, val matched: IntRange)

/** Lectura tolerante de rangos horarios como "7–9 AM", "11:00 AM – 2:00 PM" o "07:00 - 09:00". */
object ScheduleTime {
    private val MARKS = Regex("\\p{Mn}+")
    private val DASHES = Regex("[\\u2010-\\u2015\\u2212~]")
    private val MER = Regex("([AP])\\s*\\.?\\s*M\\b\\.?")
    private val RANGE = Regex(
        "(?<![A-Z0-9])(\\d{1,2})(?:[:.](\\d{2}))?\\s*(AM|PM)?\\s*-\\s*(\\d{1,2})(?:[:.](\\d{2}))?(?!\\d)\\s*(AM|PM)?",
    )

    /** Mayúsculas sin tildes, guiones unificados y AM/PM compactos. */
    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").uppercase()
            .replace(DASHES, "-").replace(MER, "$1M")

    fun find(text: String): TimeMatch? {
        val n = normalize(text)
        for (m in RANGE.findAll(n)) {
            val h1 = m.groupValues[1].toInt()
            val m1 = m.groupValues[2].ifEmpty { "0" }.toInt()
            val h2 = m.groupValues[4].toInt()
            val m2 = m.groupValues[5].ifEmpty { "0" }.toInt()
            var p1 = m.groupValues[3].ifEmpty { null }
            var p2 = m.groupValues[6].ifEmpty { null }
            val colon = m.groupValues[2].isNotEmpty() || m.groupValues[5].isNotEmpty()
            if (p1 == null && p2 == null && !colon) continue
            if (m1 > 59 || m2 > 59) continue
            val start: Int
            var end: Int
            if (p1 == null && p2 == null) {
                if (h1 > 23 || h2 > 24) continue
                start = h1 * 60 + m1
                end = h2 * 60 + m2
            } else {
                if (h1 !in 1..12 || h2 !in 1..12) continue
                val ordered = (h1 % 12) * 60 + m1 <= (h2 % 12) * 60 + m2
                if (p1 == null) p1 = if (ordered) p2 else flip(p2!!)
                if (p2 == null) p2 = if (ordered) p1 else flip(p1!!)
                start = to24(h1, m1, p1!!)
                end = to24(h2, m2, p2!!)
                if (end == 0 && start > 0) end = 1439
            }
            if (end > 1439) end = 1439
            val d = end - start
            if (d < 30 || d > 6 * 60) continue
            return TimeMatch(TimeRange(start, end), m.range)
        }
        return null
    }

    private fun flip(p: String) = if (p == "AM") "PM" else "AM"
    private fun to24(h: Int, m: Int, p: String) = (h % 12 + if (p == "PM") 12 else 0) * 60 + m
}
