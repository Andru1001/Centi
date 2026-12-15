package io.github.andru1001.centi.syllabus

import io.github.andru1001.centi.data.EventType
import java.text.Normalizer

/** Convierte el texto "Tipo de evaluación" del sílabo en un tipo de carta. Gana la primera regla que case. */
object SyllabusTypeMapper {
    private val MARKS = Regex("\\p{Mn}+")

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(MARKS, "")

    fun map(typeText: String): EventType {
        val n = norm(typeText)
        fun has(vararg words: String) = words.any { n.contains(it) }
        return when {
            has("examen") -> EventType.EE
            has("laboratorio") -> EventType.LB
            has("practica") -> EventType.PR
            has("sustentacion", "exposicion", "presentacion") -> EventType.SU
            has("informe") -> EventType.IF
            has("trabajo", "proyecto", "investigacion") -> EventType.TI
            has("participacion") -> EventType.PP
            has("ejercicio", "evaluacion continua", "colaborativ") -> EventType.EC
            has("tarea") -> EventType.TA
            else -> EventType.PR
        }
    }
}
