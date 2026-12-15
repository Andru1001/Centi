package io.github.andru1001.centi.centi

import org.junit.Assert.assertEquals
import org.junit.Test

class CentiTapsTest {
    @Test fun tenFastTaps() {
        val c = TapCounter()
        val r = (0 until 10).map { c.register(it * 100L) }
        for (i in 0..2) assertEquals(TapReaction.NONE, r[i].reaction)
        for (i in 3..8) {
            assertEquals(TapReaction.TICKLE, r[i].reaction)
            assertEquals(i + 1, r[i].count)
        }
        assertEquals(TapReaction.ANGRY, r[9].reaction)
        assertEquals(TapReaction.NONE, c.register(900L + 500L).reaction)
        // Tras el enfriamiento vuelve a contar desde 1.
        val after = c.register(900L + 3_000L)
        assertEquals(TapReaction.NONE, after.reaction)
        assertEquals(1, after.count)
    }

    @Test fun slowTapsNeverAngry() {
        val c = TapCounter()
        for (i in 0 until 10) assertEquals(true, c.register(i * 600L).reaction != TapReaction.ANGRY)
    }

    @Test fun boundaryCounts() {
        val c = TapCounter()
        c.register(0)
        assertEquals(2, c.register(5000).count)
        assertEquals(1, c.register(10001).count)
    }

    @Test fun phrases() {
        assertEquals(CentiTapPhrases.angry(0), CentiTapPhrases.angry(3))
        assertEquals("Jaja, cosquillas", CentiTapPhrases.tickle(4))
    }
}
