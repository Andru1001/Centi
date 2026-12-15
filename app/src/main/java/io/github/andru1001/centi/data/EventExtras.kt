package io.github.andru1001.centi.data

import io.github.andru1001.centi.files.StoredFile

/** Paso en edición. [key] es el id real o un número negativo local mientras no se guarda. */
data class SubtaskDraft(
    val key: Long,
    val id: Long?,
    val title: String,
    val done: Boolean,
    val points: Double?,
)

/** Archivo en edición: ya guardado ([id] != null) o copiado a la app pero sin guardar la tarea. */
data class AttachmentDraft(
    val key: Long,
    val id: Long?,
    val stored: StoredFile,
    val isNew: Boolean,
)

/** Cambios de archivos al guardar: nuevos (ya copiados) y filas quitadas. */
data class AttachmentChanges(
    val added: List<StoredFile> = emptyList(),
    val removedIds: List<Long> = emptyList(),
)
