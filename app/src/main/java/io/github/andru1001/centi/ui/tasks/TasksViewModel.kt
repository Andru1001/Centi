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
import io.github.andru1001.centi.data.GradePart
import io.github.andru1001.centi.ui.grades.evalsOf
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

data class TasksUi(

    val pending: List<Event> = emptyList(),

    val done: List<Event> = emptyList(),
    val courses: Map<Long, Course> = emptyMap(),
    val cycle: Cycle? = null,
    val doneInCycle: Int = 0,
    val today: LocalDate = LocalDate.now(),
    val now: LocalDateTime = LocalDateTime.now(),
    val risks: List<CourseRisk> = emptyList(),

    val subtaskProgress: Map<Long, SubtaskCount> = emptyMap(),
)

fun computeRisks(
    courses: Collection<Course>,
    events: List<Event>,
    cycle: Cycle?,
    parts: Map<Long, List<GradePart>>,
): List<CourseRisk> {
    if (cycle == null) return emptyList()
    return courses.filter { it.cycleId == cycle.id }.mapNotNull { course ->
        val evals = events
            .filter { it.courseId == course.id && it.type.isAcademic && it.valueKind == ValueKind.PERCENT && it.value != null }
            .flatMap { evalsOf(it, parts) }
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
        repository.observeAllWithParts(),
        courseRepository.observeAllCourses(),
        courseRepository.observeCurrentCycle(),
        clock,
        repository.observeSubtaskCounts(),
    ) { withParts, courses, cycle, now, counts ->
        val events = withParts.first
        val byId = courses.associateBy { it.id }
        TasksUi(
            pending = events.filter { !it.isDone },
            done = events.filter { it.isDone }.sortedByDescending { it.completedAt ?: 0L },
            courses = byId,
            cycle = cycle,
            doneInCycle = doneInCycleCount(events, cycle),
            today = now.toLocalDate(),
            now = now,
            risks = computeRisks(courses, events, cycle, withParts.second),
            subtaskProgress = counts.associateBy { it.eventId },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUi())

    val centiHiddenUntil: StateFlow<Long?> = settings.centiHiddenUntil

    fun refreshToday() {
        clock.value = LocalDateTime.now()
    }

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
