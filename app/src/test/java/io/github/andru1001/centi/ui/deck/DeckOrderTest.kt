package io.github.andru1001.centi.ui.deck

import org.junit.Assert.assertEquals
import org.junit.Test

class DeckOrderTest {
    @Test
    fun insertBefore_keepsSameTopCard() {
        val idx = resolveTopIndex(listOf(9L, 1L, 2L, 3L), previousTopId = 2L, previousIndex = 1)
        assertEquals(2, idx)
    }

    @Test
    fun deleteTopInMiddle_keepsIndex() {
        val ids = listOf(1L, 3L)
        val idx = resolveTopIndex(ids, previousTopId = 2L, previousIndex = 1)
        assertEquals(1, idx)
        assertEquals(3L, ids[idx])
    }

    @Test
    fun deleteTopWhenLast_wrapsToZero() {
        assertEquals(0, resolveTopIndex(listOf(1L, 2L), previousTopId = 3L, previousIndex = 2))
    }

    @Test
    fun emptyList_isZero() {
        assertEquals(0, resolveTopIndex(emptyList(), previousTopId = 3L, previousIndex = 2))
    }

    @Test
    fun nullTopId_usesIndex() {
        assertEquals(1, resolveTopIndex(listOf(1L, 2L, 3L), previousTopId = null, previousIndex = 1))
    }

    @Test
    fun visibleIds_wrapsAround() {
        assertEquals(listOf(3L, 0L, 1L), visibleIds(listOf(0L, 1L, 2L, 3L), topIndex = 3, count = 3))
    }

    @Test
    fun visibleIds_fewerThanCount() {
        assertEquals(listOf(7L), visibleIds(listOf(7L), topIndex = 0, count = 4))
    }

    @Test
    fun next_singleItem_isZero() {
        assertEquals(0, nextIndex(0, 1))
        assertEquals(0, nextIndex(3, 4))
        assertEquals(2, nextIndex(1, 4))
    }
}
