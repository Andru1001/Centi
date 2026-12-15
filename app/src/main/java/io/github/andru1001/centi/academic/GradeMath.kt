package io.github.andru1001.centi.academic

import java.math.BigDecimal
import java.math.RoundingMode

/** Una evaluación con peso en % (solo académicas PERCENT); `grade` es null si aún no hay nota. */
data class Eval(val weight: Double, val grade: Double?)

data class CourseGrades(
    val accumulated: Double,
    val evaluatedWeight: Double,
    val pendingWeight: Double,
    val totalWeight: Double,
    val final: Double?,
    val rounded: Int?,
    val passed: Boolean?,
    val needed: Double?,
)

/** Fórmulas exactas del Excel del usuario. */
object GradeMath {
    const val PASS = 10.5

    private fun bd(x: Double) = BigDecimal.valueOf(x)

    fun round2(x: Double): Double = bd(x).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun roundHalfUp(x: Double): Int = bd(round2(x)).setScale(0, RoundingMode.HALF_UP).toInt()

    /** (10,5 − acumulado) / (pendiente/100), 1 decimal; null si no queda nada por evaluar. */
    fun neededToPass(accumulated: Double, pendingWeight: Double): Double? {
        if (pendingWeight <= 0.0) return null
        return bd(PASS).subtract(bd(accumulated)).multiply(BigDecimal(100))
            .divide(bd(pendingWeight), 10, RoundingMode.HALF_UP)
            .setScale(1, RoundingMode.HALF_UP).toDouble()
    }

    fun course(evals: List<Eval>): CourseGrades {
        var acc = BigDecimal.ZERO
        var evaluated = BigDecimal.ZERO
        var pending = BigDecimal.ZERO
        for (e in evals) {
            val g = e.grade
            if (g != null) {
                acc = acc.add(bd(g).multiply(bd(e.weight)).divide(BigDecimal(100)))
                evaluated = evaluated.add(bd(e.weight))
            } else {
                pending = pending.add(bd(e.weight))
            }
        }
        val accumulated = acc.setScale(2, RoundingMode.HALF_UP).toDouble()
        val total = evaluated.add(pending).toDouble()
        val pendingW = pending.toDouble()
        val final = if (pendingW == 0.0 && total > 0.0) accumulated else null
        return CourseGrades(
            accumulated = accumulated,
            evaluatedWeight = evaluated.toDouble(),
            pendingWeight = pendingW,
            totalWeight = total,
            final = final,
            rounded = final?.let { roundHalfUp(it) },
            passed = final?.let { it >= PASS },
            needed = neededToPass(accumulated, pendingW),
        )
    }

    /** (nota redondeada, créditos) por curso con nota final; null si no hay ninguno. */
    fun weightedAverage(items: List<Pair<Int, Int>>): Double? {
        val credits = items.sumOf { it.second }
        if (items.isEmpty() || credits == 0) return null
        val sum = items.sumOf { it.first.toLong() * it.second }
        return BigDecimal(sum).divide(BigDecimal(credits), 10, RoundingMode.HALF_UP)
            .setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /** "14,70" */
    fun format2(x: Double): String = bd(x).setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',')

    /** "9,8"; "14" si es entero. */
    fun format1(x: Double): String {
        val v = bd(x).setScale(1, RoundingMode.HALF_UP)
        return if (v.remainder(BigDecimal.ONE).signum() == 0) v.setScale(0).toPlainString()
        else v.toPlainString().replace('.', ',')
    }
}
