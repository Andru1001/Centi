package io.github.andru1001.centi.data

import io.github.andru1001.centi.reminders.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Único punto de escritura: guarda y programa/cancela recordatorios. */
class EventRepository(
    private val dao: EventDao,
    private val scheduler: ReminderScheduler,
) {
    fun observeUpcoming(today: LocalDate): Flow<List<Event>> = dao.observeUpcoming(today.toEpochDay())

    fun observeBetween(start: LocalDate, end: LocalDate): Flow<List<Event>> =
        dao.observeBetween(start.toEpochDay(), end.toEpochDay())

    fun observeById(id: Long): Flow<Event?> = dao.observeById(id)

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

    suspend fun setCompleted(id: Long, done: Boolean) {
        dao.setCompleted(id, done)
        if (done) {
            scheduler.cancel(id)
        } else {
            dao.getById(id)?.let { scheduler.schedule(it) }
        }
    }

    suspend fun rescheduleAll() {
        scheduler.rescheduleAll(dao.getPendingFrom(LocalDate.now().toEpochDay()))
    }
}
