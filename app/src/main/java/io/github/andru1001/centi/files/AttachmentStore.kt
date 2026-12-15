package io.github.andru1001.centi.files

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import io.github.andru1001.centi.data.Attachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class StoredFile(
    val fileName: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
)

/** Guarda los adjuntos en el almacenamiento interno de la app (`filesDir/attachments`). */
class AttachmentStore(private val context: Context) {

    val dir: File
        get() = File(context.filesDir, "attachments").apply { mkdirs() }

    /** Copia el contenido de [uri] a un archivo interno. Solo PDF e imágenes, hasta [MAX_BYTES]. */
    suspend fun copy(uri: Uri, fallbackMime: String? = null): Result<StoredFile> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = ""
        var declaredSize = -1L
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val s = c.getColumnIndex(OpenableColumns.SIZE)
                    if (n >= 0 && !c.isNull(n)) displayName = c.getString(n).orEmpty()
                    if (s >= 0 && !c.isNull(s)) declaredSize = c.getLong(s)
                }
            }
        } catch (_: Exception) {
            // Sin metadatos: se sigue con lo que haya.
        }
        val mime = resolver.getType(uri) ?: fallbackMime ?: guessMime(displayName)
        if (mime == null || !(mime == "application/pdf" || mime.startsWith("image/"))) {
            return@withContext Result.failure(IllegalArgumentException("Solo PDF o imágenes"))
        }
        if (declaredSize > MAX_BYTES) {
            return@withContext Result.failure(IllegalArgumentException("El archivo pesa más de 25 MB"))
        }
        val ext = when {
            mime == "application/pdf" -> ".pdf"
            mime == "image/png" -> ".png"
            mime == "image/webp" -> ".webp"
            else -> ".jpg"
        }
        val target = File(dir, UUID.randomUUID().toString() + ext)
        try {
            val input = resolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("No pude leer el archivo"))
            var total = 0L
            input.use { src ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = src.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) {
                            target.delete()
                            return@withContext Result.failure(IllegalArgumentException("El archivo pesa más de 25 MB"))
                        }
                        out.write(buffer, 0, n)
                    }
                }
            }
            val name = displayName.ifBlank { "Archivo$ext" }
            Result.success(StoredFile(target.name, name, mime, total))
        } catch (e: Exception) {
            target.delete()
            Result.failure(e)
        }
    }

    private fun guessMime(name: String): String? {
        val n = name.lowercase()
        return when {
            n.endsWith(".pdf") -> "application/pdf"
            n.endsWith(".png") -> "image/png"
            n.endsWith(".webp") -> "image/webp"
            n.endsWith(".jpg") || n.endsWith(".jpeg") -> "image/jpeg"
            else -> null
        }
    }

    fun file(fileName: String): File = File(dir, File(fileName).name)

    fun delete(names: Collection<String>) {
        for (n in names) runCatching { file(n).delete() }
    }

    /** Borra archivos huérfanos (que no están en [keep]) con más de [olderThanMs] de antigüedad. */
    fun sweep(keep: Set<String>, olderThanMs: Long = 24 * 3600_000L) {
        val limit = System.currentTimeMillis() - olderThanMs
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.name !in keep && f.lastModified() < limit) runCatching { f.delete() }
        }
    }

    fun openIntent(a: Attachment): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file(a.fileName))
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, a.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    companion object {
        const val MAX_BYTES = 25L * 1024 * 1024
    }
}
