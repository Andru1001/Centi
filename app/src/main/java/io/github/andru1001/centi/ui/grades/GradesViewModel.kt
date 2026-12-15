package io.github.andru1001.centi.ui.grades

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.academic.CourseGrades
import io.github.andru1001.centi.academic.CourseLine
import io.github.andru1001.centi.academic.Eval
import io.github.andru1001.centi.academic.GradeMath
import io.github.andru1001.centi.academic.GradeMessages
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.data.CourseRepository
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventRepository
import io.github.andru1001.centi.data.ValueKind
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Evaluaciones de un curso: académicas con peso en % (pendientes y hechas). Las de puntos no cuentan. */
fun evaluationsOf(courseId: Long, events: List<Event>): List<Event> =
    events.filter {
        it.courseId == courseId && it.type.isAcademic && it.valueKind == ValueKind.PERCENT && it.value != null
    }

fun gradesOf(evaluations: List<Event>): CourseGrades =
    GradeMath.course(evaluations.map { Eval(it.value ?: 0.0, it.grade) })

data class CourseCardUi(
    val course: Course,
    val grades: CourseGrades,
    val line: CourseLine,
    val warning: String?,
    val pendingCards: Int,
    /** evaluado / max(total, 100). */
    val progress: Float,
)

data class GradesUi(
    val loaded: Boolean = false,
    val cycle: Cycle? = null,
    val cards: List<CourseCardUi> = emptyList(),
    val average: Double? = null,
    val averageCount: Int = 0,
    val doneCount: Int = 0,
    val totalCount: Int = 0,
    val courseCount: Int = 0,
) {
    val usedColors: Set<Int> get() = cards.map { it.course.colorIndex }.toSet()
}

fun buildCards(courses: List<Course>, events: List<Event>): List<CourseCardUi> =
    courses.map { course ->
        val evals = evaluationsOf(course.id, events)
        val g = gradesOf(evals)
        val pending = events.count { it.courseId == course.id && !it.isDone }
        CourseCardUi(
            course = course,
            grades = g,
            line = GradeMessages.courseLine(g, pending),
            warning = GradeMessages.weightWarning(g.totalWeight),
            pendingCards = pending,
            progress = (g.evaluatedWeight / maxOf(g.totalWeight, 100.0)).toFloat().coerceIn(0f, 1f),
        )
    }

class GradesViewModel(
    eventRepository: EventRepository,
    private val courseRepository: CourseRepository,
) : ViewModel() {

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val ui: StateFlow<GradesUi> = courseRepository.observeCurrentCycle().flatMapLatest { cycle ->
        if (cycle == null) {
            flowOf(GradesUi(loaded = true))
        } else {
            combine(courseRepository.observeCourses(cycle.id), eventRepository.observeAll()) { courses, events ->
                val cards = buildCards(courses, events)
                val courseIds = courses.map { it.id }.toSet()
                val academic = events.filter { it.type.isAcademic && it.courseId in courseIds }
                val finals = cards.mapNotNull { c -> c.grades.rounded?.let { it to c.course.credits } }
                GradesUi(
                    loaded = true,
                    cycle = cycle,
                    cards = cards,
                    average = GradeMath.weightedAverage(finals),
                    averageCount = finals.size,
                    doneCount = academic.count { it.isDone },
                    totalCount = academic.size,
                    courseCount = courses.size,
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GradesUi())

    fun createCourse(course: Course) {
        viewModelScope.launch { courseRepository.saveCourse(course) }
    }

    fun suggestedColor(): Int = CourseNames.nextColor(ui.value.usedColors)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                GradesViewModel(container.repository, container.courseRepository)
            }
        }
    }
}
