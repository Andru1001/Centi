package io.github.andru1001.centi.ui.deck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckFilterTest {
    @Test
    fun matches() {
        assertTrue(DeckFilter.All.matches(null, true))
        assertTrue(DeckFilter.Events.matches(null, false))
        assertFalse(DeckFilter.Events.matches(3L, true))
        assertTrue(DeckFilter.Course(3).matches(3L, true))
        assertFalse(DeckFilter.Course(3).matches(4L, true))
        assertFalse(DeckFilter.Course(3).matches(null, false))
    }

    @Test
    fun keys() {
        for (f in listOf(DeckFilter.All, DeckFilter.Events, DeckFilter.Course(7))) {
            assertEquals(f, DeckFilter.fromKey(f.toKey()))
        }
        assertEquals(DeckFilter.All, DeckFilter.fromKey("basura"))
        assertEquals(DeckFilter.All, DeckFilter.fromKey(null))
    }
}
