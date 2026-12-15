package io.github.andru1001.centi.schedule

import io.github.andru1001.centi.syllabus.PdfToken
import java.util.Random

/** Capturas sintéticas (2340×1080) con el formato de la app de la U. No contienen datos reales. */
object ScheduleFixtures {
    class Spec(val day: Int, val h0: Int, val lines: List<String>)

    val DAY_NAMES = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado")

    val S1_SPECS = listOf(
        Spec(2, 7, listOf("MEC.DE SUELOS II", "O2-504", "7:00 – 10:00 AM")),
        Spec(3, 7, listOf("MEC.DE SUELOS II", "7–9 AM · O2-504")),
        Spec(3, 9, listOf("TEC. DE MATERIALES", "9–11 AM · O2-203")),
        Spec(4, 9, listOf("TEC. DE MATERIALES", "9–11 AM · VIRTUAL 59")),
        Spec(1, 11, listOf("MÉTOD.NUMÉRICOS", "11 AM–1 PM · O2-603")),
        Spec(2, 11, listOf("MÉTOD.NUMÉRICOS", "11 AM–1 PM · I2-104")),
        Spec(6, 11, listOf("DINÁMICA", "O2-701", "11:00 AM – 2:00 PM")),
        Spec(4, 14, listOf("FUND. PLAN. URBANO", "2–4 PM · VIRTUAL 54")),
        Spec(3, 17, listOf("FUND. PLAN. URBANO", "5–7 PM · O2-802")),
        Spec(1, 20, listOf("COS. Y PRESUPUESTOS", "8–10 PM · O2-504")),
        Spec(3, 20, listOf("COS. Y PRESUPUESTOS", "8–10 PM · O2-504")),
        Spec(4, 20, listOf("DINÁMICA", "8–10 PM · VIRTUAL 61")),
    )

    /** (día, nombre, inicio, fin, aula) esperado de S1, ordenado por día e inicio. */
    val S1_EXPECTED: List<ParsedBlock> = listOf(
        ParsedBlock(1, "MÉTOD.NUMÉRICOS", 11 * 60, 13 * 60, "O2-603", false),
        ParsedBlock(1, "COS. Y PRESUPUESTOS", 20 * 60, 22 * 60, "O2-504", false),
        ParsedBlock(2, "MEC.DE SUELOS II", 7 * 60, 10 * 60, "O2-504", false),
        ParsedBlock(2, "MÉTOD.NUMÉRICOS", 11 * 60, 13 * 60, "I2-104", false),
        ParsedBlock(3, "MEC.DE SUELOS II", 7 * 60, 9 * 60, "O2-504", false),
        ParsedBlock(3, "TEC. DE MATERIALES", 9 * 60, 11 * 60, "O2-203", false),
        ParsedBlock(3, "FUND. PLAN. URBANO", 17 * 60, 19 * 60, "O2-802", false),
        ParsedBlock(3, "COS. Y PRESUPUESTOS", 20 * 60, 22 * 60, "O2-504", false),
        ParsedBlock(4, "TEC. DE MATERIALES", 9 * 60, 11 * 60, "VIRTUAL 59", false),
        ParsedBlock(4, "FUND. PLAN. URBANO", 14 * 60, 16 * 60, "VIRTUAL 54", false),
        ParsedBlock(4, "DINÁMICA", 20 * 60, 22 * 60, "VIRTUAL 61", false),
        ParsedBlock(6, "DINÁMICA", 11 * 60, 14 * 60, "O2-701", false),
    )

    private fun cx(d: Int) = 416f + 349f * (d - 1)

    private fun header(names: List<String>): List<PdfToken> = names.mapIndexedNotNull { i, n ->
        if (n.isEmpty()) null else {
            val w = 20f * n.length
            PdfToken(1, cx(i + 1) - w / 2, 55f, w, 33f, n)
        }
    }

    private fun axis(): List<PdfToken> = (7..24).flatMap { h ->
        val y = 105f + 52.6f * (h - 7)
        val num = if (h % 12 == 0) 12 else h % 12
        listOf(
            PdfToken(1, 134f, y, 17.5f, 28f, num.toString()),
            PdfToken(1, 166f, y, 35f, 28f, if (h in 12..23) "PM" else "AM"),
        )
    }

    private fun block(s: Spec): List<PdfToken> {
        val out = mutableListOf<PdfToken>()
        val x0 = cx(s.day) - 156f
        s.lines.forEachIndexed { i, line ->
            val y = 115f + 52.6f * (s.h0 - 7) + 27f * i
            val h = if (i == 0) 28f else 24f
            var x = x0
            for (w in line.split(" ").filter { it.isNotEmpty() }) {
                val width = 13.5f * w.length
                out += PdfToken(1, x, y, width, h, w)
                x += width + 10f
            }
        }
        return out
    }

    fun footer(): List<PdfToken> = listOf(
        PdfToken(1, 135f, 1075f, 200f, 30f, "00000000"),
        PdfToken(1, 946f, 1075f, 160f, 30f, "APELLIDO"),
        PdfToken(1, 1100f, 1075f, 120f, 30f, "NOMBRE"),
        PdfToken(1, 2204f, 1075f, 90f, 30f, "2026-2"),
    )

    fun build(specs: List<Spec>, headerNames: List<String> = DAY_NAMES, withFooter: Boolean = false): List<PdfToken> =
        header(headerNames) + axis() + specs.flatMap { block(it) } + (if (withFooter) footer() else emptyList())

    fun s1(): List<PdfToken> = build(S1_SPECS)

    /** Como lo lee un OCR: sin espacios ni tildes en los nombres, separadores variables, O2→02, I2→12. */
    fun s2(): List<PdfToken> {
        val names = mapOf(
            "MEC.DE SUELOS II" to "MEC.DESUELOSII", "TEC. DE MATERIALES" to "TEC.DEMATERIALES",
            "MÉTOD.NUMÉRICOS" to "METOD.NUMERICOS", "COS. Y PRESUPUESTOS" to "COS.YPRESUPUESTOS",
            "FUND. PLAN. URBANO" to "FUND.PLAN.URBANO", "DINÁMICA" to "DINAMICA",
        )
        val seps = listOf("·", ".", ":")
        val specs = S1_SPECS.mapIndexed { idx, s ->
            val lines = s.lines.mapIndexed { i, l ->
                when {
                    i == 0 -> names.getValue(l)
                    l.contains(" · ") -> {
                        val (t, r) = l.split(" · ")
                        t.replace("–", "-").replace(" ", "") + seps[idx % 3] + ocrRoom(r)
                    }
                    l.contains("AM") || l.contains("PM") -> l.replace("–", "-")
                    else -> ocrRoom(l)
                }
            }
            Spec(s.day, s.h0, lines)
        }
        return build(specs, listOf("Lunes", "Martes", "Miercoles", "Jueves", "Viernes", "Sabado"))
    }

    private fun ocrRoom(r: String) = when {
        r.startsWith("O2") -> "02" + r.substring(2)
        r.startsWith("I2") -> "12" + r.substring(2)
        else -> r
    }

    fun s3(): List<PdfToken> = build(S1_SPECS, listOf("Lunes", "Martes", "", "Jueves", "Viernes", ""))
    fun s4(): List<PdfToken> = build(S1_SPECS, withFooter = true)
    fun s5(): List<PdfToken> = build(
        S1_SPECS.map { if (it.day == 6) Spec(6, 11, listOf("DINÁMICA", "O2-701")) else it },
    )

    fun s6(seed: Long): List<PdfToken> {
        val r = Random(seed)
        return s1().map { t ->
            val nx = ((r.nextFloat() - 0.5f) * 0.2f * t.h)
            val ny = ((r.nextFloat() - 0.5f) * 0.2f * t.h)
            PdfToken(t.page, t.x * 0.5f + nx, t.y * 0.5f + ny, t.w * 0.5f, t.h * 0.5f, t.text)
        }
    }

    fun s7(): List<PdfToken> = s1().filter { it.y > 80f }

    fun s8(): List<PdfToken> = build(
        S1_SPECS.map {
            if (it.day == 1 && it.h0 == 20) Spec(1, 20, listOf("COS. Y", "PRESUPUESTOS", "8–10 PM ·", "O2-504")) else it
        },
    )
}
