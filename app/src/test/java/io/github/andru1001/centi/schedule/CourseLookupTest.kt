package io.github.andru1001.centi.schedule

import io.github.andru1001.centi.data.CourseRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CourseLookupTest {
    private fun ref(id: Long, name: String, sched: String = "") = CourseRef(id, name, scheduleName = sched)

    @Test fun syllabusFindsScheduleCourse() {
        val c = listOf(
            ref(1, "Tec. de materiales", "TEC. DE MATERIALES"),
            ref(2, "Program. digital"),
            ref(3, "Inst. en edificacion"),
        )
        assertEquals(1L, CourseLookup.forSyllabus("Tecnología de los materiales", "", c))
        assertEquals(2L, CourseLookup.forSyllabus("Programación digital", "", c))
        assertEquals(3L, CourseLookup.forSyllabus("Instalaciones en edificaciones", "", c))
    }

    @Test fun syllabusByCode() {
        val c = listOf(CourseRef(9, "Otro nombre", code = "123456"))
        assertEquals(9L, CourseLookup.forSyllabus("Lo que sea", "123456", c))
    }

    @Test fun differentCodeExcluded() {
        val c = listOf(CourseRef(1, "Tec. de materiales", code = "999"))
        assertNull(CourseLookup.forSyllabus("Tecnología de los materiales", "123", c))
    }

    @Test fun exactName() {
        assertEquals(4L, CourseLookup.forSyllabus("Cálculo II", "", listOf(ref(4, " cálculo ii "))))
    }

    @Test fun romanNumerals() {
        val c = listOf(ref(1, "Mec. de suelos II"))
        assertEquals(1L, CourseLookup.forSyllabus("Mecánica de suelos II", "", c))
        assertNull(CourseLookup.forSyllabus("Mecánica de suelos I", "", c))
    }

    @Test fun threshold() {
        assertNull(CourseLookup.forSyllabus("Física II", "", listOf(ref(1, "Física"))))
        assertEquals(1L, CourseLookup.forSyllabus("Dinámica estructural", "", listOf(ref(1, "Dinámica"))))
        assertEquals(
            1L,
            CourseLookup.forSyllabus("Fundamentos del Planeamiento Urbano y Regional", "", listOf(ref(1, "Fund. plan. urbano"))),
        )
    }

    @Test fun ambiguous() {
        val c = listOf(ref(1, "Tec. de materiales"), ref(2, "Tec. materiales"))
        assertNull(CourseLookup.forSyllabus("Tecnología de los materiales", "", c))
    }

    @Test fun blankOrEmpty() {
        assertNull(CourseLookup.forSyllabus("  ", "", listOf(ref(1, "Física"))))
        assertNull(CourseLookup.forSyllabus("Física", "", emptyList()))
    }

    @Test fun scheduleMatchesFullName() {
        val c = listOf(ref(1, "Tecnología de los materiales"))
        assertEquals(1L, CourseLookup.forSchedule("TEC. DE MATERIALES", c))
        assertEquals(1L, CourseLookup.forSchedule("TEC.DEMATERIALES", c))
    }

    @Test fun scheduleAlias() {
        val c = listOf(ref(5, "Lo que sea", "TEC.DE MATERIALES"))
        assertEquals(5L, CourseLookup.forSchedule("TEC. DE MATERIALES", c))
    }

    @Test fun scheduleEmptyKey() {
        assertNull(CourseLookup.forSchedule("··", listOf(ref(1, "Física"))))
    }
}
