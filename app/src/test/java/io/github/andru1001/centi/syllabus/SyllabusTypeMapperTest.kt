package io.github.andru1001.centi.syllabus

import io.github.andru1001.centi.data.EventType
import org.junit.Assert.assertEquals
import org.junit.Test

class SyllabusTypeMapperTest {
    @Test
    fun mapsTypes() {
        val expected = listOf(
            "Examen Escrito 1" to EventType.EE,
            "Práctica en laboratorio 1" to EventType.LB,
            "Práctica calificada 2" to EventType.PR,
            "Trabajo de investigación" to EventType.TI,
            "Proyecto final" to EventType.TI,
            "Informe de laboratorio" to EventType.LB,
            "Informe final" to EventType.IF,
            "Sustentación" to EventType.SU,
            "Exposición grupal" to EventType.SU,
            "Ejercicio Colaborativo" to EventType.EC,
            "Evaluación continua" to EventType.EC,
            "Participación" to EventType.PP,
            "Tarea 3" to EventType.TA,
            "Control de lectura" to EventType.PR,
        )
        for ((text, type) in expected) assertEquals(text, type, SyllabusTypeMapper.map(text))
    }
}
