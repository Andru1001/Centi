package io.github.andru1001.centi.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY dueDateEpochDay, dueMinuteOfDay")
    fun observeAll(): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE status = 'PENDING' AND dueDateEpochDay BETWEEN :start AND :end ORDER BY dueDateEpochDay, dueMinuteOfDay")
    fun observePendingBetween(start: Long, end: Long): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getById(id: Long): Event?

    @Query("SELECT * FROM events WHERE status = 'PENDING'")
    suspend fun getAllPending(): List<Event>

    @Query("SELECT * FROM events WHERE courseId = :courseId")
    suspend fun getByCourse(courseId: Long): List<Event>

    @Query("SELECT * FROM events WHERE courseId = :courseId AND status = 'PENDING' AND dateEstimated = 1 AND week IS NOT NULL")
    suspend fun getEstimatedPending(courseId: Long): List<Event>

    @Insert
    suspend fun insert(event: Event): Long

    @Insert
    suspend fun insertAll(events: List<Event>): List<Long>

    @Update
    suspend fun update(event: Event)

    @Delete
    suspend fun delete(event: Event)

    @Query("UPDATE events SET status = 'DONE', completedAt = :now WHERE id = :id")
    suspend fun markDone(id: Long, now: Long)

    @Query("UPDATE events SET status = 'PENDING', completedAt = NULL, grade = :grade WHERE id = :id")
    suspend fun markPending(id: Long, grade: Double?)

    @Query("UPDATE events SET grade = :grade WHERE id = :id")
    suspend fun setGrade(id: Long, grade: Double?)

    @Query("UPDATE events SET courseId = NULL WHERE courseId = :courseId")
    suspend fun detachCourse(courseId: Long)

    @Query("UPDATE events SET courseId = :to WHERE courseId = :from")
    suspend fun moveCourse(from: Long, to: Long)
}
