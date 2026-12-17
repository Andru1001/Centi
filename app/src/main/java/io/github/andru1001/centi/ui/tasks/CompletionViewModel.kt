package io.github.andru1001.centi.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.academic.CycleMath
import io.github.andru1001.centi.data.CourseRepository
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.GradePart
import io.github.andru1001.centi.data.EventRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

data class Celebration(val eventId: Long, val doneAfter: Int)

fun doneInCycleCount(events: List<Event>, cycle: Cycle?, zone: ZoneId = ZoneId.systemDefault()): Int {
    if (cycle == null) return 0
    val window = CycleMath.doneWindow(cycle.startEpochDay, cycle.weeks)
    return events.count { e ->
        val at = e.completedAt
        e.isDone && at != null &&
            Instant.ofEpochMilli(at).atZone(zone).toLocalDate().let { it >= window.start && it <= window.endInclusive }
    }
}

class CompletionViewModel(
    private val repository: EventRepository,
    courseRepository: CourseRepository,
    private val appScope: CoroutineScope,
) : ViewModel() {

    val doneInCycle: StateFlow<Int> = combine(repository.observeAll(), courseRepository.observeCurrentCycle()) { events, cycle ->
        doneInCycleCount(events, cycle)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val _celebration = MutableStateFlow<Celebration?>(null)
    val celebration: StateFlow<Celebration?> = _celebration

    val gradePrompt = MutableStateFlow<Event?>(null)

    fun complete(event: Event) {
        appScope.launch { repository.markDone(event) }
        _celebration.value = Celebration(event.id, doneInCycle.value + 1)
        viewModelScope.launch {
            delay(8_000)
            if (_celebration.value?.eventId == event.id) _celebration.value = null
        }
    }

    fun undo(event: Event) {
        appScope.launch { repository.undoDone(event) }
        if (_celebration.value?.eventId == event.id) _celebration.value = null
        if (gradePrompt.value?.id == event.id) gradePrompt.value = null
    }

    fun parts(eventId: Long): Flow<List<GradePart>> = repository.observeParts(eventId)

    fun setPartScores(eventId: Long, scores: Map<Long, Double?>) {
        appScope.launch { repository.setPartScores(eventId, scores) }
    }

    fun setGrade(id: Long, grade: Double?) {
        appScope.launch { repository.setGrade(id, grade) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                CompletionViewModel(container.repository, container.courseRepository, container.applicationScope)
            }
        }
    }
}
