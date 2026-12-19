package io.github.andru1001.centi.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GradePartDao {
    @Query("SELECT * FROM grade_parts ORDER BY eventId, position, id")
    fun observeAll(): Flow<List<GradePart>>

    @Query("SELECT * FROM grade_parts WHERE eventId = :eventId ORDER BY position, id")
    fun observeByEvent(eventId: Long): Flow<List<GradePart>>

    @Query("SELECT * FROM grade_parts WHERE eventId = :eventId ORDER BY position, id")
    suspend fun getByEvent(eventId: Long): List<GradePart>

    @Insert
    suspend fun insertAll(list: List<GradePart>)

    @Query("DELETE FROM grade_parts WHERE eventId = :eventId")
    suspend fun deleteByEvent(eventId: Long)

    @Query("UPDATE grade_parts SET score = :score WHERE id = :id")
    suspend fun setScore(id: Long, score: Double?)
}
