package io.github.andru1001.centi.syllabus

import io.github.andru1001.centi.academic.CycleMath
import io.github.andru1001.centi.data.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Random
import kotlin.math.abs

class SyllabusParserTest {
    private val start = 20689L

    private data class Exp(val number: Int, val week: Int, val type: String, val weight: Double, val grading: String,
                           val event: EventType, val modality: String)

    private fun load(code: String): List<PdfToken> {
        val text = javaClass.getResourceAsStream("/syllabus/$code.txt")!!.bufferedReader(Charsets.UTF_8).readText()
        return text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.map {
            val p = it.split(Regex("\\s+"), limit = 6)
            PdfToken(p[0].toInt(), p[1].toFloat(), p[2].toFloat(), p[3].toFloat(), p[4].toFloat(), p[5])
        }
    }

    private val exp090 = listOf(
        Exp(1, 3, "Práctica en laboratorio 1", 5.0, "100% Grupal", EventType.LB, "grupal"),
        Exp(2, 6, "Examen Escrito 1", 20.0, "100% Individual", EventType.EE, "individual"),
        Exp(3, 9, "Práctica en laboratorio 2", 5.0, "100% Grupal", EventType.LB, "grupal"),
        Exp(4, 11, "Examen Escrito 2", 20.0, "100% Individual", EventType.EE, "individual"),
        Exp(5, 13, "Trabajo de investigación", 20.0, "100% Grupal", EventType.TI, "grupal"),
        Exp(6, 15, "Examen Escrito 3", 30.0, "100% Individual", EventType.EE, "individual"),
    )
    private val exp059 = listOf(
        Exp(1, 5, "Sustentación", 25.0, "100% individual", EventType.SU, "individual"),
        Exp(2, 11, "Trabajo de Investigación", 25.0, "60% grupal 40% individual", EventType.TI, "60% grupal, 40% individual"),
        Exp(3, 14, "Ejercicio Colaborativo", 25.0, "60% grupal 40% individual", EventType.EC, "60% grupal, 40% individual"),
        Exp(4, 16, "Participación", 25.0, "100% individual", EventType.PP, "individual"),
    )

    private fun check(p: ParsedSyllabus, exp: List<Exp>, withNumber: Boolean = true) {
        assertEquals(exp.size, p.rows.size)
        exp.zip(p.rows).forEach { (e, r) ->
            assertEquals(if (withNumber) e.number else null, r.number)
            assertEquals(e.week, r.week)
            assertEquals(e.type, r.typeText)
            assertEquals(e.weight, r.weightPercent, 0.0)
            assertEquals(e.grading, r.grading)
            assertEquals(e.event, SyllabusTypeMapper.map(r.typeText))
            assertEquals(e.modality, Modality.label(r.grading))
        }
    }

    @Test
    fun syllabus710090() {
        val p = SyllabusParser.parse(load("710090"))
        assertEquals("Tecnología de los materiales", p.courseName)
        assertEquals("710090", p.code)
        assertEquals(3, p.credits)
        assertEquals(100.0, p.weightSum, 0.0)
        check(p, exp090)
        val dates = p.rows.map { CycleMath.fridayOfWeek(start, it.week!!) }
        assertEquals(
            listOf("2026-09-11", "2026-10-02", "2026-10-23", "2026-11-06", "2026-11-20", "2026-12-04").map(LocalDate::parse),
            dates,
        )
    }

    @Test
    fun syllabus710059() {
        val p = SyllabusParser.parse(load("710059"))
        assertEquals("Fundamentos del Planeamiento Urbano y Regional", p.courseName)
        assertEquals("710059", p.code)
        assertEquals(3, p.credits)
        assertEquals(100.0, p.weightSum, 0.0)
        check(p, exp059)
        val dates = p.rows.map { CycleMath.fridayOfWeek(start, it.week!!) }
        assertEquals(listOf("2026-09-25", "2026-11-06", "2026-11-27", "2026-12-11").map(LocalDate::parse), dates)
    }

    @Test
    fun repeatedHeader() {
        val base = load("710059")
        val hdr = base.filter { it.page == 3 && abs(it.y - 717.84f) <= 13.5f }
        val moved = base.map { if (it.page == 4) it.copy(y = it.y + 40f) else it } +
            hdr.map { it.copy(page = 4, y = it.y - 717.84f + 50f) }
        check(SyllabusParser.parse(moved), exp059)
    }

    @Test
    fun withoutNumberColumn() {
        val base = load("710059")
        val noNum = base.filter { !(it.x < 90f && ((it.page == 3 && it.y > 700f) || (it.page == 4 && it.y < 150f))) }
        check(SyllabusParser.parse(noNum), exp059, withNumber = false)
    }

    @Test
    fun withoutTable() {
        val p = SyllabusParser.parse(load("710059").filter { it.page == 1 })
        assertTrue(p.rows.isEmpty())
        assertEquals("Fundamentos del Planeamiento Urbano y Regional", p.courseName)
        assertEquals("710059", p.code)
        assertEquals(3, p.credits)
    }

    @Test
    fun ocrNoise() {
        for ((code, exp) in listOf("710090" to exp090, "710059" to exp059)) {
            val clean = load(code)
            val ref = SyllabusParser.parse(clean)
            for (seed in 1..50) {
                val r = Random(seed.toLong())
                val noisy = clean.map { t ->
                    val r1 = r.nextFloat()
                    val r2 = r.nextFloat()
                    val h = t.h * 1.15f * 3.27f
                    PdfToken(t.page, t.x * 3.27f + (r1 - 0.5f) * 0.15f * h, t.y * 3.27f + (r2 - 0.5f) * 0.15f * h, t.w * 3.27f, h, t.text)
                }
                val p = SyllabusParser.parse(noisy)
                assertEquals("$code seed $seed", ref, p)
                check(p, exp)
            }
        }
    }

    private fun creditsOf(value: String): Int? {
        val toks = mutableListOf(PdfToken(1, 50f, 100f, 40f, 9f, "Créditos"))
        var x = 200f
        for (w in value.split(" ").filter { it.isNotEmpty() }) {
            toks += PdfToken(1, x, 100f, 30f, 9f, w); x += 35f
        }
        if (value.isEmpty()) toks += PdfToken(1, 50f, 130f, 40f, 9f, "Otro")
        return SyllabusParser.parse(toks).credits
    }

    @Test
    fun credits() {
        assertEquals(3, creditsOf("Tres (3)"))
        assertEquals(4, creditsOf("4"))
        assertEquals(4, creditsOf("Cuatro"))
        assertNull(creditsOf(""))
    }
}
