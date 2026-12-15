package io.github.andru1001.centi.util

import io.github.andru1001.centi.data.ValueKind

object ValueFormats {
    /** "15", "2,5" */
    fun number(v: Double): String =
        if (v == Math.floor(v) && !v.isInfinite()) v.toLong().toString() else v.toString().replace('.', ',')

    /** "15 % · nota de EVC" o "8 pts · Examen parcial"; null si no hay valor. */
    fun label(kind: ValueKind, value: Double?, of: String): String? {
        if (value == null) return null
        val head = when (kind) {
            ValueKind.PERCENT -> "${number(value)} %"
            ValueKind.POINTS -> "${number(value)} pts"
            ValueKind.NONE -> return null
        }
        return if (of.isBlank()) head else "$head · ${of.trim()}"
    }
}
