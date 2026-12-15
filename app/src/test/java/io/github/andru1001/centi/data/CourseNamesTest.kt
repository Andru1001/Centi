package io.github.andru1001.centi.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CourseNamesTest {
    @Test fun key_normalizes() = assertEquals("calculo ii", CourseNames.key("  Cálculo   II "))

    @Test fun prettify_shoutingBecomesSentence() =
        assertEquals("Mecánica de suelos II", CourseNames.prettify("MECÁNICA DE SUELOS II"))

    @Test fun prettify_keepsNormalText() = assertEquals("Cálculo II", CourseNames.prettify("  cálculo II "))

    @Test fun short_cases() {
        assertEquals("Tec. materiales", CourseNames.shortName("Tecnología de los materiales"))
        assertEquals("Planeamiento", CourseNames.shortName("Fundamentos del Planeamiento Urbano y Regional"))
        assertEquals("Mecánica de suelos", CourseNames.shortName("Mecánica de suelos"))
        assertEquals("Res. materiales", CourseNames.shortName("Resistencia de materiales"))
        assertEquals("Hidráulica", CourseNames.shortName("Hidráulica"))
        assertEquals("Concreto armado I", CourseNames.shortName("Concreto armado I"))
        assertEquals("Aná. estructural II", CourseNames.shortName("Análisis estructural II"))
    }

    @Test fun nextColor_firstFree() {
        assertEquals(0, CourseNames.nextColor(emptySet()))
        assertEquals(2, CourseNames.nextColor(setOf(0, 1, 3)))
        assertEquals(0, CourseNames.nextColor((0..7).toSet() - 0 + 7))
    }

    @Test fun nextColor_allUsed_rotates() = assertEquals(0, CourseNames.nextColor((0..7).toSet()))
}
