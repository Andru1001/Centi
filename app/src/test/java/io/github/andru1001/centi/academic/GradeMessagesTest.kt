package io.github.andru1001.centi.academic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GradeMessagesTest {
    private fun g(vararg p: Pair<Double, Double?>) = GradeMath.course(p.map { Eval(it.first, it.second) })

    @Test
    fun withoutGrades() {
        assertEquals("Aún sin notas · 5 tareas pendientes", GradeMessages.courseLine(g(), 5).text)
        assertEquals("Aún sin notas · 1 tarea pendiente", GradeMessages.courseLine(g(50.0 to null), 1).text)
        assertEquals("Aún sin notas · 0 tareas pendientes", GradeMessages.courseLine(g(50.0 to null, 50.0 to null), 0).text)
    }

    @Test
    fun needed() {

        val line = GradeMessages.courseLine(g(40.0 to 12.0, 60.0 to null), 1)
        assertEquals("40% evaluado · necesitas 9,5 en lo que falta para aprobar", line.text)
        assertEquals("9,5", line.bold)
    }

    @Test
    fun fractionalEvaluated() {
        val line = GradeMessages.courseLine(g(8.333333 to 12.0, 91.666667 to null), 1)
        assertEquals("8,3% evaluado · necesitas 10,4 en lo que falta para aprobar", line.text)
    }

    @Test
    fun alreadyPassed() {
        val line = GradeMessages.courseLine(g(70.0 to 20.0, 30.0 to null), 1)
        assertEquals("70% evaluado · ¡Ya aprobaste, jefe!", line.text)
        assertNull(line.bold)
    }

    @Test
    fun unreachable() {
        val line = GradeMessages.courseLine(g(60.0 to 2.0, 40.0 to null), 1)
        assertEquals("60% evaluado · ni con 20 en lo que falta llegas. Habla con tu profe, jefe.", line.text)
    }

    @Test
    fun finalGrade() {
        assertEquals("Nota final 13,80 · Aprobado", GradeMessages.courseLine(g(40.0 to 12.0, 60.0 to 15.0), 0).text)
        assertEquals("Nota final 8,00 · Desaprobado", GradeMessages.courseLine(g(100.0 to 8.0), 0).text)
    }

    @Test
    fun weightWarning() {
        assertNull(GradeMessages.weightWarning(100.0))
        assertNull(GradeMessages.weightWarning(0.0))
        assertEquals("Los pesos suman 95%", GradeMessages.weightWarning(95.0))
        assertEquals("Los pesos suman 102,5%", GradeMessages.weightWarning(102.5))
    }
}
