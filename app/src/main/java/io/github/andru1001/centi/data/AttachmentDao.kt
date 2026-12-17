package io.github.andru1001.centi.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE eventId = :eventId ORDER BY createdAt, id")
    fun observeByEvent(eventId: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachments WHERE courseId = :courseId ORDER BY createdAt, id")
    fun observeByCourse(courseId: Long): Flow<List<Attachment>>

    @Query("SELECT * FROM attachments WHERE eventId = :eventId ORDER BY createdAt, id")
    suspend fun getByEvent(eventId: Long): List<Attachment>

    @Query("SELECT * FROM attachments WHERE courseId = :courseId ORDER BY createdAt, id")
    suspend fun getByCourse(courseId: Long): List<Attachment>

    @Query("SELECT fileName FROM attachments")
    suspend fun getAllFileNames(): List<String>

    @Insert
    suspend fun insert(a: Attachment): Long

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM attachments WHERE eventId = :eventId")
    suspend fun deleteByEvent(eventId: Long)

    @Query("DELETE FROM attachments WHERE courseId = :courseId")
    suspend fun deleteByCourse(courseId: Long)

    @Query("UPDATE attachments SET courseId = :to WHERE courseId = :from")
    suspend fun moveCourse(from: Long, to: Long)
}
