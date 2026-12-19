package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.PartsMode
import java.math.BigDecimal
import java.math.RoundingMode

data class PartInput(val name: String, val weight: Double, val score: Double?)

data class PartsResult(
    val mode: PartsMode,
    val parts: List<PartInput>,
    val totalWeight: Double,
    val gradedWeight: Double,
    val fraction: Double,
    val partial: Double?,
    val final: Double?,
    val pending: List<PartInput>,
)

object PartsMath {
    fun expected(mode: PartsMode): Double = if (mode == PartsMode.POINTS) 20.0 else 100.0

    private fun bd(x: Double) = BigDecimal.valueOf(x)

    private fun round2(x: Double) = bd(x).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun parseAmount(mode: PartsMode, text: String): Double? {
        val v = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite() || v <= 0.0 || v > expected(mode)) return null
        return round2(v)
    }

    fun parseScore(mode: PartsMode, amount: Double?, text: String): Double? {
        if (mode != PartsMode.POINTS) return GradeInput.parse(text)
        val v = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite() || v < 0.0 || v > (amount ?: 20.0)) return null
        return round2(v)
    }

    fun result(mode: PartsMode, parts: List<PartInput>): PartsResult {
        val ok = parts.filter { it.weight > 0.0 && !it.weight.isInfinite() && !it.weight.isNaN() }
        val total = ok.fold(BigDecimal.ZERO) { a, p -> a.add(bd(p.weight)) }
        val graded = ok.filter { it.score != null }
        val gw = graded.fold(BigDecimal.ZERO) { a, p -> a.add(bd(p.weight)) }
        val partial = if (gw.signum() == 0) null else when (mode) {
            PartsMode.POINTS -> graded.fold(BigDecimal.ZERO) { a, p -> a.add(bd(p.score!!.coerceIn(0.0, p.weight))) }
                .multiply(BigDecimal(20)).divide(gw, 10, RoundingMode.HALF_UP).toDouble()
            else -> graded.fold(BigDecimal.ZERO) { a, p -> a.add(bd(p.score!!.coerceIn(0.0, 20.0)).multiply(bd(p.weight))) }
                .divide(gw, 10, RoundingMode.HALF_UP).toDouble()
        }?.coerceIn(0.0, 20.0)
        val fraction = if (total.signum() == 0) 0.0 else gw.divide(total, 10, RoundingMode.HALF_UP).toDouble()
        val complete = ok.isNotEmpty() && graded.size == ok.size
        return PartsResult(
            mode = mode,
            parts = ok,
            totalWeight = total.toDouble(),
            gradedWeight = gw.toDouble(),
            fraction = fraction,
            partial = partial,
            final = if (complete) partial?.let { round2(it) } else null,
            pending = ok.filter { it.score == null },
        )
    }

    fun evals(weight: Double, mode: PartsMode, parts: List<PartInput>, fallbackGrade: Double?): List<Eval> {
        if (mode == PartsMode.NONE) return listOf(Eval(weight, fallbackGrade))
        val r = result(mode, parts)
        if (r.totalWeight <= 0.0) return listOf(Eval(weight, fallbackGrade))
        val evaluated = bd(weight).multiply(bd(r.gradedWeight)).divide(bd(r.totalWeight), 6, RoundingMode.HALF_UP)
        val pendingW = bd(weight).subtract(evaluated)
        val out = ArrayList<Eval>(2)
        if (evaluated.signum() > 0 && r.partial != null) out += Eval(evaluated.toDouble(), r.partial)
        if (pendingW.signum() > 0) out += Eval(pendingW.toDouble(), null)
        return out
    }

    fun convert(from: PartsMode, to: PartsMode, amount: Double?, score: Double?): Pair<Double?, Double?> {
        if (from == to || from == PartsMode.NONE || to == PartsMode.NONE) return amount to score
        return if (to == PartsMode.POINTS) {
            val max = amount?.let { round2(it / 5.0) }
            max to if (score != null && amount != null) round2(score * amount / 100.0) else null
        } else {
            val pct = amount?.let { round2(it * 5.0) }
            pct to if (score != null && amount != null && amount > 0.0) round2(score * 20.0 / amount) else null
        }
    }
}
