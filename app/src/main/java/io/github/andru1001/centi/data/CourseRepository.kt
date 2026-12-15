package io.github.andru1001.centi.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class CourseRepository(
    private val db: AppDatabase,
    private val courseDao: CourseDao,
    private val cycleDao: CycleDao,
    private val eventDao: EventDao,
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

    /** Sus tareas quedan sin curso. */
    suspend fun deleteCourse(c: Course) = db.withTransaction {
        eventDao.detachCourse(c.id)
        courseDao.delete(c)
    }

    suspend fun findMatch(cycleId: Long, name: String, code: String): Course? {
        val key = CourseNames.key(name)
        return courseDao.getByCycle(cycleId).firstOrNull {
            (code.isNotBlank() && it.code == code) || CourseNames.key(it.name) == key
        }
    }
}
