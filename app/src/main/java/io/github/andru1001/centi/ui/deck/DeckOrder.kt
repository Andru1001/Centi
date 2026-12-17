package io.github.andru1001.centi.ui.deck

fun resolveTopIndex(ids: List<Long>, previousTopId: Long?, previousIndex: Int): Int {
    if (ids.isEmpty()) return 0
    if (previousTopId != null) {
        val i = ids.indexOf(previousTopId)
        if (i >= 0) return i
    }
    return Math.floorMod(previousIndex, ids.size)
}

fun visibleIds(ids: List<Long>, topIndex: Int, count: Int): List<Long> {
    val n = ids.size
    if (n == 0) return emptyList()
    return (0 until minOf(count, n)).map { k -> ids[(topIndex + k) % n] }
}

fun nextIndex(topIndex: Int, n: Int): Int = if (n == 0) 0 else (topIndex + 1) % n
