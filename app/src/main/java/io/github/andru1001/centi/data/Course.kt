package io.github.andru1001.centi.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "courses", indices = [Index("cycleId")])
data class Course(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cycleId: Long,
    val name: String,
    val shortName: String,
    /** "" si no hay. */
    val code: String,
    val credits: Int,
    /** 0..7, índice de la paleta de cursos. */
    val colorIndex: Int,
    val createdAt: Long,
)
