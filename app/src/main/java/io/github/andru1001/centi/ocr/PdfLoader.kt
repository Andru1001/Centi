package io.github.andru1001.centi.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PdfLoader {
    /** Renderiza las primeras [maxPages] páginas sobre fondo blanco (lado mayor ~[maxSide] px). */
    suspend fun renderPages(
        context: Context,
        uri: Uri,
        maxPages: Int = 3,
        maxSide: Int = 2000,
    ): List<Bitmap> = withContext(Dispatchers.Default) {
        val pages = mutableListOf<Bitmap>()
        val fd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: return@withContext emptyList()
        try {
            PdfRenderer(fd).use { renderer ->
                for (i in 0 until minOf(maxPages, renderer.pageCount)) {
                    renderer.openPage(i).use { page ->
                        val scale = maxSide.toFloat() / maxOf(page.width, page.height)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        pages += bitmap
                    }
                }
            }
        } finally {
            try {
                fd.close()
            } catch (_: Exception) {
                // Ya cerrado por PdfRenderer.
            }
        }
        pages
    }

    /**
     * Renderiza las páginas **de una en una** y recicla cada bitmap tras [block],
     * para no tener varias páginas grandes en memoria. [block] recibe el n.º de página (desde 1).
     */
    suspend fun forEachPage(
        context: Context,
        uri: Uri,
        maxPages: Int = 6,
        maxSide: Int = 2400,
        block: suspend (page: Int, bitmap: Bitmap) -> Unit,
    ) {
        val fd: ParcelFileDescriptor = withContext(Dispatchers.IO) {
            context.contentResolver.openFileDescriptor(uri, "r")
        } ?: return
        try {
            val renderer = PdfRenderer(fd)
            try {
                for (i in 0 until minOf(maxPages, renderer.pageCount)) {
                    val bitmap = withContext(Dispatchers.Default) {
                        renderer.openPage(i).use { page ->
                            val scale = maxSide.toFloat() / maxOf(page.width, page.height)
                            val w = (page.width * scale).toInt().coerceAtLeast(1)
                            val h = (page.height * scale).toInt().coerceAtLeast(1)
                            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
                                b.eraseColor(Color.WHITE)
                                page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                    }
                    try {
                        block(i + 1, bitmap)
                    } finally {
                        bitmap.recycle()
                    }
                }
            } finally {
                renderer.close()
            }
        } finally {
            try {
                fd.close()
            } catch (_: Exception) {
                // Ya cerrado por PdfRenderer.
            }
        }
    }
}
