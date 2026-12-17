package io.github.andru1001.centi.academic

data class SimEval(val id: Long, val weight: Double, val grade: Double?, val simGrade: Double?)

object GradeSimulation {

    fun course(evals: List<SimEval>): CourseGrades =
        GradeMath.course(evals.map { Eval(it.weight, it.grade ?: it.simGrade) })

    fun cycleAverage(others: List<Pair<Int, Int>>, thisRounded: Int?, thisCredits: Int): Double? {
        val items = if (thisRounded != null) others + (thisRounded to thisCredits) else others
        return GradeMath.weightedAverage(items)
    }
}
