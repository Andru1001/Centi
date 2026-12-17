package io.github.andru1001.centi.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses WHERE cycleId = :cycleId ORDER BY createdAt, id")
    fun observeByCycle(cycleId: Long): Flow<List<Course>>

    @Query("SELECT * FROM courses ORDER BY createdAt, id")
    fun observeAll(): Flow<List<Course>>

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getById(id: Long): Course?

    @Query("SELECT * FROM courses WHERE cycleId = :cycleId ORDER BY createdAt, id")
    suspend fun getByCycle(cycleId: Long): List<Course>

    @Insert
    suspend fun insert(course: Course): Long

    @Update
    suspend fun update(course: Course)

    @Delete
    suspend fun delete(course: Course)
}
