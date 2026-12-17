package io.github.andru1001.centi.academic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeSimulationTest {
    @Test
    fun simulatedCompletesCourse() {
        val g = GradeSimulation.course(listOf(SimEval(1, 40.0, 12.0, null), SimEval(2, 60.0, null, 15.0)))
        assertEquals(13.80, g.final!!, 0.0001)
        assertEquals(14, g.rounded)
        assertEquals(true, g.passed)
    }

    @Test
    fun withoutSimulated() {
        val g = GradeSimulation.course(listOf(SimEval(1, 40.0, 12.0, null), SimEval(2, 60.0, null, null)))
        assertNull(g.final)
        assertEquals(9.5, g.needed!!, 0.0001)
    }

    @Test
    fun realWinsOverSimulated() {
        val a = GradeSimulation.course(listOf(SimEval(1, 100.0, 12.0, 20.0)))
        assertEquals(12.0, a.final!!, 0.0001)
    }

    @Test
    fun failing() {
        val g = GradeSimulation.course(listOf(SimEval(1, 100.0, null, 8.0)))
        assertTrue(g.passed == false)
    }

    @Test
    fun cycleAverage() {
        assertEquals(14.50, GradeSimulation.cycleAverage(listOf(15 to 3), 14, 3)!!, 0.0001)
        assertNull(GradeSimulation.cycleAverage(emptyList(), null, 3))
        assertEquals(15.00, GradeSimulation.cycleAverage(listOf(15 to 3), null, 3)!!, 0.0001)
    }
}
