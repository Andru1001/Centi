package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.util.ValueFormats
import java.time.LocalDate

data class LoadTask(val type: EventType, val due: LocalDate, val weightPercent: Double)

data class WeekLoad(
    val week: Int,
    val monday: LocalDate,
    val count: Int,
    val totalWeight: Double,
    val description: String,
) {
    val totalText: String get() = ValueFormats.number(totalWeight)
}

/** Detección de semanas pesadas: >= 2 evaluaciones de >= 20 % o suma >= 40 %. */
object HeavyWeek {
    private const val BIG = 20.0
    private const val SUM = 40.0

    private fun noun(t: EventType, n: Int): String {
        val one = n == 1
        return when (t) {
            EventType.EE -> if (one) "examen" else "exámenes"
            EventType.PR -> if (one) "práctica" else "prácticas"
            EventType.LB -> if (one) "laboratorio" else "laboratorios"
            EventType.TI -> if (one) "trabajo" else "trabajos"
            EventType.IF -> if (one) "informe" else "informes"
            EventType.SU -> if (one) "sustentación" else "sustentaciones"
            EventType.EC -> if (one) "evaluación continua" else "evaluaciones continuas"
            EventType.PP -> if (one) "participación" else "participaciones"
            EventType.TA -> if (one) "tarea" else "tareas"
            else -> if (one) "evaluación" else "evaluaciones"
        }
    }

    private fun describe(list: List<LoadTask>): String {
        val byType = list.groupBy { it.type }
        return when (byType.size) {
            1 -> "${list.size} ${noun(list[0].type, list.size)}"
            2 -> {
                val parts = byType.entries.sortedByDescending { e -> e.value.sumOf { it.weightPercent } }
                parts.joinToString(" y ") { "${it.value.size} ${noun(it.key, it.value.size)}" }
            }
            else -> "${list.size} evaluaciones"
        }
    }

    fun weeks(tasks: List<LoadTask>, startEpochDay: Long, weeks: Int): List<WeekLoad> =
        tasks.mapNotNull { t -> CycleMath.weekOf(startEpochDay, weeks, t.due)?.let { it to t } }
            .groupBy({ it.first }, { it.second })
            .toSortedMap()
            .mapNotNull { (week, list) ->
                val total = list.sumOf { it.weightPercent }
                val heavy = list.count { it.weightPercent >= BIG } >= 2 || total >= SUM
                if (!heavy) null
                else WeekLoad(
                    week,
                    CycleMath.monday(startEpochDay).plusDays((week - 1) * 7L),
                    list.size, total, describe(list),
                )
            }

    /** Semana pesada cuyo lunes cae en [today+1, today+7]. */
    fun upcoming(tasks: List<LoadTask>, startEpochDay: Long, weeks: Int, today: LocalDate): WeekLoad? =
        weeks(tasks, startEpochDay, weeks).firstOrNull {
            !it.monday.isBefore(today.plusDays(1)) && !it.monday.isAfter(today.plusDays(7))
        }
}
