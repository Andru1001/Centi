package io.github.andru1001.centi.ocr

import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import java.time.LocalDate

data class ValueSuggestion(val kind: ValueKind, val value: Double, val of: String)

data class PartSuggestion(val title: String, val points: Double?, val parent: String?)

data class Suggestions(
    val titles: List<String>,
    val types: List<EventType>,
    val subjects: List<String>,
    val dates: List<LocalDate>,
    val minutesOfDay: List<Int>,
    val weeks: List<Int> = emptyList(),
    val values: List<ValueSuggestion> = emptyList(),
    val parts: List<PartSuggestion> = emptyList(),
) {
    val isEmpty: Boolean
        get() = titles.isEmpty() && types.isEmpty() && subjects.isEmpty() && dates.isEmpty() && minutesOfDay.isEmpty() &&
            weeks.isEmpty() && values.isEmpty() && parts.isEmpty()

    val count: Int
        get() = titles.size + types.size + subjects.size + dates.size + minutesOfDay.size + weeks.size + values.size + parts.size

    companion object {
        val EMPTY = Suggestions(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    }
}
