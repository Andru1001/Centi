package io.github.andru1001.centi.util

import java.text.Normalizer

object ValueOf {
    const val TOTAL = "de la nota total"
    private val TOTALS = setOf(
        "", "de la nota", "la nota", "nota", "de la nota total", "la nota total", "nota total", "total",
        "de la calificacion", "la calificacion", "calificacion", "de la calificacion total", "calificacion total",
    )
    private val SPACES = Regex("\\s+")
    private val MARKS = Regex("\\p{Mn}+")

    private fun key(s: String) =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(MARKS, "")

    fun normalize(raw: String): String {
        val clean = raw.trim().replace(SPACES, " ").trimEnd('.', ' ')
        val k = key(clean)
        if (k in TOTALS) return TOTAL
        val lowered = clean.replaceFirstChar { it.lowercaseChar() }
        if (k.startsWith("nota ") || k.startsWith("calificacion ")) return "de la $lowered"
        if (k.startsWith("la ")) return "de $lowered"
        return clean
    }

    fun isTotal(raw: String): Boolean = normalize(raw) == TOTAL
}
