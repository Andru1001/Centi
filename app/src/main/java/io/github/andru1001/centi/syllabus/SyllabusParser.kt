package io.github.andru1001.centi.syllabus

import io.github.andru1001.centi.data.CourseNames
import java.text.Normalizer
import kotlin.math.abs

/** minúsculas, sin marcas diacríticas y sin ":" al final. */
private fun norm(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").trimEnd(':')

private enum class Col { NUM, WEEK, TYPE, WEIGHT, GRADING, OTHER }
private data class Column(val kind: Col, val left: Float, val right: Float)
private data class Anchor(val page: Int, val y: Float, val num: Int?, val weight: Double)
data class SyllabusRow(val number: Int?, val week: Int?, val typeText: String, val weightPercent: Double, val grading: String)
data class ParsedSyllabus(val courseName: String?, val code: String?, val credits: Int?, val rows: List<SyllabusRow>) {
    val weightSum: Double get() = rows.sumOf { it.weightPercent }
}


object SyllabusParser {
    private val NUM_RE = Regex("^(n\\.?\\s?[ºo°]\\.?|nro\\.?|no\\.|#)$")
    private val PCT_RE = Regex("^(\\d{1,3}(?:[.,]\\d+)?)\\s*%$")
    private val ROMAN_HEAD = Regex("^[ivxl]+\\.$")
    private val NUMBER_WORDS = mapOf("uno" to 1, "un" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4, "cinco" to 5, "seis" to 6, "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10)

    private fun lines(tokens: List<PdfToken>, tol: Float): List<List<PdfToken>> {
        val out = mutableListOf<MutableList<PdfToken>>()
        for (t in tokens.sortedWith(compareBy({ it.page }, { it.y }, { it.x }))) {
            val last = out.lastOrNull()
            if (last != null && last[0].page == t.page && abs(last[0].y - t.y) <= tol) last += t else out += mutableListOf(t)
        }
        return out.map { l -> l.sortedBy { it.x } }
    }

    fun parse(tokens: List<PdfToken>): ParsedSyllabus {
        if (tokens.isEmpty()) return ParsedSyllabus(null, null, null, emptyList())
        val u = tokens.map { it.h }.sorted()[tokens.size / 2].coerceAtLeast(1f)
        val ls = lines(tokens, 0.3f * u)
        fun valueOf(label: String): String? {
            val i = ls.indexOfFirst { l -> l.size >= 2 && norm(l[0].text) == label && l[1].x - l[0].right > 2 * u }
            if (i < 0) return null
            val valueX = ls[i][1].x
            val parts = mutableListOf(ls[i].drop(1).joinToString(" ") { it.text })
            var j = i + 1
            while (j < ls.size && ls[j][0].page == ls[i][0].page && abs(ls[j][0].x - valueX) <= u && ls[j][0].y - ls[j - 1][0].y <= 2 * u) {
                parts += ls[j].joinToString(" ") { it.text }; j++
            }
            return parts.joinToString(" ").trim()
        }
        val name = (valueOf("asignatura") ?: valueOf("curso"))?.let { CourseNames.prettify(it) }?.ifBlank { null }
        val code = valueOf("codigo")?.let { Regex("\\d{4,8}").find(it)?.value }
        val credits = valueOf("creditos")?.let { v ->
            Regex("\\((\\d{1,2})\\)").find(v)?.groupValues?.get(1)?.toInt()
                ?: Regex("^\\s*(\\d{1,2})\\b").find(v)?.groupValues?.get(1)?.toInt()
                ?: NUMBER_WORDS[norm(v).split(Regex("\\W+")).firstOrNull { it.isNotEmpty() }]
        }
        return ParsedSyllabus(name, code, credits, parseTable(tokens, ls, u))
    }

    private fun classify(t: PdfToken): Col? {
        val n = norm(t.text).trim(':')
        return when {
            NUM_RE.matches(n) -> Col.NUM
            n == "semana" || n == "sem." -> Col.WEEK
            n == "peso" || n == "ponderacion" || n == "porcentaje" -> Col.WEIGHT
            n == "calificacion" || n == "modalidad" -> Col.GRADING
            else -> null
        }
    }

    private fun parseTable(tokens: List<PdfToken>, ls: List<List<PdfToken>>, u: Float): List<SyllabusRow> {
        val headerTok = tokens.sortedWith(compareBy({ it.page }, { it.y })).firstOrNull { t ->
            classify(t) == Col.WEIGHT && tokens.filter { it.page == t.page && abs(it.y - t.y) <= 0.5f * u }.mapNotNull { classify(it) }.toSet().size >= 3
        } ?: return emptyList()
        val hp = headerTok.page; val hy = headerTok.y
        val band = tokens.filter { it.page == hp && abs(it.y - hy) <= 1.5f * u }
        val cols = mutableListOf<Column>()
        val rest = mutableListOf<PdfToken>()
        for (t in band) { val k = classify(t); if (k != null) cols += Column(k, t.x, t.right) else rest += t }
        // agrupa el resto por solape horizontal (tolerancia 0.5u)
        val groups = mutableListOf<MutableList<PdfToken>>()
        for (t in rest.sortedBy { it.x }) {
            val g = groups.firstOrNull { gr -> gr.any { o -> t.x <= o.right + 0.5f * u && o.x <= t.right + 0.5f * u } }
            if (g != null) g += t else groups += mutableListOf(t)
        }
        for (g in groups) {
            val isType = g.any { norm(it.text) in setOf("tipo", "evaluacion", "evaluaciones", "instrumento", "actividad") }
            cols += Column(if (isType) Col.TYPE else Col.OTHER, g.minOf { it.x }, g.maxOf { it.right })
        }
        cols.sortBy { it.left }
        val bounds = (0 until cols.size - 1).map { (cols[it].right + cols[it + 1].left) / 2 }
        fun colOf(t: PdfToken): Col { val c = t.cx; val i = bounds.indexOfFirst { c < it }; return cols[if (i < 0) cols.size - 1 else i].kind }
        val tableLeft = cols.first().left - u; val tableRight = cols.last().right + u
        // tokens del cuerpo: después de la cabecera, hasta un título de sección
        val body = mutableListOf<PdfToken>()
        val after = ls.filter { (it[0].page == hp && it[0].y > hy + 1.5f * u) || (it[0].page in hp + 1..hp + 2) }
        val repeatedHeaders = tokens.filter { t -> t.page > hp && classify(t) == Col.WEIGHT &&
            tokens.filter { it.page == t.page && abs(it.y - t.y) <= 0.5f * u }.mapNotNull { classify(it) }.toSet().size >= 3 }
        for (l in after) {
            val first = norm(l[0].text)
            if (ROMAN_HEAD.matches(first) || first.startsWith("referencias") || first.startsWith("bibliografia")) break
            body += l.filter { t -> t.cx in tableLeft..tableRight && repeatedHeaders.none { it.page == t.page && abs(it.y - t.y) <= 1.5f * u } }
        }
        val barriers = repeatedHeaders
        val anchors = mutableListOf<Anchor>()
        val hasNumCol = cols.any { it.kind == Col.NUM }
        val weightToks = body.filter { colOf(it) == Col.WEIGHT }
        val used = mutableSetOf<PdfToken>()
        for (wt in weightToks.sortedWith(compareBy({ it.page }, { it.y }))) {
            if (wt in used) continue
            val same = weightToks.filter { it.page == wt.page && abs(it.y - wt.y) <= 0.35f * u }.sortedBy { it.x }
            val w = same.joinToString("") { it.text }
            if (!PCT_RE.matches(w)) continue
            val numTok = body.filter { it.page == wt.page && colOf(it) == Col.NUM && abs(it.y - wt.y) <= 0.35f * u && Regex("^\\d{1,2}$").matches(it.text) }
                .minByOrNull { abs(it.y - wt.y) }
            if (hasNumCol && numTok == null) continue
            used += same
            anchors += Anchor(wt.page, same.map { it.y }.average().toFloat(), numTok?.text?.toInt(), PCT_RE.find(w)!!.groupValues[1].replace(',', '.').toDouble())
        }
        if (anchors.isEmpty()) return emptyList()
        val tol = 0.5f * u
        val tops = FloatArray(anchors.size); val bottoms = FloatArray(anchors.size)
        for (i in anchors.indices) {
            val a = anchors[i]
            val prevSame = i > 0 && anchors[i - 1].page == a.page
            val nextSame = i < anchors.size - 1 && anchors[i + 1].page == a.page
            if (prevSame) tops[i] = (anchors[i - 1].y + a.y) / 2
            if (nextSame) bottoms[i] = (anchors[i + 1].y + a.y) / 2
            val pageTok = body.filter { it.page == a.page }
            if (!nextSame) {
                // extensión simétrica hacia abajo a partir de lo que hay arriba
                val upper = if (prevSame) tops[i] else Float.NEGATIVE_INFINITY
                val dUp = pageTok.filter { it.y < a.y && it.y > upper }.maxOfOrNull { a.y - it.y } ?: 0f
                bottoms[i] = a.y + if (prevSame) dUp + tol else chainDown(pageTok, a.y, 2 * u) - a.y + tol
            }
            if (!prevSame) {
                val dDown = pageTok.filter { it.y > a.y && it.y <= bottoms[i] }.maxOfOrNull { it.y - a.y } ?: 0f
                tops[i] = a.y - dDown - tol
            }
        }
        val cells = anchors.indices.map { i -> body.filter { it.page == anchors[i].page && it.y >= tops[i] && it.y < bottoms[i] }.toMutableList() }
        // continuaciones: tokens de una página por encima de su primera fila -> última fila de la página anterior
        for (i in anchors.indices) {
            if (i == 0 || anchors[i - 1].page == anchors[i].page) continue
            val pageTok = body.filter { it.page == anchors[i].page && it.y < tops[i] }.sortedByDescending { it.y }
            var lastY = cells[i].minOfOrNull { it.y } ?: anchors[i].y
            for (t in pageTok) {
                if (barriers.any { it.page == t.page && it.y > t.y }) break
                if (lastY - t.y <= 2 * u) { cells[i - 1] += t; lastY = t.y } else break
            }
        }
        return anchors.indices.map { i ->
            fun text(c: Col) = lines(cells[i].filter { colOf(it) == c }, 0.5f * u).joinToString(" ") { l -> l.joinToString(" ") { it.text } }.trim()
            SyllabusRow(
                number = anchors[i].num,
                week = Regex("\\d{1,2}").find(text(Col.WEEK))?.value?.toInt(),
                typeText = text(Col.TYPE),
                weightPercent = anchors[i].weight,
                grading = text(Col.GRADING),
            )
        }
    }

    private fun chainDown(pageTok: List<PdfToken>, from: Float, maxGap: Float): Float {
        var last = from
        for (t in pageTok.filter { it.y > from }.sortedBy { it.y }) { if (t.y - last <= maxGap) last = t.y else break }
        return last
    }
}

