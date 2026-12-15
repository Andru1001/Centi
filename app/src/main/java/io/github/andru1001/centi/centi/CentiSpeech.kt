package io.github.andru1001.centi.centi

import io.github.andru1001.centi.academic.GradeMath
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.util.DateFormats
import io.github.andru1001.centi.util.ValueFormats
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class SpeechTask(
    val id: Long = 0,
    val title: String,
    val courseShort: String?,
    val type: EventType,
    val due: LocalDate,
    /** Solo si el valor es un porcentaje. */
    val weightPercent: Double?,
    val dateEstimated: Boolean = false,
    val stepsTotal: Int = 0,
    val stepsDone: Int = 0,
)

/** Curso en riesgo: necesita `needed` (0 < needed <= 20) en lo que falta. */
data class CourseRisk(val courseShort: String, val needed: Double)

data class SpeechContext(
    val now: LocalDateTime,
    val pending: List<SpeechTask>,
    /** Hechas en el ciclo tras completar una tarea (null si no se acaba de completar ninguna). */
    val justCompletedCount: Int?,
    val risks: List<CourseRisk>,
)

enum class BubbleAction { NEXT, OPEN_EVENT, OPEN_SHEET }

data class CentiMessage(
    val key: String,
    val text: String,
    val highlight: String? = null,
    val eventId: Long? = null,
    val action: BubbleAction = BubbleAction.NEXT,
)

/** Personalidad de Centi: reglas por prioridad con variantes elegidas de forma determinista por día. */
object CentiSpeech {

    fun messages(ctx: SpeechContext): List<CentiMessage> {
        val today = ctx.now.toLocalDate()
        val pending = ctx.pending.sortedBy { it.due }
        val out = ArrayList<CentiMessage>()

        fun weightSuffix(t: SpeechTask) =
            t.weightPercent?.let { " (vale ${ValueFormats.number(it)}%)" }.orEmpty()

        // 1. Tras completar.
        val done = ctx.justCompletedCount
        if (done != null) {
            out.add(
                CentiMessage(
                    "DONE",
                    pick(
                        listOf(
                            "¡Hecha! Van $done este ciclo.",
                            "Bien ahí, jefe. Llevas $done este ciclo.",
                            "Una menos. $done hechas este ciclo.",
                        ),
                        today, "DONE",
                    ),
                ),
            )
        }

        // 2. Todos los pasos de una tarea listos.
        pending.firstOrNull { it.stepsTotal > 0 && it.stepsDone == it.stepsTotal }?.let { t ->
            val q = "«${t.title}»"
            out.add(
                CentiMessage(
                    "STEPS_DONE",
                    pick(
                        listOf(
                            "Ya hiciste todos los pasos de $q. ¿La marco como hecha?",
                            "Todos los pasos de $q listos. Tócame y la marcamos como hecha.",
                        ),
                        today, "STEPS_DONE",
                    ),
                    t.title,
                    eventId = t.id,
                    action = BubbleAction.OPEN_SHEET,
                ),
            )
        }

        // 3. Vencida más antigua.
        pending.firstOrNull { it.due.isBefore(today) }?.let { t ->
            val days = ChronoUnit.DAYS.between(t.due, today)
            val rel = if (days == 1L) "ayer" else "hace $days días"
            val q = "«${t.title}»"
            out.add(
                CentiMessage(
                    "OVERDUE",
                    pick(
                        listOf(
                            "Ojo, jefe: $q se venció $rel. ¿Ya la hiciste?",
                            "$q sigue pendiente desde $rel. Márcala si ya está.",
                        ),
                        today, "OVERDUE",
                    ),
                    t.title,
                ),
            )
        }

        // 4. Hoy.
        pending.firstOrNull { it.due == today }?.let { t ->
            val q = "«${t.title}»"
            val p = weightSuffix(t)
            out.add(
                CentiMessage(
                    "TODAY",
                    pick(listOf("Hoy toca $q$p. ¡Tú puedes, jefe!", "Para hoy: $q$p. ¡A darle!"), today, "TODAY"),
                    t.title,
                ),
            )
        }

        // 5. Mañana.
        pending.firstOrNull { it.due == today.plusDays(1) }?.let { t ->
            val q = "«${t.title}»"
            val p = weightSuffix(t)
            out.add(
                CentiMessage(
                    "TOMORROW",
                    pick(
                        listOf("Mañana es $q$p. ¿Le damos una revisada hoy?", "Jefe, mañana toca $q$p."),
                        today, "TOMORROW",
                    ),
                    t.title,
                ),
            )
        }

        // 6. Examen de peso alto en la próxima semana.
        pending.firstOrNull { t ->
            val w = t.weightPercent
            t.type == EventType.EE && w != null && w >= 25.0 &&
                !t.due.isBefore(today.plusDays(2)) && !t.due.isAfter(today.plusDays(7))
        }?.let { t ->
            val q = "«${t.title}»"
            val w = ValueFormats.number(t.weightPercent ?: 0.0)
            val d = ChronoUnit.DAYS.between(today, t.due)
            val c = t.courseShort?.let { " de $it" }.orEmpty()
            out.add(
                CentiMessage(
                    "BIG_EXAM",
                    pick(
                        listOf(
                            "$q$c vale $w% y es en $d días. ¿Repasamos?",
                            "Se viene $q ($w%) en $d días. ¡Con calma y constancia, jefe!",
                        ),
                        today, "BIG_EXAM",
                    ),
                    t.title,
                ),
            )
        }

        // 7. Curso en riesgo.
        ctx.risks.maxByOrNull { it.needed }?.let { r ->
            val x = GradeMath.format1(r.needed)
            out.add(
                CentiMessage(
                    "RISK",
                    pick(
                        listOf(
                            "En ${r.courseShort} necesitas $x en lo que falta, ¡a darle!",
                            "${r.courseShort} está apretado: te falta un $x de promedio. ¡Vamos, jefe!",
                        ),
                        today, "RISK",
                    ),
                    r.courseShort,
                ),
            )
        }

        // 8. Esta semana.
        val endOfWeek = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        pending.firstOrNull { it.due.isAfter(today.plusDays(1)) && !it.due.isAfter(endOfWeek) }?.let { t ->
            val q = "«${t.title}»"
            val w = t.weightPercent
            val variants = if (w != null) {
                val n = ValueFormats.number(w)
                listOf(
                    "¿Qué haremos hoy, jefe? Esta semana toca $q. ¡Vale $n%!",
                    "Esta semana toca $q. ¡Vale $n%!",
                )
            } else {
                listOf("Esta semana toca $q.")
            }
            out.add(CentiMessage("WEEK", pick(variants, today, "WEEK"), t.title))
        }

        // 9. Semana libre.
        if (pending.isNotEmpty() && pending.none { !it.due.isBefore(today) && !it.due.isAfter(today.plusDays(7)) }) {
            pending.firstOrNull { it.due.isAfter(today.plusDays(7)) }?.let { t ->
                val q = "«${t.title}»"
                val rel = DateFormats.relativeDue(t.due, today).replaceFirstChar { it.lowercase() }
                out.add(
                    CentiMessage(
                        "FREE_WEEK",
                        pick(
                            listOf(
                                "Semana tranquila: lo próximo es $q, $rel.",
                                "Nada para estos días. Lo siguiente: $q.",
                            ),
                            today, "FREE_WEEK",
                        ),
                        t.title,
                    ),
                )
            }
        }

        // 10. Vacío.
        if (pending.isEmpty()) {
            out.add(
                CentiMessage(
                    "EMPTY",
                    pick(
                        listOf(
                            "Nada pendiente. ¿Un descanso, jefe?",
                            "Nada en la lista. Disfruta, jefe.",
                            "Todo al día. ¡Así me gusta!",
                        ),
                        today, "EMPTY",
                    ),
                ),
            )
        }

        // 11. Saludo (siempre).
        val hour = ctx.now.hour
        val greeting = when (hour) {
            in 5..11 -> listOf("¡Buenos días, jefe! ¿Qué haremos hoy?", "Buenos días, jefe. Un paso a la vez.")
            in 12..18 -> listOf("¿Qué haremos hoy, jefe?", "Buenas tardes, jefe. ¿Repasamos lo que viene?")
            else -> listOf("Buenas noches, jefe, ¿algo para mañana?", "Buenas noches, jefe. Ya es tarde, mañana seguimos.")
        }
        out.add(CentiMessage("GREETING", pick(greeting, today, "GREETING")))
        return out
    }

    fun message(ctx: SpeechContext, tapIndex: Int = 0): CentiMessage =
        messages(ctx).let { it[Math.floorMod(tapIndex, it.size)] }

    internal fun pick(variants: List<String>, date: LocalDate, key: String): String =
        variants[Math.floorMod(date.toEpochDay().toInt() * 7 + key.hashCode(), variants.size)]
}
