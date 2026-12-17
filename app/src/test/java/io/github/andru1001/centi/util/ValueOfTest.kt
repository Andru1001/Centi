package io.github.andru1001.centi.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValueOfTest {
    @Test fun totals() {
        for (raw in listOf("", "de la nota", "nota", "De la nota total", "de la nota.", "calificación")) {
            assertEquals(raw, "de la nota total", ValueOf.normalize(raw))
        }
    }

    @Test fun prefixed() {
        assertEquals("de la nota de EVC", ValueOf.normalize("nota de EVC"))
        assertEquals("de la nota EVC", ValueOf.normalize("la nota EVC"))
        assertEquals("de la nota EVC", ValueOf.normalize("de la nota EVC"))
        assertEquals("de la calificación de prácticas", ValueOf.normalize("Calificación de prácticas"))
    }

    @Test fun custom() {
        assertEquals("del promedio de prácticas", ValueOf.normalize("  del promedio de prácticas "))
    }

    @Test fun isTotal() {
        assertTrue(ValueOf.isTotal("nota"))
        assertFalse(ValueOf.isTotal("de la nota EVC"))
    }
}
