package io.github.andru1001.centi.util

import io.github.andru1001.centi.data.ValueKind

object ValueFormats {

    fun number(v: Double): String =
        if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString() else v.toString().replace('.', ',')

    fun short(kind: ValueKind, value: Double?): String {
        if (value == null) return ""
        return when (kind) {
            ValueKind.PERCENT -> "${number(value)}%"
            ValueKind.POINTS -> "${number(value)}p"
            ValueKind.NONE -> ""
        }
    }

    fun label(kind: ValueKind, value: Double?, of: String): String? {
        val head = short(kind, value)
        if (head.isEmpty()) return null
        return if (of.isBlank()) head else "$head · ${of.trim()}"
    }

    fun corner(
        kind: ValueKind,
        value: Double?,
        valueOf: String,
        isAcademic: Boolean,
        abbr: String,
    ): Pair<String, String> {
        if (!isAcademic) return "★" to "Evento"
        val big = short(kind, value)
        if (big.isEmpty()) return abbr to "sin peso"
        val small = valueOf.trim().ifBlank { if (kind == ValueKind.PERCENT) "de la nota" else "puntos" }
        return big to small
    }
}
