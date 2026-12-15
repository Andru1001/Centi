package io.github.andru1001.centi.centi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class CentiLayoutTest {
    private val sizes = listOf(72f to 64f, 132f to 96f, 200f to 110f, 320f to 160f)

    @Test
    fun segmentsFor_limits() {
        assertEquals(3, CentiLayout.segmentsFor(0))
        assertEquals(18, CentiLayout.segmentsFor(35))
        assertEquals(50, CentiLayout.segmentsFor(250))
    }

    @Test
    fun allSegmentsInsideAndSpacedEvenly() {
        for ((w, h) in sizes) for (n in 3..50) {
            val g = CentiLayout.layout(n, w, h)
            val s = g.s
            assertTrue("s>0 n=$n ${w}x$h", s > 0f)
            assertEquals(n, g.segments.size)
            for (p in g.segments + g.head) {
                assertTrue("x=${p.x} s=$s n=$n ${w}x$h", p.x >= 0.8f * s - 0.01f && p.x <= w - 0.8f * s + 0.01f)
                assertTrue("y=${p.y} s=$s n=$n ${w}x$h", p.y >= 0.8f * s - 0.01f && p.y <= h - 0.8f * s + 0.01f)
            }
            for (i in 1 until g.segments.size) {
                val a = g.segments[i - 1]
                val b = g.segments[i]
                val d = hypot(a.x - b.x, a.y - b.y)
                assertTrue("dist=$d s=$s n=$n ${w}x$h", abs(d - s) <= 0.01f * s)
            }
        }
    }

    @Test
    fun deterministic() {
        assertEquals(CentiLayout.layout(18, 200f, 110f), CentiLayout.layout(18, 200f, 110f))
    }

    @Test
    fun referenceValues() {
        val a = CentiLayout.layout(50, 200f, 110f)
        assertTrue("s=${a.s}", a.s in 10.5f..12.5f)
        assertEquals(4, a.rows)
        val b = CentiLayout.layout(6, 72f, 64f)
        assertTrue("s=${b.s}", b.s in 10.5f..12.5f)
        assertEquals(2, b.rows)
        val c = CentiLayout.layout(3, 200f, 110f)
        assertTrue("s=${c.s}", c.s in 20f..25f)
        assertEquals(1, c.rows)
    }
}
