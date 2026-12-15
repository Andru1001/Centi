package io.github.andru1001.centi.syllabus

import java.text.Normalizer

/** Modalidad grupal/individual a partir de la columna "Calificación" del sílabo. */
object Modality {
    private val MARKS = Regex("\\p{Mn}+")
    private val PCT = Regex("(\\d{1,3})\\s*%\\s*(grupal|individual)")

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(MARKS, "")

    fun label(grading: String): String {
        val n = norm(grading)
        val parts = PCT.findAll(n).map { it.groupValues[1] to it.groupValues[2] }.toList()
        val words = parts.map { it.second }.distinct()
        if (words.size >= 2) return parts.distinctBy { it.second }.joinToString(", ") { "${it.first}% ${it.second}" }
        if (words.size == 1) return words[0]
        val first = Regex("grupal|individual").find(n)
        return first?.value ?: ""
    }
}
