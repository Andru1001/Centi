package io.github.andru1001.centi.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(
    tableName = "events",
    indices = [Index("dueDateEpochDay"), Index("courseId"), Index("status")],
)
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: EventType,

    val subject: String = "",
    val dueDateEpochDay: Long,
    val dueMinuteOfDay: Int,
    val notes: String,
    val valueKind: ValueKind = ValueKind.NONE,
    val value: Double? = null,

    val valueOf: String = "",
    val createdAt: Long,

    val courseId: Long? = null,
    @ColumnInfo(defaultValue = "'PENDING'") val status: EventStatus = EventStatus.PENDING,
    val completedAt: Long? = null,
    val grade: Double? = null,
    @ColumnInfo(defaultValue = "0") val dateEstimated: Boolean = false,

    val week: Int? = null,

    @ColumnInfo(defaultValue = "''") val modality: String = "",

    val syllabusNumber: Int? = null,

    @ColumnInfo(defaultValue = "'AUTO'") val dateRule: DateRule = DateRule.AUTO,

    @ColumnInfo(defaultValue = "'NONE'") val partsMode: PartsMode = PartsMode.NONE,
) {
    val dueDate: LocalDate get() = LocalDate.ofEpochDay(dueDateEpochDay)
    val isDone: Boolean get() = status == EventStatus.DONE
}
