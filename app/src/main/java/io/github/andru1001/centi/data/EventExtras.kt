package io.github.andru1001.centi.data

import io.github.andru1001.centi.files.StoredFile

data class SubtaskDraft(
    val key: Long,
    val id: Long?,
    val title: String,
    val done: Boolean,
    val points: Double?,
)

data class PartValue(
    val name: String,
    val weight: Double,
    val score: Double?,
)

data class PartDraft(
    val key: Long,
    val name: String,
    val amountText: String,
    val scoreText: String,
)

data class AttachmentDraft(
    val key: Long,
    val id: Long?,
    val stored: StoredFile,
    val isNew: Boolean,
)

data class AttachmentChanges(
    val added: List<StoredFile> = emptyList(),
    val removedIds: List<Long> = emptyList(),
)
