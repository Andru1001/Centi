package io.github.andru1001.centi.academic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeMathTest {
    private fun ev(vararg p: Pair<Int, Int>) = p.map { Eval(it.first.toDouble(), it.second.toDouble()) }

    private fun check(evals: List<Eval>, final: Double, rounded: Int) {
        val g = GradeMath.course(evals)
        assertEquals(final, g.final!!, 0.0001)
        assertEquals(rounded, g.rounded)
    }

    @Test
    fun excelCourses() {
        check(ev(15 to 13, 25 to 19, 20 to 19, 10 to 15, 30 to 9), 14.70, 15)
        check(ev(15 to 14, 20 to 10, 20 to 7, 20 to 10, 25 to 14), 11.00, 11)
        check(ev(25 to 7, 25 to 11, 10 to 17, 15 to 17, 25 to 14), 12.25, 12)
        check(ev(5 to 15, 20 to 11, 5 to 17, 20 to 11, 20 to 18, 30 to 11), 12.90, 13)
        check(ev(5 to 19, 35 to 13, 5 to 17, 20 to 18, 35 to 19), 16.60, 17)
        check(ev(25 to 15, 25 to 17, 25 to 19, 25 to 19), 17.50, 18)
    }

    @Test
    fun weightedAverage() {
        val avg = GradeMath.weightedAverage(listOf(15 to 3, 11 to 4, 12 to 4, 13 to 3, 17 to 3, 18 to 3))
        assertEquals(14.05, avg!!, 0.0001)
        assertEquals("14,05", GradeMath.format2(avg))
        assertNull(GradeMath.weightedAverage(emptyList()))
    }

    @Test
    fun needed() {
        assertEquals(9.0, GradeMath.neededToPass(4.2, 70.0)!!, 0.0001)
        assertTrue(GradeMath.neededToPass(11.0, 30.0)!! <= 0.0)
        assertEquals(21.3, GradeMath.neededToPass(2.0, 40.0)!!, 0.0001)
        assertNull(GradeMath.neededToPass(5.0, 0.0))
    }

    @Test
    fun passedAndWeights() {
        assertEquals(true, GradeMath.course(listOf(Eval(100.0, 10.5))).passed)
        assertEquals(false, GradeMath.course(listOf(Eval(100.0, 10.49))).passed)
        assertEquals(95.0, GradeMath.course(listOf(Eval(95.0, 12.0))).totalWeight, 0.0001)
    }

    @Test
    fun pendingCourse() {
        val g = GradeMath.course(listOf(Eval(40.0, 12.0), Eval(60.0, null)))
        assertEquals(4.8, g.accumulated, 0.0001)
        assertEquals(40.0, g.evaluatedWeight, 0.0001)
        assertEquals(60.0, g.pendingWeight, 0.0001)
        assertNull(g.final)
        assertEquals(9.5, g.needed!!, 0.0001)
    }

    @Test
    fun roundingAndFormats() {
        assertEquals(15, GradeMath.roundHalfUp(14.70))
        assertEquals(12, GradeMath.roundHalfUp(12.25))
        assertEquals(18, GradeMath.roundHalfUp(17.50))
        assertEquals("14", GradeMath.format1(14.0))
        assertEquals("9,8", GradeMath.format1(9.8))
        assertEquals("14,70", GradeMath.format2(14.7))
    }
}
