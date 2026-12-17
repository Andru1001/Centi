package io.github.andru1001.centi.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cycles")
data class Cycle(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,

    val startEpochDay: Long,
    val weeks: Int,
    val isCurrent: Boolean,
)
