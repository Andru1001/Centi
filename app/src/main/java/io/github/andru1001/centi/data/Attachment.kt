package io.github.andru1001.centi.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "attachments", indices = [Index("eventId"), Index("courseId")])
data class Attachment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Exactamente uno de eventId/courseId no es null. */
    val eventId: Long?,
    val courseId: Long?,
    val kind: AttachmentKind,
    val displayName: String,
    val mimeType: String,
    /** Nombre interno en filesDir/attachments/ ("<uuid>.pdf"). */
    val fileName: String,
    val sizeBytes: Long,
    val createdAt: Long,
)
