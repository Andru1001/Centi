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
    /** Legado v1 ("materia"): ya no se muestra ni se edita. */
    val subject: String = "",
    val dueDateEpochDay: Long,
    val dueMinuteOfDay: Int,
    val notes: String,
    val valueKind: ValueKind = ValueKind.NONE,
    val value: Double? = null,
    /** Sobre qué se aplica el valor ("de la nota de EVC", "del examen 2"); puede estar vacío. */
    val valueOf: String = "",
    val createdAt: Long,
    // --- columnas añadidas en la versión 2 de la base
    val courseId: Long? = null,
    @ColumnInfo(defaultValue = "'PENDING'") val status: EventStatus = EventStatus.PENDING,
    val completedAt: Long? = null,
    val grade: Double? = null,
    @ColumnInfo(defaultValue = "0") val dateEstimated: Boolean = false,
    /** Semana del sílabo (si se importó). */
    val week: Int? = null,
    /** "grupal", "individual", "60% grupal, 40% individual" o "". */
    @ColumnInfo(defaultValue = "''") val modality: String = "",
    /** N.º de la fila del sílabo, para detectar duplicados. */
    val syllabusNumber: Int? = null,
    // --- columna añadida en la versión 3 de la base
    @ColumnInfo(defaultValue = "'AUTO'") val dateRule: DateRule = DateRule.AUTO,
) {
    val dueDate: LocalDate get() = LocalDate.ofEpochDay(dueDateEpochDay)
    val isDone: Boolean get() = status == EventStatus.DONE
}
