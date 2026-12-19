package io.github.andru1001.centi.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [Event::class, Course::class, Cycle::class, ClassSession::class, Subtask::class, Attachment::class, GradePart::class], version = 4, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
    abstract fun courseDao(): CourseDao
    abstract fun cycleDao(): CycleDao
    abstract fun classSessionDao(): ClassSessionDao
    abstract fun subtaskDao(): SubtaskDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun gradePartDao(): GradePartDao
}
