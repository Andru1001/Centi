package io.github.andru1001.centi.centi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CentiRigTest {
    private val parts = CentiRig.parts

    @Test fun counts() {
        assertEquals(29, parts.size)
        val segs = parts.filter { it.kind == PartKind.SEG }
        assertEquals((0..11).toList(), segs.map { it.seg }.sorted())
        val ants = parts.filter { it.kind == PartKind.ANTENNA }
        assertEquals(listOf(0, 1), ants.map { it.index }.sorted())
        assertTrue(ants.all { it.seg == 0 })
        assertEquals(15, parts.count { it.kind == PartKind.LEG })
        assertEquals(parts.size, parts.map { it.name }.toSet().size)
        assertTrue(parts.all { Regex("^centi_[a-z0-9_]+$").matches(it.name) })
    }

    @Test fun bounds() {
        for (p in parts) {
            assertTrue(p.name, p.left >= 0 && p.top >= 0 && p.left + p.width <= 520 && p.top + p.height <= 400)
            if (p.kind != PartKind.SEG) assertTrue(p.name, p.attachX != p.pivotX || p.attachY != p.pivotY)
        }
    }

    @Test fun pngsExist() {
        var dir = File("src/main/res/drawable-nodpi")
        if (!dir.exists()) dir = File("app/src/main/res/drawable-nodpi")
        for (p in parts) assertTrue(p.name, File(dir, p.name + ".png").exists())
    }
}
