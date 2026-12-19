package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.PartsMode
import kotlin.math.abs

data class PartsSummary(val line: String, val bold: String?, val detail: String, val warning: String?)

object PartsMessages {
    private fun f1(x: Double) = GradeMath.format1(x)

    private fun pct(x: Double) = "${f1(x)} %"

    private fun list(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        else -> items.dropLast(1).joinToString(", ") + " y " + items.last()
    }

    fun warning(mode: PartsMode, total: Double, count: Int): String? {
        if (count < 1 || mode == PartsMode.NONE) return null
        if (abs(total - PartsMath.expected(mode)) <= 0.01) return null
        return if (mode == PartsMode.POINTS) {
            "Los puntos máximos suman ${f1(total)} (deberían sumar 20)"
        } else {
            "Los porcentajes suman ${pct(total)} (deberían sumar 100 %)"
        }
    }

    fun summary(r: PartsResult): PartsSummary {
        if (r.parts.isEmpty()) return PartsSummary("Añade las partes del trabajo", null, "", null)
        val warning = warning(r.mode, r.totalWeight, r.parts.size)
        val partial = r.partial
        val complete = r.pending.isEmpty()
        val line: String
        val bold: String?
        if (partial == null) {
            line = "Nota del trabajo: sin notas todavía"
            bold = null
        } else {
            val head = if (complete) "Nota del trabajo: " else "Nota del trabajo hasta ahora: "
            bold = f1(partial)
            line = head + bold + if (r.mode == PartsMode.POINTS) " / 20" else ""
        }
        val detail = if (r.mode == PartsMode.POINTS) {
            r.parts.joinToString(" · ") { "${it.name} ${it.score?.let(::f1) ?: "–"}/${f1(it.weight)}" }
        } else {
            val missing = list(r.pending.map { "${it.name} (${pct(it.weight)})" })
            val verb = if (r.pending.size == 1) "falta" else "faltan"
            when {
                complete -> "Todas las partes tienen nota"
                partial != null -> "${pct(r.fraction * 100)} de las partes con nota · $verb $missing"
                else -> verb.replaceFirstChar { it.uppercase() } + " " + missing
            }
        }
        return PartsSummary(line, bold, detail, warning)
    }
}
