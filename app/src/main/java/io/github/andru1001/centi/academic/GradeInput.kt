package io.github.andru1001.centi.academic

import java.math.BigDecimal
import java.math.RoundingMode

object GradeInput {

    fun parse(text: String): Double? {
        val t = text.trim().replace(',', '.')
        if (t.isEmpty()) return null
        val v = t.toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite() || v < 0.0 || v > 20.0) return null
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun parseWeight(text: String): Double? {
        val v = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite() || v <= 0.0 || v > 100.0) return null
        return v
    }
}
