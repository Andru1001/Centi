package io.github.andru1001.centi.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "class_sessions", indices = [Index("courseId")])
data class ClassSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,

    val dayOfWeek: Int,

    val startMinute: Int,

    val endMinute: Int,

    val room: String,
)
