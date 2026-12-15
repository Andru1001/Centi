package io.github.andru1001.centi.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Query("SELECT * FROM events WHERE dueDateEpochDay >= :today OR completed = 0 ORDER BY dueDateEpochDay, dueMinuteOfDay")
    fun observeUpcoming(today: Long): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE dueDateEpochDay BETWEEN :start AND :end ORDER BY dueDateEpochDay, dueMinuteOfDay")
    fun observeBetween(start: Long, end: Long): Flow<List<Event>>

    @Query("SELECT * FROM events WHERE id = :id")
    fun observeById(id: Long): Flow<Event?>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getById(id: Long): Event?

    @Query("SELECT * FROM events WHERE completed = 0 AND dueDateEpochDay >= :today")
    suspend fun getPendingFrom(today: Long): List<Event>

    @Insert
    suspend fun insert(event: Event): Long

    @Update
    suspend fun update(event: Event)

    @Delete
    suspend fun delete(event: Event)

    @Query("UPDATE events SET completed = :done WHERE id = :id")
    suspend fun setCompleted(id: Long, done: Boolean)
}
