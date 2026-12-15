package io.github.andru1001.centi.ui.deck

/** Filtro de los chips de Inicio. */
sealed interface DeckFilter {
    data object All : DeckFilter
    data object Events : DeckFilter
    data class Course(val id: Long) : DeckFilter

    fun matches(courseId: Long?, isAcademic: Boolean): Boolean = when (this) {
        All -> true
        Events -> !isAcademic
        is Course -> courseId == id
    }

    fun toKey(): String = when (this) {
        All -> "all"
        Events -> "events"
        is Course -> "course:$id"
    }

    companion object {
        fun fromKey(key: String?): DeckFilter = when {
            key == null || key == "all" -> All
            key == "events" -> Events
            key.startsWith("course:") -> key.removePrefix("course:").toLongOrNull()?.let { Course(it) } ?: All
            else -> All
        }
    }
}
