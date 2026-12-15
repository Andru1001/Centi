package io.github.andru1001.centi.ocr

import android.graphics.Bitmap
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.github.andru1001.centi.syllabus.PdfToken
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** ML Kit empaquetado (no depende de Google Play Services). */
class TextRecognizerHelper {
    private val recognizerLazy = lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    suspend fun recognize(bitmap: Bitmap): List<OcrLine> {
        val result = recognizerLazy.value.process(InputImage.fromBitmap(bitmap, 0)).await()
        return result.textBlocks
            .flatMap { it.lines }
            .map { OcrLine(it.text, it.boundingBox?.height()?.toFloat() ?: 0f) }
    }

    /** Palabras con caja (x, y de la línea base aproximada, ancho y alto) para el parser del sílabo. */
    suspend fun recognizeTokens(bitmap: Bitmap, page: Int): List<PdfToken> {
        val result = recognizerLazy.value.process(InputImage.fromBitmap(bitmap, 0)).await()
        return result.textBlocks.flatMap { it.lines }.flatMap { it.elements }.mapNotNull { e ->
            val r = e.boundingBox ?: return@mapNotNull null
            PdfToken(page, r.left.toFloat(), r.bottom - 0.2f * r.height(), r.width().toFloat(), r.height().toFloat(), e.text)
        }
    }

    fun close() {
        if (recognizerLazy.isInitialized()) recognizerLazy.value.close()
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
}
