package io.github.andru1001.centi.ocr

import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.util.ValueFormats

data class PartGroup(val parent: String?, val parts: List<PartSuggestion>)

object PartSuggestions {
    private const val MAX_GROUPS = 3

    fun groups(list: List<PartSuggestion>, title: String = ""): List<PartGroup> {
        val withPoints = list.filter { it.points != null }
        val order = ArrayList<String?>()
        for (p in withPoints) if (p.parent !in order) order += p.parent
        val groups = order.map { parent -> PartGroup(parent, withPoints.filter { it.parent == parent }) }
        val key = CourseNames.key(title)
        val first = if (key.isEmpty()) null else groups.firstOrNull { g -> g.parent?.let { CourseNames.key(it) } == key }
        val sorted = if (first == null) groups else listOf(first) + groups.filter { it !== first }
        return sorted.take(MAX_GROUPS)
    }

    fun label(g: PartGroup): String =
        (g.parent?.let { "$it: " } ?: "") + g.parts.joinToString(" · ") { "${it.title} ${ValueFormats.number(it.points!!)} p" }
}
