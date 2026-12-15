package io.github.andru1001.centi.academic

data class SimEval(val id: Long, val weight: Double, val grade: Double?, val simGrade: Double?)

/** Simulador "¿y si saco…?": nunca guarda nada. */
object GradeSimulation {
    /** Nota real si existe; si no, la simulada; si no, pendiente. */
    fun course(evals: List<SimEval>): CourseGrades =
        GradeMath.course(evals.map { Eval(it.weight, it.grade ?: it.simGrade) })

    /**
     * others = (nota redondeada, créditos) de los demás cursos con nota final;
     * thisCourse = nota redondeada simulada (o null) con sus créditos.
     */
    fun cycleAverage(others: List<Pair<Int, Int>>, thisRounded: Int?, thisCredits: Int): Double? {
        val items = if (thisRounded != null) others + (thisRounded to thisCredits) else others
        return GradeMath.weightedAverage(items)
    }
}
