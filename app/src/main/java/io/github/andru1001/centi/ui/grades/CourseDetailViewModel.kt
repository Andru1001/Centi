package io.github.andru1001.centi.ui.grades

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.academic.CourseGrades
import io.github.andru1001.centi.academic.CourseLine
import io.github.andru1001.centi.academic.CycleMath
import io.github.andru1001.centi.academic.GradeMessages
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseRepository
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventRepository
import io.github.andru1001.centi.data.EventStatus
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class CourseDetailUi(
    val loaded: Boolean = false,
    /** null una vez cargado = el curso ya no existe (se borró). */
    val course: Course? = null,
    val cycle: Cycle? = null,
    val grades: CourseGrades? = null,
    val line: CourseLine? = null,
    val warning: String? = null,
    val evaluations: List<Event> = emptyList(),
    val points: List<Event> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val usedColors: Set<Int> = emptySet(),
)

class CourseDetailViewModel(
    private val courseId: Long,
    private val eventRepository: EventRepository,
    private val courseRepository: CourseRepository,
) : ViewModel() {

    val ui: StateFlow<CourseDetailUi> = combine(
        courseRepository.observeAllCourses(),
        courseRepository.observeCycles(),
        eventRepository.observeAll(),
    ) { courses, cycles, events ->
        val course = courses.firstOrNull { it.id == courseId }
        if (course == null) {
            CourseDetailUi(loaded = true)
        } else {
            val evals = evaluationsOf(course.id, events).sortedWith(compareBy({ it.dueDateEpochDay }, { it.id }))
            val g = gradesOf(evals)
            val pendingCards = events.count { it.courseId == course.id && !it.isDone }
            CourseDetailUi(
                loaded = true,
                course = course,
                cycle = cycles.firstOrNull { it.id == course.cycleId },
                grades = g,
                line = GradeMessages.courseLine(g, pendingCards),
                warning = GradeMessages.weightWarning(g.totalWeight),
                evaluations = evals,
                points = events.filter {
                    it.courseId == course.id && it.type.isAcademic && it.valueKind == ValueKind.POINTS
                }.sortedBy { it.dueDateEpochDay },
                today = LocalDate.now(),
                usedColors = courses.filter { it.cycleId == course.cycleId && it.id != course.id }
                    .map { it.colorIndex }.toSet(),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CourseDetailUi())

    fun saveCourse(course: Course) {
        viewModelScope.launch { courseRepository.saveCourse(course) }
    }

    /** Sus cartas quedan sin curso. */
    fun deleteCourse(course: Course, onDone: () -> Unit) {
        viewModelScope.launch {
            courseRepository.deleteCourse(course)
            onDone()
        }
    }

    fun setWeight(event: Event, weight: Double) {
        viewModelScope.launch { eventRepository.save(event.copy(value = weight)) }
    }

    fun setGrade(event: Event, grade: Double?) {
        viewModelScope.launch { eventRepository.setGrade(event.id, grade) }
    }

    fun addEvaluation(
        type: EventType,
        title: String,
        week: Int,
        weight: Double,
        grade: Double?,
        done: Boolean,
    ) {
        val state = ui.value
        val course = state.course ?: return
        val cycle = state.cycle ?: return
        val now = System.currentTimeMillis()
        val date = CycleMath.fridayOfWeek(cycle.startEpochDay, week)
        viewModelScope.launch {
            eventRepository.save(
                Event(
                    title = title.ifBlank { type.label },
                    type = type,
                    dueDateEpochDay = date.toEpochDay(),
                    dueMinuteOfDay = 23 * 60 + 59,
                    notes = "",
                    valueKind = ValueKind.PERCENT,
                    value = weight,
                    valueOf = "de la nota",
                    createdAt = now,
                    courseId = course.id,
                    status = if (done) EventStatus.DONE else EventStatus.PENDING,
                    completedAt = if (done) now else null,
                    grade = grade,
                    dateEstimated = true,
                    week = week,
                ),
            )
        }
    }

    companion object {
        fun factory(courseId: Long) = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                CourseDetailViewModel(courseId, container.repository, container.courseRepository)
            }
        }
    }
}
