package io.github.andru1001.centi.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleParserTest {
    private fun ok(r: ScheduleParseResult): List<ParsedBlock> {
        assertTrue("esperaba Ok y fue $r", r is ScheduleParseResult.Ok)
        return (r as ScheduleParseResult.Ok).blocks
    }

    @Test fun s1_exact() = assertEquals(ScheduleFixtures.S1_EXPECTED, ok(ScheduleParser.parse(ScheduleFixtures.s1())))

    @Test fun s2_ocrVariant() {
        val got = ok(ScheduleParser.parse(ScheduleFixtures.s2()))
        val exp = ScheduleFixtures.S1_EXPECTED
        assertEquals(exp.size, got.size)
        for ((g, e) in got.zip(exp)) {
            assertEquals(e.dayOfWeek, g.dayOfWeek)
            assertEquals(e.start, g.start)
            assertEquals(e.end, g.end)
            assertEquals(CourseMatcher.key(e.rawName), CourseMatcher.key(g.rawName))
            val room = when {
                e.room.startsWith("O2") -> "02" + e.room.substring(2)
                e.room.startsWith("I2") -> "12" + e.room.substring(2)
                else -> e.room
            }
            assertEquals(room, g.room)
            assertFalse(g.timeEstimated)
        }
    }

    @Test fun s3_headerWithoutWednesdayAndSaturday() =
        assertEquals(ScheduleFixtures.S1_EXPECTED, ok(ScheduleParser.parse(ScheduleFixtures.s3())))

    @Test fun s4_footerIgnored() {
        val got = ok(ScheduleParser.parse(ScheduleFixtures.s4()))
        assertEquals(ScheduleFixtures.S1_EXPECTED, got)
        assertTrue(got.none { it.rawName.contains("APELLIDO") || it.room.contains("APELLIDO") })
    }

    @Test fun s5_missingTimeLineIsEstimated() {
        val got = ok(ScheduleParser.parse(ScheduleFixtures.s5()))
        assertEquals(12, got.size)
        val sat = got.single { it.dayOfWeek == 6 }
        assertTrue(sat.timeEstimated)
        assertEquals(11 * 60, sat.start)
        assertEquals(13 * 60, sat.end)
        assertEquals("O2-701", sat.room)
        assertEquals(11, got.count { !it.timeEstimated })
    }

    @Test fun s6_scaledAndNoisy() {
        for (seed in 1L..20L) {
            val got = ok(ScheduleParser.parse(ScheduleFixtures.s6(seed)))
            assertEquals("seed $seed", ScheduleFixtures.S1_EXPECTED, got)
        }
    }

    @Test fun s7_noHeader() = assertEquals(ScheduleParseResult.NoHeader, ScheduleParser.parse(ScheduleFixtures.s7()))

    @Test fun empty_noHeader() = assertEquals(ScheduleParseResult.NoHeader, ScheduleParser.parse(emptyList()))

    @Test fun headerOnly_noBlocks() {
        val r = ScheduleParser.parse(ScheduleFixtures.build(emptyList()))
        assertEquals(ScheduleParseResult.NoBlocks, r)
    }

    @Test fun s8_twoLineName() {
        val got = ok(ScheduleParser.parse(ScheduleFixtures.s8()))
        val b = got.single { it.dayOfWeek == 1 && it.start == 20 * 60 }
        assertEquals("COS. Y PRESUPUESTOS", b.rawName)
        assertEquals(22 * 60, b.end)
        assertEquals("O2-504", b.room)
        assertEquals(12, got.size)
    }

    @Test fun groups_s1() {
        val groups = groupBlocks(ok(ScheduleParser.parse(ScheduleFixtures.s1())))
        assertEquals(6, groups.size)
        assertTrue(groups.all { it.blocks.size == 2 })
        assertEquals("METODNUMERICOS", groups[0].key)
    }

    @Test fun groups_mergeSpellingVariants() {
        val a = ParsedBlock(1, "MEC.DE SUELOS II", 420, 540, "", false)
        val b = ParsedBlock(2, "MEC.DESUELOSII", 420, 540, "", false)
        val g = groupBlocks(listOf(a, b)).single()
        assertEquals("MECDESUELOSII", g.key)
        assertEquals("MEC.DE SUELOS II", g.rawName)
    }

    @Test fun groups_withoutName() {
        val g = groupBlocks(listOf(ParsedBlock(1, "", 420, 540, "O2-504", false))).single()
        assertEquals("", g.key)
    }

    @Test fun formats() {
        assertEquals("Mar 7:00–10:00 · O2-504", ScheduleFormats.session(2, 420, 600, "O2-504"))
        assertEquals("Sáb 11:00–14:00", ScheduleFormats.session(6, 660, 840, ""))
        assertEquals("Virtual 59", ScheduleFormats.prettyRoom("VIRTUAL 59"))
        assertEquals("Virtual 59", ScheduleFormats.prettyRoom("virtual59"))
        assertEquals("O2-504", ScheduleFormats.prettyRoom("o2-504"))
    }
}
