package io.github.andru1001.centi.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "subtasks", indices = [Index("eventId")])
data class Subtask(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val title: String,
    val done: Boolean,
    val position: Int,
    /** "Póster 8 p." → 8.0; no cuenta para la nota. */
    val points: Double?,
    val createdAt: Long,
)

/** Resultado de consulta, no entidad. */
data class SubtaskCount(val eventId: Long, val total: Int, val done: Int)
