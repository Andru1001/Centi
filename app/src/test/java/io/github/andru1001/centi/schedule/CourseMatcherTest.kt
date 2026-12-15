package io.github.andru1001.centi.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CourseMatcherTest {
    private val names = listOf(
        "Tecnología de los materiales", "Fundamentos del Planeamiento Urbano y Regional", "Mecánica de suelos II",
        "Métodos numéricos", "Costos y presupuestos", "Dinámica", "Tecnología del concreto", "Mecánica de suelos I",
        "Resistencia de materiales", "Dibujo de ingeniería",
    )
    private val courses = names.mapIndexed { i, n -> (i + 1L) to n }

    private fun best(abbr: String, list: List<Pair<Long, String>> = courses): String? =
        CourseMatcher.best(abbr, list)?.let { id -> list.first { it.first == id }.second }

    @Test fun tec() {
        for (a in listOf("TEC. DE MATERIALES", "TEC.DEMATERIALES")) {
            assertEquals("Tecnología de los materiales", best(a))
            assertEquals(1.0, CourseMatcher.score(a, "Tecnología de los materiales")!!, 1e-9)
        }
    }

    @Test fun fund() {
        for (a in listOf("FUND. PLAN. URBANO", "FUND.PLAN.URBANO")) {
            assertEquals("Fundamentos del Planeamiento Urbano y Regional", best(a))
            assertEquals(0.85, CourseMatcher.score(a, "Fundamentos del Planeamiento Urbano y Regional")!!, 1e-9)
        }
    }

    @Test fun suelos() {
        assertEquals("Mecánica de suelos II", best("MEC.DE SUELOS II"))
        assertEquals("Mecánica de suelos II", best("MEC.DESUELOSII"))
        assertEquals("Mecánica de suelos I", best("MEC.DE SUELOS I"))
    }

    @Test fun others() {
        assertEquals("Métodos numéricos", best("MÉTOD.NUMÉRICOS"))
        assertEquals("Métodos numéricos", best("METOD.NUMERICOS"))
        assertEquals("Costos y presupuestos", best("COS. Y PRESUPUESTOS"))
        assertEquals("Costos y presupuestos", best("COS.YPRESUPUESTOS"))
        assertEquals("Dinámica", best("DINÁMICA"))
    }

    @Test fun noMatch() = assertNull(best("QUÍMICA GENERAL"))

    @Test fun ambiguousSuelosWithoutRoman() {
        assertNull(best("MEC. DE SUELOS"))
        val onlyII = courses.filter { it.second == "Mecánica de suelos II" }
        assertEquals("Mecánica de suelos II", best("MEC. DE SUELOS", onlyII))
    }

    @Test fun partialNameStillMatches() {
        val list = listOf(1L to "Dinámica estructural")
        assertEquals("Dinámica estructural", best("DINAMICA", list))
        assertEquals(0.85, CourseMatcher.score("DINAMICA", "Dinámica estructural")!!, 1e-9)
    }

    @Test fun keyIgnoresSpacesDotsAccents() {
        assertEquals("MECDESUELOSII", CourseMatcher.key("MEC.DE SUELOS II"))
        assertEquals("MECDESUELOSII", CourseMatcher.key("MEC.DESUELOSII"))
        assertEquals("METODNUMERICOS", CourseMatcher.key("MÉTOD.NUMÉRICOS"))
    }
}
