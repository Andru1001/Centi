package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.PartsMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PartsMessagesTest {
    private fun s(mode: PartsMode, vararg p: PartInput) = PartsMessages.summary(PartsMath.result(mode, p.toList()))

    @Test fun mockupPercent() {
        val r = s(
            PartsMode.PERCENT,
            PartInput("Informe", 40.0, 15.0), PartInput("Avance", 20.0, 17.0), PartInput("Exposición", 40.0, null),
        )
        assertEquals("Nota del trabajo hasta ahora: 15,7", r.line)
        assertEquals("15,7", r.bold)
        assertEquals("60 % de las partes con nota · falta Exposición (40 %)", r.detail)
        assertNull(r.warning)
    }

    @Test fun mockupPoints() {
        val r = s(PartsMode.POINTS, PartInput("Póster", 8.0, 7.0), PartInput("Exposición", 12.0, 10.5))
        assertEquals("Nota del trabajo: 17,5 / 20", r.line)
        assertEquals("17,5", r.bold)
        assertEquals("Póster 7/8 · Exposición 10,5/12", r.detail)
    }

    @Test fun pointsPartial() {
        val r = s(PartsMode.POINTS, PartInput("Póster", 8.0, 7.0), PartInput("Exposición", 12.0, null))
        assertEquals("Nota del trabajo hasta ahora: 17,5 / 20", r.line)
        assertEquals("Póster 7/8 · Exposición –/12", r.detail)
    }

    @Test fun percentComplete() {
        val r = s(PartsMode.PERCENT, PartInput("A", 50.0, 14.0), PartInput("B", 50.0, 16.0))
        assertEquals("Nota del trabajo: 15", r.line)
        assertEquals("Todas las partes tienen nota", r.detail)
    }

    @Test fun percentNoScores() {
        val r = s(PartsMode.PERCENT, PartInput("Informe", 60.0, null), PartInput("Exposición", 40.0, null))
        assertEquals("Nota del trabajo: sin notas todavía", r.line)
        assertNull(r.bold)
        assertEquals("Faltan Informe (60 %) y Exposición (40 %)", r.detail)
    }

    @Test fun threePending() {
        val r = s(
            PartsMode.PERCENT,
            PartInput("Resumen", 10.0, 15.0), PartInput("Informe", 30.0, null),
            PartInput("Avance", 20.0, null), PartInput("Exposición", 40.0, null),
        )
        assertEquals(
            "10 % de las partes con nota · faltan Informe (30 %), Avance (20 %) y Exposición (40 %)",
            r.detail,
        )
        assertEquals("Nota del trabajo hasta ahora: 15", r.line)
    }

    @Test fun warnings() {
        assertEquals(
            "Los porcentajes suman 90 % (deberían sumar 100 %)",
            PartsMessages.warning(PartsMode.PERCENT, 90.0, 2),
        )
        assertEquals(
            "Los puntos máximos suman 18 (deberían sumar 20)",
            PartsMessages.warning(PartsMode.POINTS, 18.0, 2),
        )
        assertNull(PartsMessages.warning(PartsMode.PERCENT, 100.0, 2))
        assertNull(PartsMessages.warning(PartsMode.POINTS, 20.0, 2))
        val r = s(PartsMode.PERCENT, PartInput("A", 40.0, null), PartInput("B", 50.0, null))
        assertEquals("Los porcentajes suman 90 % (deberían sumar 100 %)", r.warning)
    }

    @Test fun empty() {
        assertEquals("Añade las partes del trabajo", s(PartsMode.PERCENT).line)
    }
}
