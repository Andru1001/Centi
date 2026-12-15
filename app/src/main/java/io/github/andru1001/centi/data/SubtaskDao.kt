package io.github.andru1001.centi.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubtaskDao {
    @Query("SELECT * FROM subtasks WHERE eventId = :eventId ORDER BY position, id")
    fun observeByEvent(eventId: Long): Flow<List<Subtask>>

    @Query("SELECT * FROM subtasks WHERE eventId = :eventId ORDER BY position, id")
    suspend fun getByEvent(eventId: Long): List<Subtask>

    @Query("SELECT eventId, COUNT(*) AS total, SUM(done) AS done FROM subtasks GROUP BY eventId")
    fun observeCounts(): Flow<List<SubtaskCount>>

    @Insert
    suspend fun insert(s: Subtask): Long

    @Update
    suspend fun update(s: Subtask)

    @Delete
    suspend fun delete(list: List<Subtask>)

    @Query("UPDATE subtasks SET done = :done WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean)

    @Query("DELETE FROM subtasks WHERE eventId = :eventId")
    suspend fun deleteByEvent(eventId: Long)
}
