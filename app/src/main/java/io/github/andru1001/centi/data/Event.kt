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
    val valueKind: ValueKind = ValueKind.NONE,
    val value: Double? = null,
    /** Sobre qué se aplica el valor ("nota de EVC", "Examen parcial"); puede estar vacío. */
    val valueOf: String = "",
    val createdAt: Long,
) {
    val dueDate: LocalDate get() = LocalDate.ofEpochDay(dueDateEpochDay)
}
