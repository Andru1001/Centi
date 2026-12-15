package io.github.andru1001.centi.ocr

import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import java.time.LocalDate

/** Valor detectado: "15 % de la nota de EVC" o "8 p.". */
data class ValueSuggestion(val kind: ValueKind, val value: Double, val of: String)

/** Paso sugerido desde una rúbrica ("Póster 8 p."); [parent] es el entregable que lo contiene. */
data class SubtaskSuggestion(val title: String, val points: Double?, val parent: String?)

/** Sugerencias extraídas del texto de una foto. Nada se aplica automáticamente. */
data class Suggestions(
    val titles: List<String>,
    val types: List<EventType>,
    val subjects: List<String>,
    val dates: List<LocalDate>,
    val minutesOfDay: List<Int>,
    val weeks: List<Int> = emptyList(),
    val values: List<ValueSuggestion> = emptyList(),
    val subtasks: List<SubtaskSuggestion> = emptyList(),
) {
    val isEmpty: Boolean
        get() = titles.isEmpty() && types.isEmpty() && subjects.isEmpty() && dates.isEmpty() && minutesOfDay.isEmpty() &&
            weeks.isEmpty() && values.isEmpty() && subtasks.isEmpty()

    /** Número total de chips que se mostrarán. */
    val count: Int
        get() = titles.size + types.size + subjects.size + dates.size + minutesOfDay.size + weeks.size + values.size + subtasks.size

    companion object {
        val EMPTY = Suggestions(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    }
}
