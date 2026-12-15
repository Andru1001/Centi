package io.github.andru1001.centi.schedule

data class ScheduleGroup(val key: String, val rawName: String, val blocks: List<ParsedBlock>)

/** Agrupa los bloques leídos por curso (nombre sin espacios, puntos ni tildes). Sin nombre → clave "". */
fun groupBlocks(blocks: List<ParsedBlock>): List<ScheduleGroup> {
    val order = LinkedHashMap<String, MutableList<ParsedBlock>>()
    for (b in blocks) order.getOrPut(CourseMatcher.key(b.rawName)) { mutableListOf() }.add(b)
    return order.map { (key, list) ->
        ScheduleGroup(key, list.map { it.rawName }.maxByOrNull { n -> n.count { it == ' ' } } ?: "", list)
    }
}
