package io.github.andru1001.centi.syllabus

/** Palabra con posición. y crece hacia abajo; x, y, w en unidades de la página; h ≈ alto de la letra (em). */
data class PdfToken(val page: Int, val x: Float, val y: Float, val w: Float, val h: Float, val text: String) {
    val cx: Float get() = x + w / 2
    val right: Float get() = x + w
}
