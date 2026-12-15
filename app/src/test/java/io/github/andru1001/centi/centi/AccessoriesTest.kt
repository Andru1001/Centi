package io.github.andru1001.centi.centi

import org.junit.Assert.assertEquals
import org.junit.Test

class AccessoriesTest {
    @Test
    fun milestones() {
        assertEquals(Accessories(Hat.NONE, false), accessoriesFor(0))
        assertEquals(Accessories(Hat.NONE, false), accessoriesFor(24))
        assertEquals(Accessories(Hat.CAP, false), accessoriesFor(25))
        assertEquals(Accessories(Hat.CAP, false), accessoriesFor(49))
        assertEquals(Accessories(Hat.HARD_HAT, false), accessoriesFor(50))
        assertEquals(Accessories(Hat.HARD_HAT, false), accessoriesFor(74))
        assertEquals(Accessories(Hat.HARD_HAT, true), accessoriesFor(75))
        assertEquals(Accessories(Hat.HARD_HAT, true), accessoriesFor(99))
        assertEquals(Accessories(Hat.MORTARBOARD, true), accessoriesFor(100))
        assertEquals(Accessories(Hat.MORTARBOARD, true), accessoriesFor(140))
    }
}
