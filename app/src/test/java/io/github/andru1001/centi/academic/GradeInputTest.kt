package io.github.andru1001.centi.academic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GradeInputTest {
    @Test fun comma() = assertEquals(14.5, GradeInput.parse("14,5")!!, 0.0)
    @Test fun max() = assertEquals(20.0, GradeInput.parse("20")!!, 0.0)
    @Test fun zero() = assertEquals(0.0, GradeInput.parse("0")!!, 0.0)
    @Test fun tooBig() = assertNull(GradeInput.parse("21"))
    @Test fun negative() = assertNull(GradeInput.parse("-1"))
    @Test fun text() = assertNull(GradeInput.parse("abc"))
    @Test fun empty() = assertNull(GradeInput.parse("  "))
    @Test fun rounds() = assertEquals(13.46, GradeInput.parse("13.456")!!, 0.0)
    @Test fun weightOk() {
        assertEquals(25.0, GradeInput.parseWeight("25")!!, 0.0)
        assertEquals(12.5, GradeInput.parseWeight("12,5")!!, 0.0)
    }
    @Test fun weightInvalid() {
        for (t in listOf("0", "101", "", "abc")) assertNull(GradeInput.parseWeight(t))
    }
}
