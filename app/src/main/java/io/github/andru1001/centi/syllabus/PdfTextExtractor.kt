package io.github.andru1001.centi.syllabus

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

sealed interface PdfTextResult {
    data class Tokens(val tokens: List<PdfToken>) : PdfTextResult
    data object Protected : PdfTextResult
    data object Failed : PdfTextResult
}

/** Texto del PDF con posiciones (PdfBox-Android). Solo las primeras 8 páginas. */
object PdfTextExtractor {
    private val initialized = AtomicBoolean(false)

    suspend fun extract(context: Context, uri: Uri): PdfTextResult = withContext(Dispatchers.IO) {
        try {
            if (initialized.compareAndSet(false, true)) PDFBoxResourceLoader.init(context.applicationContext)
            val stream = context.contentResolver.openInputStream(uri) ?: return@withContext PdfTextResult.Failed
            val tokens = stream.use { input ->
                PDDocument.load(input).use { doc ->
                    val stripper = TokenStripper()
                    stripper.sortByPosition = true
                    stripper.startPage = 1
                    stripper.endPage = minOf(doc.numberOfPages, 8)
                    stripper.getText(doc)
                    stripper.tokens
                }
            }
            PdfTextResult.Tokens(tokens)
        } catch (e: InvalidPasswordException) {
            PdfTextResult.Protected
        } catch (e: Throwable) {
            // También errores de clase o de recursos: el usuario puede probar con OCR.
            PdfTextResult.Failed
        }
    }

    private class TokenStripper : PDFTextStripper() {
        val tokens = mutableListOf<PdfToken>()
        private var page = 0

        override fun startPage(page: PDPage) {
            this.page++
            super.startPage(page)
        }

        override fun writeString(text: String, positions: MutableList<TextPosition>) {
            var word = mutableListOf<TextPosition>()
            fun flush() {
                if (word.isEmpty()) return
                val first = word.first()
                val last = word.last()
                val x = first.xDirAdj
                tokens += PdfToken(
                    page = page,
                    x = x,
                    y = first.yDirAdj,
                    w = last.xDirAdj + last.widthDirAdj - x,
                    h = first.fontSizeInPt,
                    text = word.joinToString("") { it.unicode },
                )
                word = mutableListOf()
            }
            for (p in positions) {
                if (p.unicode.isBlank()) flush() else word += p
            }
            flush()
        }
    }
}
