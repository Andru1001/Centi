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
    // Serializa completar/deshacer para que "Deshacer" nunca se adelante al borrado.
    private val mutex = Mutex()

    fun observeAll(): Flow<List<Event>> = dao.observeAll()

    fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<Event>> =
        dao.observeBetween(start.toEpochDay(), end.toEpochDay())

    suspend fun getById(id: Long): Event? = dao.getById(id)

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

    suspend fun delete(event: Event) {
        scheduler.cancel(event.id)
        dao.delete(event)
    }

    /** Completar = borrar (con opción de deshacer mediante [restore]). */
    suspend fun complete(event: Event) = mutex.withLock { delete(event) }

    /** Desde la acción de la notificación, donde solo se conoce el id. */
    suspend fun deleteById(id: Long) = mutex.withLock {
        scheduler.cancel(id)
        dao.deleteById(id)
    }

    /** Reinserta la tarea con el mismo id y reprograma sus recordatorios. */
    suspend fun restore(event: Event) = mutex.withLock {
        dao.upsert(event)
        scheduler.schedule(event)
    }

    suspend fun rescheduleAll() {
        scheduler.rescheduleAll(dao.getAll())
    }
}
