package io.github.andru1001.centi.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "events", indices = [Index("dueDateEpochDay")])
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: EventType,
    val subject: String,
    val dueDateEpochDay: Long,
    val dueMinuteOfDay: Int,
    val notes: String,
    val completed: Boolean = false,
    val createdAt: Long,
) {
    val dueDate: LocalDate get() = LocalDate.ofEpochDay(dueDateEpochDay)
}
