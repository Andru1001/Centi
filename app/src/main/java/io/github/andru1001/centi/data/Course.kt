package io.github.andru1001.centi.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "courses", indices = [Index("cycleId")])
data class Course(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cycleId: Long,
    val name: String,
    val shortName: String,

    val code: String,
    val credits: Int,

    val colorIndex: Int,
    val createdAt: Long,

    @ColumnInfo(defaultValue = "''") val scheduleName: String = "",
)

fun Course.ref(): CourseRef = CourseRef(id, name, shortName, code, credits, scheduleName)
