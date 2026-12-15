package io.github.andru1001.centi.schedule

import java.text.Normalizer
import kotlin.math.abs

/** Empareja abreviaturas del horario ("TEC. DE MATERIALES") con nombres de curso. */
object CourseMatcher {
    private val STOP = setOf("de", "del", "la", "las", "los", "el", "y", "e", "en", "a", "al", "para", "por", "con")
    private val ROMAN = Regex("^[ivx]+$")
    private val MARKS = Regex("\\p{Mn}+")
    private val NON_ALNUM = Regex("[^a-z0-9]+")
    private const val MIN_SCORE = 0.6

    /** Solo letras y dígitos, sin tildes, en mayúsculas. */
    fun key(raw: String): String = words(raw).joinToString("").uppercase()

    private fun words(s: String): List<String> =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(MARKS, "")
            .split(NON_ALNUM).filter { it.isNotEmpty() }

    private fun penalty(w: String) = when {
        w in STOP -> 0.0
        ROMAN.matches(w) -> 2.0
        else -> 1.0
    }

    /** 0..1, o null si la abreviatura no casa con el nombre. */
    fun score(abbr: String, courseName: String): Double? {
        val a = words(abbr).joinToString("")
        val c = words(courseName)
        if (a.isEmpty() || c.isEmpty()) return null
        val memo = HashMap<Int, Double?>()
        fun f(i: Int, j: Int): Double? {
            if (i == a.length) {
                var p = 0.0
                for (k in j until c.size) p += penalty(c[k])
                return p
            }
            if (j == c.size) return null
            val key = i * 1000 + j
            if (memo.containsKey(key)) return memo[key]
            var best: Double? = null
            f(i, j + 1)?.let { best = it + penalty(c[j]) }
            val w = c[j]
            val maxL = minOf(w.length, a.length - i)
            for (len in maxL downTo 1) {
                if (!a.regionMatches(i, w, 0, len)) continue
                if (ROMAN.matches(w) && len != w.length) continue
                val extra = if (len == 1 && w.length > 1 && w !in STOP) 0.5 else 0.0
                f(i + len, j + 1)?.let { v ->
                    val s = v + extra
                    if (best == null || s < best!!) best = s
                }
            }
            memo[key] = best
            return best
        }
        val pen = f(0, 0) ?: return null
        return (1.0 - 0.15 * pen).coerceAtLeast(0.0)
    }

    /** Id del mejor curso con puntuación ≥ 0,6; null si ninguno o si hay empate. */
    fun best(abbr: String, courses: List<Pair<Long, String>>): Long? {
        val scored = courses.mapNotNull { (id, name) -> score(abbr, name)?.let { id to it } }
            .filter { it.second >= MIN_SCORE }
            .sortedByDescending { it.second }
        if (scored.isEmpty()) return null
        if (scored.size > 1 && abs(scored[0].second - scored[1].second) < 0.01) return null
        return scored[0].first
    }
}
