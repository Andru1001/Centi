package io.github.andru1001.centi.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClassSessionDao {
    @Query("SELECT * FROM class_sessions ORDER BY dayOfWeek, startMinute")
    fun observeAll(): Flow<List<ClassSession>>

    @Query("SELECT * FROM class_sessions WHERE courseId = :courseId ORDER BY dayOfWeek, startMinute")
    fun observeByCourse(courseId: Long): Flow<List<ClassSession>>

    @Query("SELECT * FROM class_sessions WHERE courseId = :courseId ORDER BY dayOfWeek, startMinute")
    suspend fun getByCourse(courseId: Long): List<ClassSession>

    @Insert
    suspend fun insert(s: ClassSession): Long

    @Insert
    suspend fun insertAll(list: List<ClassSession>)

    @Update
    suspend fun update(s: ClassSession)

    @Delete
    suspend fun delete(s: ClassSession)

    @Query("DELETE FROM class_sessions WHERE courseId = :courseId")
    suspend fun deleteByCourse(courseId: Long)

    @Query("DELETE FROM class_sessions WHERE courseId = :from AND EXISTS (SELECT 1 FROM class_sessions AS k WHERE k.courseId = :to AND k.dayOfWeek = class_sessions.dayOfWeek AND k.startMinute = class_sessions.startMinute AND k.endMinute = class_sessions.endMinute)")
    suspend fun deleteDuplicates(from: Long, to: Long)

    @Query("UPDATE class_sessions SET courseId = :to WHERE courseId = :from")
    suspend fun moveCourse(from: Long, to: Long)
}
