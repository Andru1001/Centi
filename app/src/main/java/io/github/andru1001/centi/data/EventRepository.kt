package io.github.andru1001.centi.data

import io.github.andru1001.centi.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/** Único punto de escritura: guarda y programa/cancela recordatorios. */
class EventRepository(
    private val dao: EventDao,
    private val scheduler: ReminderScheduler,
) {
    // Serializa completar/deshacer para que "Deshacer" nunca se adelante a la marca.
    private val mutex = Mutex()

    fun observeAll(): Flow<List<Event>> = dao.observeAll()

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

    /** Borrado real: solo desde Editar. */
    suspend fun delete(event: Event) {
        scheduler.cancel(event.id)
        dao.delete(event)
    }

    /** Completar = HECHA con fecha; ya no se borra. */
    suspend fun markDone(event: Event) = mutex.withLock {
        scheduler.cancel(event.id)
        dao.markDone(event.id, System.currentTimeMillis())
    }

    /** Desde la acción de la notificación, donde solo se conoce el id. */
    suspend fun markDoneById(id: Long) = mutex.withLock {
        scheduler.cancel(id)
        dao.markDone(id, System.currentTimeMillis())
    }

    /** Deshacer: vuelve a pendiente (con la nota que tenía antes) y reprograma. */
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

    suspend fun rescheduleAll() {
        scheduler.rescheduleAll(dao.getAllPending())
    }
}
