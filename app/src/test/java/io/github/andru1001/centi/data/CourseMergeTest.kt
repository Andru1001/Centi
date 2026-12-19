package io.github.andru1001.centi.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CourseMergeTest {
    private val schedule = CourseRef(1, "Tec. de materiales", "Tec. de materiales", "", 3, "TEC. DE MATERIALES")
    private val syllabus = CourseRef(2, "Tecnología de los materiales", "Tec. materiales", "123456", 4, "")
    private val expected = MergedCourse("Tecnología de los materiales", "Tec. materiales", "123456", 4, "TEC. DE MATERIALES")

    @Test fun scheduleIntoSyllabus() = assertEquals(expected, CourseMerge.merge(schedule, syllabus))

    @Test fun symmetric() = assertEquals(expected, CourseMerge.merge(syllabus, schedule))

    @Test fun bothWithoutCode() {
        val a = CourseRef(1, "A", code = "", credits = 2)
        val b = CourseRef(2, "B", code = "", credits = 5)
        assertEquals(2, CourseMerge.merge(a, b).credits)
        assertEquals("", CourseMerge.merge(a, b).code)
    }

    @Test fun bothWithCode() {
        val a = CourseRef(1, "A", code = "1", credits = 2)
        val b = CourseRef(2, "B", code = "2", credits = 5)
        val m = CourseMerge.merge(a, b)
        assertEquals("1", m.code)
        assertEquals(2, m.credits)
    }

    @Test fun sameLengthKeepsKeepName() {
        val a = CourseRef(1, "Alfa", "AL")
        val b = CourseRef(2, "Beta", "BE")
        assertEquals("Alfa", CourseMerge.merge(a, b).name)
    }

    @Test fun blankShortName() {
        val a = CourseRef(1, "Física", "")
        val b = CourseRef(2, "Fís", "")
        assertEquals(CourseNames.shortName("Física"), CourseMerge.merge(a, b).shortName)
    }

    @Test fun shortNameAfterRename() {
        assertEquals(
            "Tec. materiales",
            CourseMerge.shortNameAfterRename("Tec. de materiales", "Tec. de materiales", "Tecnología de los materiales"),
        )
        assertEquals(
            "Materiales",
            CourseMerge.shortNameAfterRename("Tec. de materiales", "Materiales", "Tecnología de los materiales"),
        )
    }
}
