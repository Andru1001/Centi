package io.github.andru1001.centi.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "grade_parts",
    foreignKeys = [
        ForeignKey(entity = Event::class, parentColumns = ["id"], childColumns = ["eventId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("eventId")],
)
data class GradePart(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val position: Int,
    val name: String,
    val weight: Double,
    val score: Double?,
)
