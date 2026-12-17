package io.github.andru1001.centi.centi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.sin

class CentiMotionTest {
    private fun pose(m: CentiMode, t: Float) = CentiPose().also { CentiMotion.pose(m, t, it) }

    @Test fun reset() {
        val p = pose(CentiMode.ANGRY, 0.3f)
        p.reset()
        assertTrue(p.dx.all { it == 0f } && p.dy.all { it == 0f } && p.ang.all { it == 0f } && p.leg.all { it == 0f })
        assertEquals(0f, p.ant, 0f)
        assertFalse(p.angry); assertFalse(p.eyeClosed)
        assertEquals(0f, p.stars, 0f)
    }

    @Test fun idleBounds() {
        for (i in 0..100) {
            val p = pose(CentiMode.IDLE, i / 100f)
            for (r in 0 until 12) {
                assertTrue(abs(p.dy[r]) <= 4.0001f)
                assertTrue(abs(p.ang[r]) <= 1.5001f)
                assertTrue(abs(p.leg[r]) <= 5.0001f)
                assertEquals(0f, p.dx[r], 0f)
            }
            assertTrue(abs(p.ant) <= 7.0001f)
        }
        assertEquals((4 * sin(-0.55)).toFloat(), pose(CentiMode.IDLE, 0f).dy[1], 1e-4f)
    }

    @Test fun walkLegs() {
        var max = 0f
        for (i in 0..200) {
            val p = pose(CentiMode.WALK, i / 200f)
            assertEquals(-p.leg[0], p.leg[1], 1e-4f)
            max = maxOf(max, abs(p.leg[0]))
        }
        assertTrue(max >= 15.9f)
    }

    @Test fun happy() {
        val p = pose(CentiMode.HAPPY, 0.175f)
        assertEquals(-55f, p.dy[0], 0.01f)
        assertEquals((-55 * sin(PI * 0.086 / 0.7)).toFloat(), p.dy[11], 0.05f)
        for (t in floatArrayOf(0f, 0.999f)) assertTrue(pose(CentiMode.HAPPY, t).dy.all { abs(it) <= 0.5f })
        assertEquals(1f, pose(CentiMode.HAPPY, 0.2f).stars, 1e-3f)
        assertEquals(0f, pose(CentiMode.HAPPY, 0.05f).stars, 0f)
    }

    @Test fun angry() {
        val p = pose(CentiMode.ANGRY, 0.3f)
        assertTrue(p.dx.all { it == p.dx[0] })
        assertTrue(abs(p.dx[0]) <= 9f)
        assertTrue(abs(pose(CentiMode.ANGRY, 0.7f).dx[0]) <= 1.8001f)
        assertEquals(-10f, pose(CentiMode.ANGRY, 0f).ant, 1e-4f)
        assertTrue(p.angry)
    }

    @Test fun blend() {
        val a = pose(CentiMode.IDLE, 0.2f)
        val b = pose(CentiMode.WALK, 0.2f)
        val o = CentiPose()
        CentiMotion.blend(a, b, 0f, o); assertEquals(a.dy[3], o.dy[3], 1e-6f)
        CentiMotion.blend(a, b, 1f, o); assertEquals(b.dy[3], o.dy[3], 1e-6f)
        CentiMotion.blend(a, b, 0.5f, o); assertEquals((a.dy[3] + b.dy[3]) / 2, o.dy[3], 1e-5f)
    }

    @Test fun blink() {
        var closed = 0
        var run = 0L
        var maxOpen = 0L
        val step = 10L
        var ms = 0L
        while (ms < 60_000) {
            if (CentiMotion.blinkClosed(ms)) { closed++; run = 0 } else { run += step; maxOpen = maxOf(maxOpen, run) }
            assertEquals(CentiMotion.blinkClosed(ms), CentiMotion.blinkClosed(ms))
            ms += step
        }
        val frac = closed / 6000f
        assertTrue("frac=$frac", frac in 0.02f..0.06f)
        assertTrue("maxOpen=$maxOpen", maxOpen <= 6500)
        assertTrue(CentiMotion.blinkClosed(3500)); assertFalse(CentiMotion.blinkClosed(3600))
    }

    @Test fun appendages() {
        val p = pose(CentiMode.WALK, 0.1f)
        val ants = CentiRig.parts.filter { it.kind == PartKind.ANTENNA }
        assertEquals(-0.8f * CentiMotion.appendageAngle(ants[0], p), CentiMotion.appendageAngle(ants[1], p), 1e-5f)
        val legs = CentiRig.parts.filter { it.kind == PartKind.LEG && it.seg == 3 }
        assertEquals(legs.size, 2)
        assertEquals(-CentiMotion.appendageAngle(legs[0], p), CentiMotion.appendageAngle(legs[1], p), 1e-5f)
    }
}
