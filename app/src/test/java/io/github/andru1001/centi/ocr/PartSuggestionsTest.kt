package io.github.andru1001.centi.ocr

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PartSuggestionsTest {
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

    private fun parse(text: String) = SuggestionParser.parse(text, LocalDate.of(2026, 12, 15))

    @Test fun rubricGroup() {
        val g = PartSuggestions.groups(parse(rubric).parts)
        assertEquals(1, g.size)
        assertEquals("Entrega final", g[0].parent)
        assertEquals(listOf("Póster", "Exposición"), g[0].parts.map { it.title })
        assertEquals("Entrega final: Póster 8 p · Exposición 12 p", PartSuggestions.label(g[0]))
    }

    @Test fun withoutParent() {
        val g = PartSuggestions.groups(listOf(PartSuggestion("Informe", 2.5, null), PartSuggestion("Video", 3.0, null)))
        assertEquals("Informe 2,5 p · Video 3 p", PartSuggestions.label(g[0]))
    }

    @Test fun twoParents() {
        val list = listOf(
            PartSuggestion("Póster", 8.0, "Entrega final"),
            PartSuggestion("Exposición", 12.0, "Entrega final"),
            PartSuggestion("Resumen", 5.0, "Avance"),
            PartSuggestion("Demo", 5.0, "Avance"),
        )
        assertEquals(listOf("Entrega final", "Avance"), PartSuggestions.groups(list).map { it.parent })
        assertEquals(listOf("Avance", "Entrega final"), PartSuggestions.groups(list, "Avance").map { it.parent })
    }

    @Test fun nullPointsDropped() {
        val list = listOf(PartSuggestion("Póster", null, "X"), PartSuggestion("Demo", 5.0, "X"))
        assertEquals(listOf("Demo"), PartSuggestions.groups(list)[0].parts.map { it.title })
    }
}
