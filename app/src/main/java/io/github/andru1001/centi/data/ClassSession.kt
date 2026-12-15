package io.github.andru1001.centi.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "class_sessions", indices = [Index("courseId")])
data class ClassSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    /** 1 = lunes … 7 = domingo. */
    val dayOfWeek: Int,
    /** Minutos desde las 0:00. */
    val startMinute: Int,
    /** Máximo 1439. */
    val endMinute: Int,
    /** "O2-504", "Virtual 59" o "". */
    val room: String,
)
