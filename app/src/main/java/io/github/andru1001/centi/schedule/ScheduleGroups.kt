package io.github.andru1001.centi.schedule

data class ScheduleGroup(val key: String, val rawName: String, val blocks: List<ParsedBlock>)

fun groupBlocks(blocks: List<ParsedBlock>): List<ScheduleGroup> {
    val order = LinkedHashMap<String, MutableList<ParsedBlock>>()
    for (b in blocks) order.getOrPut(CourseMatcher.key(b.rawName)) { mutableListOf() }.add(b)
    return order.map { (key, list) ->
        ScheduleGroup(key, list.map { it.rawName }.maxByOrNull { n -> n.count { it == ' ' } } ?: "", list)
    }
}
