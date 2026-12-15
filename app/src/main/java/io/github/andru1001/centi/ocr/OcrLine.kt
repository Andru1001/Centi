package io.github.andru1001.centi.ocr

/** Una línea de texto reconocida; [height] es la altura de su caja en píxeles (0 si se desconoce). */
data class OcrLine(val text: String, val height: Float = 0f)
