package io.github.andru1001.centi.academic

import io.github.andru1001.centi.util.ValueFormats
import kotlin.math.abs

data class CourseLine(val text: String, val bold: String? = null)

object GradeMessages {
    fun courseLine(g: CourseGrades, pendingCards: Int): CourseLine {
        if (g.totalWeight <= 0.0 || g.evaluatedWeight <= 0.0) {
            val cards = if (pendingCards == 1) "1 tarea pendiente" else "$pendingCards tareas pendientes"
            return CourseLine("Aún sin notas · $cards")
        }
        val final = g.final
        if (g.pendingWeight <= 0.0 && final != null) {
            val verdict = if (g.passed == true) "Aprobado" else "Desaprobado"
            return CourseLine("Nota final ${GradeMath.format2(final)} · $verdict")
        }
        val head = "${ValueFormats.number(g.evaluatedWeight)}% evaluado · "
        val needed = g.needed ?: return CourseLine(head.trimEnd(' ', '·'))
        return when {
            needed <= 0.0 -> CourseLine(head + "¡Ya aprobaste, jefe!")
            needed > 20.0 -> CourseLine(head + "ni con 20 en lo que falta llegas. Habla con tu profe, jefe.")
            else -> {
                val n = GradeMath.format1(needed)
                CourseLine("${head}necesitas $n en lo que falta para aprobar", n)
            }
        }
    }

    fun weightWarning(total: Double): String? =
        if (total > 0.0 && abs(total - 100.0) > 0.01) "Los pesos suman ${ValueFormats.number(total)}%" else null
}
