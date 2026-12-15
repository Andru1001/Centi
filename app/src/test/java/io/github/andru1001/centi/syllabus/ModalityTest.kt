package io.github.andru1001.centi.syllabus

import org.junit.Assert.assertEquals
import org.junit.Test

class ModalityTest {
    @Test fun single() = assertEquals("grupal", Modality.label("100% Grupal"))
    @Test fun mixed() = assertEquals("60% grupal, 40% individual", Modality.label("60% grupal 40% individual"))
    @Test fun wordOnly() = assertEquals("individual", Modality.label("Individual"))
    @Test fun empty() = assertEquals("", Modality.label(""))
}
