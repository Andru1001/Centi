package io.github.andru1001.centi.schedule

import io.github.andru1001.centi.syllabus.PdfToken
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.roundToInt

data class ParsedBlock(
    val dayOfWeek: Int,
    val rawName: String,
    val start: Int,
    val end: Int,
    val room: String,
    val timeEstimated: Boolean,
)

sealed interface ScheduleParseResult {
    data class Ok(val blocks: List<ParsedBlock>) : ScheduleParseResult
    data object NoHeader : ScheduleParseResult
    data object NoBlocks : ScheduleParseResult
}

/**
 * Lee la captura del horario por posiciones: cabecera de días (rejilla de columnas por mínimos cuadrados),
 * eje de horas a la izquierda y bloques con nombre abreviado + hora/aula. No registra nunca el texto leído.
 */
object ScheduleParser {
    private val MARKS = Regex("\\p{Mn}+")
    private val DAYS = mapOf(
        "LUNES" to 1, "LUN" to 1, "MARTES" to 2, "MAR" to 2, "MIERCOLES" to 3, "MIE" to 3, "MIER" to 3,
        "JUEVES" to 4, "JUE" to 4, "VIERNES" to 5, "VIE" to 5, "SABADO" to 6, "SAB" to 6, "DOMINGO" to 7, "DOM" to 7,
    )
    private val ROOM = Regex("^(VIRTUAL\\s*\\d{1,3}|[A-Z0-9]{1,4}\\s*-\\s*\\d{2,4}[A-Z]?)$")
    private val AXIS = Regex("^(\\d{1,2})\\s*([AP])\\s*\\.?\\s*M\\.?$")
    private val SEP = Regex("^[\\s·•.:,;|\\-]+|[\\s·•.:,;|\\-]+$")
    private val SPACES = Regex("\\s+")

    private fun normU(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").uppercase()

    private class Line(val toks: List<PdfToken>) {
        val text = toks.sortedBy { it.x }.joinToString(" ") { it.text }
        val top = toks.minOf { it.y - 0.8f * it.h }
        val bottom = toks.maxOf { it.y + 0.2f * it.h }
    }

    private fun lines(toks: List<PdfToken>, tol: Float): List<Line> {
        val out = mutableListOf<Line>()
        var cur = mutableListOf<PdfToken>()
        for (t in toks.sortedWith(compareBy({ it.y }, { it.x }))) {
            if (cur.isEmpty() || abs(t.y - cur[0].y) <= tol) cur += t else {
                out += Line(cur)
                cur = mutableListOf(t)
            }
        }
        if (cur.isNotEmpty()) out += Line(cur)
        return out
    }

    private fun median(xs: List<Float>): Float = xs.sorted().let { if (it.isEmpty()) 0f else it[it.size / 2] }

    fun parse(tokens: List<PdfToken>): ScheduleParseResult {
        if (tokens.isEmpty()) return ScheduleParseResult.NoHeader
        val u = median(tokens.map { it.h })
        val cands = tokens.mapNotNull { t -> DAYS[normU(t.text).trimEnd('.', ',')]?.let { t to it } }
        var best: List<Pair<PdfToken, Int>> = emptyList()
        for ((t, _) in cands) {
            val row = cands.filter { abs(it.first.y - t.y) <= 0.6f * u }.distinctBy { it.second }
            if (row.size > best.size || (row.size == best.size && row.isNotEmpty() && row[0].first.y < best[0].first.y)) best = row
        }
        if (best.size < 2) return ScheduleParseResult.NoHeader
        val ds = best.map { it.second.toDouble() }
        val xs = best.map { it.first.cx.toDouble() }
        val md = ds.average()
        val mx = xs.average()
        val den = ds.sumOf { (it - md) * (it - md) }
        if (den == 0.0) return ScheduleParseResult.NoHeader
        val b = ds.zip(xs).sumOf { (it.first - md) * (it.second - mx) } / den
        if (b <= 0.0) return ScheduleParseResult.NoHeader
        val a = mx - b * md
        val minD = best.minOf { it.second }
        val maxD = best.maxOf { it.second }
        val headerY = best.maxOf { it.first.y }
        val headerSet = best.map { it.first }
        val left = (a + b * (minD - 0.5)).toFloat()
        val body = tokens.filter { t -> headerSet.none { it === t } && t.y > headerY + 0.5f * u }

        val axisPts = lines(body.filter { it.cx < left }, 0.5f * u).mapNotNull { l ->
            AXIS.find(normU(l.text).trim())?.let { m ->
                val h = m.groupValues[1].toInt()
                val p = m.groupValues[2]
                val h24 = h % 12 + if (p == "P") 12 else 0
                ((l.top + l.bottom) / 2) to (if (h24 == 0 && p == "A") 24 else h24).toFloat()
            }
        }
        val bottomCut = if (axisPts.size >= 2) {
            val ys = axisPts.map { it.first }.sorted()
            ys.last() + (ys.last() - ys.first()) / (ys.size - 1)
        } else Float.MAX_VALUE

        val fromD = if (best.size >= 3) maxOf(1, minD - 1) else minD
        val toD = if (best.size >= 3) minOf(7, maxD + 1) else maxD
        val out = mutableListOf<ParsedBlock>()
        for (d in fromD..toD) {
            val colLeft = maxOf(left, (a + b * (d - 0.5)).toFloat())
            val colRight = (a + b * (d + 0.5)).toFloat()
            val col = body.filter { it.cx >= colLeft && it.cx < colRight && it.y < bottomCut }
            var cur = mutableListOf<Line>()
            var hasDetail = false
            fun flush() {
                if (cur.isEmpty()) return
                val names = mutableListOf<String>()
                val details = mutableListOf<String>()
                for (l in cur) {
                    if (details.isEmpty() && isName(l.text)) names += l.text else details += l.text
                }
                val name = names.joinToString(" ").trim()
                val detail = details.joinToString(" ")
                val hit = ScheduleTime.find(detail)
                val norm = ScheduleTime.normalize(detail)
                val room = (if (hit != null) norm.substring(0, hit.matched.first) + " " + norm.substring(hit.matched.last + 1) else norm)
                    .replace(SPACES, " ").replace(SEP, "").trim()
                var range = hit?.range
                var est = false
                if (range == null && axisPts.size >= 2 && name.isNotEmpty() && details.isNotEmpty()) {
                    val start = yToMinutes(axisPts, cur[0].top - 0.3f * u)
                    if (start <= 22 * 60) {
                        range = TimeRange(start, start + 120)
                        est = true
                    }
                }
                if (range != null && (name.isNotEmpty() || room.isNotEmpty())) {
                    out += ParsedBlock(d, name, range.start, range.end, room, est)
                }
                cur = mutableListOf()
                hasDetail = false
            }
            for (l in lines(col, 0.5f * u)) {
                val isN = isName(l.text)
                if (cur.isNotEmpty()) {
                    val gap = l.top - cur.last().bottom
                    if (gap > 1.2f * u || (isN && hasDetail)) flush()
                }
                cur += l
                if (!isN) hasDetail = true
            }
            flush()
        }
        if (out.isEmpty()) return ScheduleParseResult.NoBlocks
        return ScheduleParseResult.Ok(out.sortedWith(compareBy({ it.dayOfWeek }, { it.start })))
    }

    /** Hora (0..24) del eje en la posición y, redondeada a 30 min, en minutos. */
    private fun yToMinutes(pts: List<Pair<Float, Float>>, y: Float): Int {
        val my = pts.map { it.first.toDouble() }.average()
        val mh = pts.map { it.second.toDouble() }.average()
        val k = pts.sumOf { (it.first - my) * (it.second - mh) } / pts.sumOf { (it.first - my) * (it.first - my) }
        val hour = mh + k * (y - my)
        return ((hour * 2).roundToInt() * 30).coerceIn(0, 23 * 60)
    }

    private fun isName(text: String): Boolean {
        val n = ScheduleTime.normalize(text).trim()
        if (ScheduleTime.find(n) != null) return false
        if (ROOM.matches(n)) return false
        return n.count { it.isLetter() } >= 3
    }
}
