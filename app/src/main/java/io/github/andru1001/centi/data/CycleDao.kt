package io.github.andru1001.centi.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CycleDao {
    @Query("SELECT * FROM cycles ORDER BY startEpochDay DESC")
    fun observeAll(): Flow<List<Cycle>>

    @Query("SELECT * FROM cycles WHERE isCurrent = 1 LIMIT 1")
    fun observeCurrent(): Flow<Cycle?>

    @Query("SELECT * FROM cycles WHERE isCurrent = 1 LIMIT 1")
    suspend fun getCurrent(): Cycle?

    @Insert
    suspend fun insert(cycle: Cycle): Long

    @Update
    suspend fun update(cycle: Cycle)

    @Query("UPDATE cycles SET isCurrent = CASE WHEN id = :id THEN 1 ELSE 0 END")
    suspend fun setCurrent(id: Long)
}
