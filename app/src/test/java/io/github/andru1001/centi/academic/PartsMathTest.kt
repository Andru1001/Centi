package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.PartsMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class PartsMathTest {
    private val mockup = listOf(
        PartInput("Informe", 40.0, 15.0),
        PartInput("Avance", 20.0, 17.0),
        PartInput("Exposición", 40.0, null),
    )

    private fun r2(x: Double) = Math.round(x * 100.0) / 100.0

    @Test fun percentExampleFromMockup() {
        val r = PartsMath.result(PartsMode.PERCENT, mockup)
        assertEquals(15.67, r2(r.partial!!), 0.0)
        assertEquals(0.6, r.fraction, 1e-9)
        assertNull(r.final)
        assertEquals(listOf("Exposición"), r.pending.map { it.name })
        val e = PartsMath.evals(25.0, PartsMode.PERCENT, mockup, null)
        assertEquals(2, e.size)
        assertEquals(15.0, e[0].weight, 1e-9)
        assertEquals(15.6666666667, e[0].grade!!, 1e-6)
        assertEquals(10.0, e[1].weight, 1e-9)
        assertNull(e[1].grade)
    }

    @Test fun contributionMatchesReqFormula() {
        val g = GradeMath.course(PartsMath.evals(25.0, PartsMode.PERCENT, mockup, null) + Eval(75.0, null))
        assertEquals(2.35, g.accumulated, 0.0)
        assertEquals(15.0, g.evaluatedWeight, 1e-9)
        assertEquals(85.0, g.pendingWeight, 1e-9)
    }

    @Test fun courseWithPartsNeeded() {
        val g = GradeMath.course(listOf(Eval(40.0, 12.0)) + PartsMath.evals(60.0, PartsMode.PERCENT, mockup, null))
        assertEquals(10.44, g.accumulated, 0.0)
        assertEquals(76.0, g.evaluatedWeight, 1e-9)
        assertEquals(0.3, g.needed!!, 0.0)
    }

    @Test fun pointsExampleFromMockup() {
        val parts = listOf(PartInput("Póster", 8.0, 7.0), PartInput("Exposición", 12.0, 10.5))
        val r = PartsMath.result(PartsMode.POINTS, parts)
        assertEquals(17.5, r.final!!, 0.0)
        assertEquals(1.0, r.fraction, 0.0)
        val e = PartsMath.evals(15.0, PartsMode.POINTS, parts, null)
        assertEquals(1, e.size)
        assertEquals(15.0, e[0].weight, 1e-9)
        assertEquals(17.5, e[0].grade!!, 1e-9)
    }

    @Test fun pointsPartial() {
        val parts = listOf(PartInput("Póster", 8.0, 7.0), PartInput("Exposición", 12.0, null))
        val r = PartsMath.result(PartsMode.POINTS, parts)
        assertEquals(0.4, r.fraction, 1e-9)
        assertEquals(17.5, r.partial!!, 1e-9)
        assertNull(r.final)
        val e = PartsMath.evals(15.0, PartsMode.POINTS, parts, null)
        assertEquals(6.0, e[0].weight, 1e-9)
        assertEquals(17.5, e[0].grade!!, 1e-9)
        assertEquals(9.0, e[1].weight, 1e-9)
        assertNull(e[1].grade)
    }

    @Test fun noScores() {
        val parts = listOf(PartInput("A", 50.0, null), PartInput("B", 50.0, null))
        assertEquals(listOf(Eval(25.0, null)), PartsMath.evals(25.0, PartsMode.PERCENT, parts, null))
    }

    @Test fun noneModeOrNoParts() {
        assertEquals(listOf(Eval(25.0, 14.0)), PartsMath.evals(25.0, PartsMode.NONE, mockup, 14.0))
        assertEquals(listOf(Eval(25.0, 14.0)), PartsMath.evals(25.0, PartsMode.PERCENT, emptyList(), 14.0))
        val withZero = listOf(PartInput("A", 0.0, 10.0), PartInput("B", 100.0, 12.0))
        assertEquals(1, PartsMath.result(PartsMode.PERCENT, withZero).parts.size)
    }

    @Test fun sumsNormalized() {
        val pct = PartsMath.result(PartsMode.PERCENT, listOf(PartInput("A", 30.0, 10.0), PartInput("B", 30.0, 20.0)))
        assertEquals(15.0, pct.final!!, 0.0)
        assertEquals(1.0, pct.fraction, 0.0)
        val pts = PartsMath.result(PartsMode.POINTS, listOf(PartInput("A", 8.0, 8.0), PartInput("B", 10.0, 5.0)))
        assertEquals(14.44, pts.final!!, 0.0)
    }

    @Test fun clamped() {
        val a = PartsMath.result(PartsMode.PERCENT, listOf(PartInput("A", 100.0, 25.0)))
        assertEquals(20.0, a.partial!!, 0.0)
        val b = PartsMath.result(PartsMode.POINTS, listOf(PartInput("A", 8.0, 10.0)))
        assertEquals(20.0, b.partial!!, 0.0)
    }

    @Test fun thirdsSumExactly() {
        val parts = listOf(PartInput("A", 1.0, 12.0), PartInput("B", 1.0, null), PartInput("C", 1.0, null))
        val e = PartsMath.evals(25.0, PartsMode.PERCENT, parts, null)
        assertEquals(8.333333, e[0].weight, 0.0)
        assertEquals(16.666667, e[1].weight, 0.0)
        val sum = e.fold(BigDecimal.ZERO) { a, x -> a.add(BigDecimal.valueOf(x.weight)) }
        assertEquals(0, sum.compareTo(BigDecimal("25.0")))
    }

    @Test fun parse() {
        assertEquals(40.0, PartsMath.parseAmount(PartsMode.PERCENT, "40")!!, 0.0)
        assertNull(PartsMath.parseAmount(PartsMode.PERCENT, "0"))
        assertNull(PartsMath.parseAmount(PartsMode.PERCENT, "101"))
        assertEquals(12.5, PartsMath.parseAmount(PartsMode.POINTS, "12,5")!!, 0.0)
        assertNull(PartsMath.parseAmount(PartsMode.POINTS, "21"))
        assertEquals(10.5, PartsMath.parseScore(PartsMode.POINTS, 12.0, "10,5")!!, 0.0)
        assertNull(PartsMath.parseScore(PartsMode.POINTS, 12.0, "13"))
        assertNull(PartsMath.parseScore(PartsMode.PERCENT, 40.0, "21"))
    }

    @Test fun convert() {
        assertEquals(8.0 to 6.0, PartsMath.convert(PartsMode.PERCENT, PartsMode.POINTS, 40.0, 15.0))
        assertEquals(40.0 to 17.5, PartsMath.convert(PartsMode.POINTS, PartsMode.PERCENT, 8.0, 7.0))
        assertEquals(8.0 to null, PartsMath.convert(PartsMode.PERCENT, PartsMode.POINTS, 40.0, null))
    }
}
