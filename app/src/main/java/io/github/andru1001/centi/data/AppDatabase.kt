package io.github.andru1001.centi.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [Event::class, Course::class, Cycle::class], version = 2, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
    abstract fun courseDao(): CourseDao
    abstract fun cycleDao(): CycleDao
}
