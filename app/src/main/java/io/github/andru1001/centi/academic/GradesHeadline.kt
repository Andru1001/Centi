package io.github.andru1001.centi.academic

import java.time.LocalDate

/** Frase de la cabecera de Notas. `done`/`total` = evaluaciones (tareas académicas) de los cursos del ciclo. */
object GradesHeadline {
    fun text(done: Int, total: Int, courses: Int, today: LocalDate): String {
        if (total <= 0) return "Aún no hay evaluaciones en este ciclo. Importa un sílabo para empezar."
        val evals = if (total == 1) "1 evaluación" else "$total evaluaciones"
        val inCourses = if (courses == 1) "en tu curso" else "en tus $courses cursos"
        val inCoursesShort = if (courses == 1) "en 1 curso" else "en $courses cursos"
        return when {
            done <= 0 -> "Este ciclo tienes $evals $inCourses. Vamos paso a paso."
            done >= total ->
                if (total == 1) "Completaste la evaluación del ciclo. Buen trabajo."
                else "Completaste las $total evaluaciones del ciclo. Buen trabajo."
            else -> {
                val variants = listOf(
                    "Este ciclo llevas $done de $total trabajos hechos $inCourses. Vamos paso a paso.",
                    "Van $done de $total evaluaciones listas $inCoursesShort. Sigue a tu ritmo.",
                    "$done de $total hechas este ciclo. Cada una suma.",
                    "Llevas $done de $total. Lo que falta se hace por partes.",
                )
                variants[Math.floorMod(today.toEpochDay().toInt() * 7 + "HEADLINE".hashCode(), variants.size)]
            }
        }
    }
}
