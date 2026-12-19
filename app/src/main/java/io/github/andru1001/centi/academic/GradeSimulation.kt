package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.PartsMode

data class SimPart(val id: Long, val name: String, val weight: Double, val score: Double?, val simScore: Double?)

data class SimEval(
    val id: Long,
    val weight: Double,
    val grade: Double?,
    val simGrade: Double?,
    val mode: PartsMode = PartsMode.NONE,
    val parts: List<SimPart> = emptyList(),
)

object GradeSimulation {

    fun evalsOf(e: SimEval): List<Eval> =
        if (e.mode == PartsMode.NONE || e.parts.isEmpty()) {
            listOf(Eval(e.weight, e.grade ?: e.simGrade))
        } else {
            PartsMath.evals(
                e.weight, e.mode,
                e.parts.map { PartInput(it.name, it.weight, it.score ?: it.simScore) },
                e.grade ?: e.simGrade,
            )
        }

    fun course(evals: List<SimEval>): CourseGrades = GradeMath.course(evals.flatMap { evalsOf(it) })

    fun missing(evals: List<SimEval>): Int = evals.sumOf { e ->
        if (e.mode == PartsMode.NONE || e.parts.isEmpty()) {
            if (e.grade == null && e.simGrade == null) 1 else 0
        } else {
            e.parts.count { it.weight > 0.0 && it.score == null && it.simScore == null }
        }
    }

    fun cycleAverage(others: List<Pair<Int, Int>>, thisRounded: Int?, thisCredits: Int): Double? {
        val items = if (thisRounded != null) others + (thisRounded to thisCredits) else others
        return GradeMath.weightedAverage(items)
    }
}
