package io.github.andru1001.centi.data

import java.text.Normalizer

/** Utilidades puras para nombres de curso. */
object CourseNames {
    private val STOP = setOf("de", "del", "la", "las", "los", "el", "y", "e", "en", "a", "al", "para", "por", "con")
    private val GENERIC = setOf(
        "fundamentos", "introduccion", "principios", "taller", "seminario", "topicos", "teoria",
    )
    private val ROMAN = Regex("^[IVX]+$")
    private val SPACES = Regex("\\s+")
    private val MARKS = Regex("\\p{Mn}+")

    fun key(s: String): String =
        Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
            .replace(MARKS, "")
            .replace(SPACES, " ")

    fun prettify(s: String): String {
        val clean = s.trim().replace(SPACES, " ")
        if (clean.isEmpty()) return clean
        val letters = clean.filter { it.isLetter() }
        val upper = letters.count { it.isUpperCase() }
        if (letters.isNotEmpty() && upper.toDouble() / letters.length > 0.7) {
            val sentence = clean.split(" ").joinToString(" ") { w ->
                if (ROMAN.matches(w)) w else w.lowercase()
            }
            return sentence.replaceFirstChar { it.uppercaseChar() }
        }
        return clean.replaceFirstChar { it.uppercaseChar() }
    }

    fun shortName(name: String): String {
        val clean = name.trim().replace(SPACES, " ")
        if (clean.length <= 18) return clean
        val words = clean.split(" ").toMutableList()
        var roman: String? = null
        if (words.size > 1 && ROMAN.matches(words.last())) roman = words.removeAt(words.lastIndex)
        val sig = words.filter { key(it) !in STOP && key(it) !in GENERIC }
        var base = when {
            sig.isEmpty() -> clean.take(18)
            sig.size == 1 -> sig[0]
            sig.size == 2 -> "${sig[0].take(3)}. ${sig[1]}"
            else -> sig[0]
        }
        if (roman != null && sig.isNotEmpty()) base = "$base $roman"
        return base.replaceFirstChar { it.uppercaseChar() }
    }

    /** Primer color (0..7) no usado; si están todos, rota por cantidad. */
    fun nextColor(used: Set<Int>): Int =
        (0..7).firstOrNull { it !in used } ?: (used.size % 8)
}
