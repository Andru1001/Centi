package io.github.andru1001.centi.data

import androidx.room.withTransaction
import io.github.andru1001.centi.files.AttachmentStore
import io.github.andru1001.centi.files.StoredFile
import kotlinx.coroutines.flow.Flow

class CourseRepository(
    private val db: AppDatabase,
    private val courseDao: CourseDao,
    private val cycleDao: CycleDao,
    private val eventDao: EventDao,
    private val sessionDao: ClassSessionDao,
    private val attachmentDao: AttachmentDao,
    private val store: AttachmentStore,
) {
    fun observeCycles(): Flow<List<Cycle>> = cycleDao.observeAll()
    fun observeCurrentCycle(): Flow<Cycle?> = cycleDao.observeCurrent()
    suspend fun getCurrentCycle(): Cycle? = cycleDao.getCurrent()

    suspend fun saveCycle(c: Cycle): Long =
        if (c.id == 0L) cycleDao.insert(c) else { cycleDao.update(c); c.id }

    suspend fun setCurrentCycle(id: Long) = cycleDao.setCurrent(id)

    fun observeCourses(cycleId: Long): Flow<List<Course>> = courseDao.observeByCycle(cycleId)
    fun observeAllCourses(): Flow<List<Course>> = courseDao.observeAll()
    suspend fun getCourse(id: Long): Course? = courseDao.getById(id)
    suspend fun getCourses(cycleId: Long): List<Course> = courseDao.getByCycle(cycleId)

    suspend fun saveCourse(c: Course): Long =
        if (c.id == 0L) courseDao.insert(c) else { courseDao.update(c); c.id }

    suspend fun deleteCourse(c: Course) {
        val names = db.withTransaction {
            eventDao.detachCourse(c.id)
            sessionDao.deleteByCourse(c.id)
            val n = attachmentDao.getByCourse(c.id).map { it.fileName }
            attachmentDao.deleteByCourse(c.id)
            courseDao.delete(c)
            n
        }
        store.delete(names)
    }

    suspend fun <T> inTransaction(block: suspend () -> T): T = db.withTransaction { block() }

    fun observeSessions(courseId: Long): Flow<List<ClassSession>> = sessionDao.observeByCourse(courseId)
    suspend fun getSessions(courseId: Long): List<ClassSession> = sessionDao.getByCourse(courseId)
    fun observeAllSessions(): Flow<List<ClassSession>> = sessionDao.observeAll()

    suspend fun saveSession(s: ClassSession): Long =
        if (s.id == 0L) sessionDao.insert(s) else { sessionDao.update(s); s.id }

    suspend fun deleteSession(s: ClassSession) = sessionDao.delete(s)

    suspend fun replaceSessions(courseId: Long, list: List<ClassSession>) = db.withTransaction {
        sessionDao.deleteByCourse(courseId)
        sessionDao.insertAll(list.map { it.copy(id = 0, courseId = courseId) })
    }

    fun observeCourseAttachments(courseId: Long): Flow<List<Attachment>> = attachmentDao.observeByCourse(courseId)

    suspend fun setSyllabus(courseId: Long, stored: StoredFile) {
        val old = db.withTransaction {
            val previous = attachmentDao.getByCourse(courseId).filter { it.kind == AttachmentKind.SYLLABUS }
            previous.forEach { attachmentDao.deleteById(it.id) }
            attachmentDao.insert(
                Attachment(
                    eventId = null, courseId = courseId, kind = AttachmentKind.SYLLABUS,
                    displayName = stored.displayName, mimeType = stored.mimeType, fileName = stored.fileName,
                    sizeBytes = stored.sizeBytes, createdAt = System.currentTimeMillis(),
                ),
            )
            previous.map { it.fileName }
        }
        store.delete(old)
    }

    suspend fun removeAttachment(a: Attachment) {
        attachmentDao.deleteById(a.id)
        store.delete(listOf(a.fileName))
    }

    suspend fun mergeCourses(keepId: Long, otherId: Long): Course? = db.withTransaction {
        if (keepId == otherId) return@withTransaction null
        val keep = courseDao.getById(keepId) ?: return@withTransaction null
        val other = courseDao.getById(otherId) ?: return@withTransaction null
        if (keep.cycleId != other.cycleId) return@withTransaction null
        val m = CourseMerge.merge(keep.ref(), other.ref())
        eventDao.moveCourse(otherId, keepId)
        sessionDao.deleteDuplicates(otherId, keepId)
        sessionDao.moveCourse(otherId, keepId)
        attachmentDao.moveCourse(otherId, keepId)
        courseDao.delete(other)
        val updated = keep.copy(
            name = m.name,
            shortName = m.shortName,
            code = m.code,
            credits = m.credits,
            scheduleName = m.scheduleName,
        )
        courseDao.update(updated)
        updated
    }
}
