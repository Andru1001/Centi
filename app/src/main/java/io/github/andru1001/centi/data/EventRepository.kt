package io.github.andru1001.centi.data

import androidx.room.withTransaction
import io.github.andru1001.centi.academic.DateChange
import io.github.andru1001.centi.academic.PartInput
import io.github.andru1001.centi.academic.PartsMath
import io.github.andru1001.centi.files.AttachmentStore
import io.github.andru1001.centi.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

class EventRepository(
    private val db: AppDatabase,
    private val dao: EventDao,
    private val subtaskDao: SubtaskDao,
    private val attachmentDao: AttachmentDao,
    private val partDao: GradePartDao,
    private val store: AttachmentStore,
    private val scheduler: ReminderScheduler,
) {

    private val mutex = Mutex()

    fun observeAll(): Flow<List<Event>> = dao.observeAll()

    fun observeAllWithParts(): Flow<Pair<List<Event>, Map<Long, List<GradePart>>>> =
        combine(dao.observeAll(), partDao.observeAll()) { e, p -> e to p.groupBy { it.eventId } }

    fun observeParts(eventId: Long): Flow<List<GradePart>> = partDao.observeByEvent(eventId)

    suspend fun getParts(eventId: Long): List<GradePart> = partDao.getByEvent(eventId)

    suspend fun setPartScores(eventId: Long, scores: Map<Long, Double?>) {
        db.withTransaction {
            scores.forEach { (id, score) -> partDao.setScore(id, score) }
            val e = dao.getById(eventId) ?: return@withTransaction
            val parts = partDao.getByEvent(eventId).map { PartInput(it.name, it.weight, it.score) }
            dao.setGrade(eventId, PartsMath.result(e.partsMode, parts).final)
        }
    }

    fun observePendingBetween(start: LocalDate, end: LocalDate): Flow<List<Event>> =
        dao.observePendingBetween(start.toEpochDay(), end.toEpochDay())

    suspend fun getById(id: Long): Event? = dao.getById(id)

    suspend fun getByCourse(courseId: Long): List<Event> = dao.getByCourse(courseId)

    suspend fun save(event: Event): Long {
        val id = if (event.id == 0L) {
            dao.insert(event)
        } else {
            dao.update(event)
            event.id
        }
        scheduler.schedule(event.copy(id = id))
        return id
    }

    suspend fun saveWithExtras(
        event: Event,
        steps: List<SubtaskDraft>,
        files: AttachmentChanges,
        parts: List<PartValue> = emptyList(),
    ): Long {
        var removedNames: List<String> = emptyList()
        val id = db.withTransaction {
            val id = if (event.id == 0L) {
                dao.insert(event)
            } else {
                dao.update(event)
                event.id
            }
            val existing = subtaskDao.getByEvent(id)
            val keep = steps.mapNotNull { it.id }.toSet()
            val gone = existing.filter { it.id !in keep }
            if (gone.isNotEmpty()) subtaskDao.delete(gone)
            val now = System.currentTimeMillis()
            steps.forEachIndexed { index, step ->
                val old = step.id?.let { sid -> existing.firstOrNull { it.id == sid } }
                if (old != null) {
                    subtaskDao.update(
                        old.copy(title = step.title, done = step.done, position = index, points = step.points),
                    )
                } else {
                    subtaskDao.insert(
                        Subtask(
                            eventId = id, title = step.title, done = step.done,
                            position = index, points = step.points, createdAt = now,
                        ),
                    )
                }
            }
            partDao.deleteByEvent(id)
            if (event.partsMode != PartsMode.NONE) {
                partDao.insertAll(
                    parts.mapIndexed { i, p ->
                        GradePart(eventId = id, position = i, name = p.name, weight = p.weight, score = p.score)
                    },
                )
            }
            val removed = attachmentDao.getByEvent(id).filter { it.id in files.removedIds }
            removed.forEach { attachmentDao.deleteById(it.id) }
            removedNames = removed.map { it.fileName }
            files.added.forEach { f ->
                attachmentDao.insert(
                    Attachment(
                        eventId = id, courseId = null, kind = AttachmentKind.FILE,
                        displayName = f.displayName, mimeType = f.mimeType, fileName = f.fileName,
                        sizeBytes = f.sizeBytes, createdAt = now,
                    ),
                )
            }
            id
        }
        scheduler.schedule(event.copy(id = id))
        store.delete(removedNames)
        return id
    }

    fun observeSubtaskCounts(): Flow<List<SubtaskCount>> = subtaskDao.observeCounts()
    fun observeSubtasks(eventId: Long): Flow<List<Subtask>> = subtaskDao.observeByEvent(eventId)
    suspend fun getSubtasks(eventId: Long): List<Subtask> = subtaskDao.getByEvent(eventId)
    suspend fun setSubtaskDone(id: Long, done: Boolean) = subtaskDao.setDone(id, done)
    fun observeAttachments(eventId: Long): Flow<List<Attachment>> = attachmentDao.observeByEvent(eventId)
    suspend fun getAttachments(eventId: Long): List<Attachment> = attachmentDao.getByEvent(eventId)

    suspend fun delete(event: Event) {
        scheduler.cancel(event.id)
        val names = db.withTransaction {
            val n = attachmentDao.getByEvent(event.id).map { it.fileName }
            subtaskDao.deleteByEvent(event.id)
            partDao.deleteByEvent(event.id)
            attachmentDao.deleteByEvent(event.id)
            dao.delete(event)
            n
        }
        store.delete(names)
    }

    suspend fun markDone(event: Event) = mutex.withLock {
        scheduler.cancel(event.id)
        dao.markDone(event.id, System.currentTimeMillis())
    }

    suspend fun markDoneById(id: Long) = mutex.withLock {
        scheduler.cancel(id)
        dao.markDone(id, System.currentTimeMillis())
    }

    suspend fun undoDone(original: Event) = mutex.withLock {
        dao.markPending(original.id, original.grade)
        scheduler.schedule(original.copy(status = EventStatus.PENDING, completedAt = null))
    }

    suspend fun setGrade(id: Long, grade: Double?) = dao.setGrade(id, grade)

    suspend fun insertAll(events: List<Event>): List<Long> {
        val ids = dao.insertAll(events)
        events.zip(ids).forEach { (e, id) -> scheduler.schedule(e.copy(id = id)) }
        return ids
    }

    suspend fun getEstimatedPending(courseId: Long): List<Event> = dao.getEstimatedPending(courseId)

    suspend fun applyDateChanges(changes: List<DateChange>): Int {
        var n = 0
        for (c in changes) {
            val e = dao.getById(c.id) ?: continue
            if (e.isDone || !e.dateEstimated) continue
            save(e.copy(dueDateEpochDay = c.date.toEpochDay(), dueMinuteOfDay = c.minuteOfDay))
            n++
        }
        return n
    }

    suspend fun rescheduleAll() {
        scheduler.rescheduleAll(dao.getAllPending())
    }
}
