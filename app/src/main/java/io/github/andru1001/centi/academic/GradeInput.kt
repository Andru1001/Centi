package io.github.andru1001.centi.academic

import java.math.BigDecimal
import java.math.RoundingMode

object GradeInput {
    /** "14,5" → 14.5. Vacío, no numérico o fuera de 0..20 → null. Redondea a 2 decimales. */
    fun parse(text: String): Double? {
        val t = text.trim().replace(',', '.')
        if (t.isEmpty()) return null
        val v = t.toDoubleOrNull() ?: return null
        if (v.isNaN() || v.isInfinite() || v < 0.0 || v > 20.0) return null
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).toDouble()
    }
}
