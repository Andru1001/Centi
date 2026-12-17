package io.github.andru1001.centi.academic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GradesHeadlineTest {
    private val d = LocalDate.of(2026, 10, 6)

    @Test fun empty() {
        assertEquals(
            "Aún no hay evaluaciones en este ciclo. Importa un sílabo para empezar.",
            GradesHeadline.text(0, 0, 0, d),
        )
    }

    @Test fun noneDone() {
        assertEquals("Este ciclo tienes 18 evaluaciones en tus 4 cursos. Vamos paso a paso.", GradesHeadline.text(0, 18, 4, d))
    }

    @Test fun singulars() {
        assertEquals("Este ciclo tienes 1 evaluación en tu curso. Vamos paso a paso.", GradesHeadline.text(0, 1, 1, d))
        assertEquals("Completaste la evaluación del ciclo. Buen trabajo.", GradesHeadline.text(1, 1, 1, d))
        assertTrue(GradesHeadline.text(1, 5, 1, d).let { !it.contains("tus 1") && !it.contains("1 cursos") })
    }

    @Test fun middle() {
        val t = GradesHeadline.text(2, 18, 4, d)
        assertTrue(t, t.contains("2 de 18"))
    }

    @Test fun allDone() {
        assertEquals("Completaste las 18 evaluaciones del ciclo. Buen trabajo.", GradesHeadline.text(18, 18, 4, d))
    }

    @Test fun deterministicAndVaried() {
        assertEquals(GradesHeadline.text(2, 18, 4, d), GradesHeadline.text(2, 18, 4, d))
        val set = (0 until 7).map { GradesHeadline.text(2, 18, 4, d.plusDays(it.toLong())) }.toSet()
        assertTrue(set.size >= 2)
    }
}
