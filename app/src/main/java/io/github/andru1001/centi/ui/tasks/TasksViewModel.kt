package io.github.andru1001.centi.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.academic.Eval
import io.github.andru1001.centi.academic.GradeMath
import io.github.andru1001.centi.centi.CourseRisk
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseRepository
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventRepository
import io.github.andru1001.centi.data.SubtaskCount
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.settings.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalDateTime

/** Estado compartido por las pestañas Inicio y Todas. */
data class TasksUi(
    /** Pendientes ordenadas por fecha y hora (las vencidas primero). */
    val pending: List<Event> = emptyList(),
    /** Hechas, de la más reciente a la más antigua. */
    val done: List<Event> = emptyList(),
    val courses: Map<Long, Course> = emptyMap(),
    val cycle: Cycle? = null,
    val doneInCycle: Int = 0,
    val today: LocalDate = LocalDate.now(),
    val now: LocalDateTime = LocalDateTime.now(),
    val risks: List<CourseRisk> = emptyList(),
    /** Progreso de pasos por tarea (solo las que tienen pasos). */
    val subtaskProgress: Map<Long, SubtaskCount> = emptyMap(),
)

/** Cursos del ciclo con nota pendiente y `13 < necesita <= 20`. */
fun computeRisks(courses: Collection<Course>, events: List<Event>, cycle: Cycle?): List<CourseRisk> {
    if (cycle == null) return emptyList()
    return courses.filter { it.cycleId == cycle.id }.mapNotNull { course ->
        val evals = events
            .filter { it.courseId == course.id && it.type.isAcademic && it.valueKind == ValueKind.PERCENT && it.value != null }
            .map { Eval(it.value ?: 0.0, it.grade) }
        val needed = GradeMath.course(evals).needed
        if (needed != null && needed > 13.0 && needed <= 20.0) CourseRisk(course.shortName, needed) else null
    }
}

class TasksViewModel(
    private val repository: EventRepository,
    courseRepository: CourseRepository,
    private val settings: AppSettings,
) : ViewModel() {

    private val clock = MutableStateFlow(LocalDateTime.now())

    val ui: StateFlow<TasksUi> = combine(
        repository.observeAll(),
        courseRepository.observeAllCourses(),
        courseRepository.observeCurrentCycle(),
        clock,
        repository.observeSubtaskCounts(),
    ) { events, courses, cycle, now, counts ->
        val byId = courses.associateBy { it.id }
        TasksUi(
            pending = events.filter { !it.isDone },
            done = events.filter { it.isDone }.sortedByDescending { it.completedAt ?: 0L },
            courses = byId,
            cycle = cycle,
            doneInCycle = doneInCycleCount(events, cycle),
            today = now.toLocalDate(),
            now = now,
            risks = computeRisks(courses, events, cycle),
            subtaskProgress = counts.associateBy { it.eventId },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUi())

    /** Día hasta el que Centi se calla (epochDay), o null. */
    val centiHiddenUntil: StateFlow<Long?> = settings.centiHiddenUntil

    fun refreshToday() {
        clock.value = LocalDateTime.now()
    }

    /** "Confirmar fecha": la fecha elegida deja de ser estimada (se conserva la hora). */
    fun confirmDate(event: Event, date: LocalDate) {
        viewModelScope.launch {
            repository.save(event.copy(dueDateEpochDay = date.toEpochDay(), dateEstimated = false))
        }
    }

    fun hideCentiUntilTomorrow(today: LocalDate) {
        settings.setCentiHiddenUntil(today.toEpochDay())
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                TasksViewModel(container.repository, container.courseRepository, container.settings)
            }
        }
    }
}
