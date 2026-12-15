package io.github.andru1001.centi.syllabus

import android.content.Context
import android.net.Uri
import io.github.andru1001.centi.ocr.PdfLoader
import io.github.andru1001.centi.ocr.TextRecognizerHelper

/** PDF escaneado: renderiza cada página y reconoce palabras con ML Kit; mismo algoritmo después. */
object OcrTokenExtractor {
    suspend fun extract(context: Context, uri: Uri): List<PdfToken> {
        val recognizer = TextRecognizerHelper()
        val out = mutableListOf<PdfToken>()
        try {
            PdfLoader.forEachPage(context, uri, maxPages = 6, maxSide = 2400) { page, bitmap ->
                out += recognizer.recognizeTokens(bitmap, page)
            }
        } finally {
            recognizer.close()
        }
        return out
    }
}
