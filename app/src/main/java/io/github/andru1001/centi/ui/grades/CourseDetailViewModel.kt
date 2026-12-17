package io.github.andru1001.centi.ui.grades

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.academic.CourseGrades
import io.github.andru1001.centi.academic.CourseLine
import io.github.andru1001.centi.academic.DateChange
import io.github.andru1001.centi.academic.EstimateTarget
import io.github.andru1001.centi.academic.EstimatedDates
import io.github.andru1001.centi.academic.SessionSlot
import io.github.andru1001.centi.academic.GradeInput
import io.github.andru1001.centi.academic.GradeMessages
import io.github.andru1001.centi.academic.GradeSimulation
import io.github.andru1001.centi.academic.SimEval
import android.net.Uri
import io.github.andru1001.centi.data.Attachment
import io.github.andru1001.centi.data.AttachmentKind
import io.github.andru1001.centi.data.ClassSession
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseRepository
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.DateRule
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventRepository
import io.github.andru1001.centi.data.EventStatus
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.files.AttachmentStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class CourseDetailUi(
    val loaded: Boolean = false,

    val course: Course? = null,
    val cycle: Cycle? = null,
    val grades: CourseGrades? = null,
    val line: CourseLine? = null,
    val warning: String? = null,
    val evaluations: List<Event> = emptyList(),
    val points: List<Event> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val usedColors: Set<Int> = emptySet(),

    val syllabus: Attachment? = null,

    val sessions: List<ClassSession> = emptyList(),

    val recompute: List<DateChange> = emptyList(),

    val otherFinals: List<Pair<Int, Int>> = emptyList(),

    val simulation: SimulationUi? = null,
)

data class SimulationUi(
    val grades: CourseGrades,

    val average: Double?,

    val missing: Int,
    val texts: Map<Long, String>,
    val errors: Set<Long>,
)

class CourseDetailViewModel(
    private val courseId: Long,
    private val eventRepository: EventRepository,
    private val courseRepository: CourseRepository,
    private val store: AttachmentStore,
) : ViewModel() {

    private val simulating = MutableStateFlow(false)
    private val simTexts = MutableStateFlow<Map<Long, String>>(emptyMap())

    private val base: Flow<CourseDetailUi> = combine(
        courseRepository.observeAllCourses(),
        courseRepository.observeCycles(),
        eventRepository.observeAll(),
        courseRepository.observeCourseAttachments(courseId),
        courseRepository.observeSessions(courseId),
    ) { courses, cycles, events, attachments, sessions ->
        val course = courses.firstOrNull { it.id == courseId }
        if (course == null) {
            CourseDetailUi(loaded = true)
        } else {
            val evals = evaluationsOf(course.id, events).sortedWith(compareBy({ it.dueDateEpochDay }, { it.id }))
            val g = gradesOf(evals)
            val cycle = cycles.firstOrNull { it.id == course.cycleId }
            val slots = sessions.map { SessionSlot(it.dayOfWeek, it.startMinute) }
            val recompute = if (cycle == null) emptyList() else EstimatedDates.recompute(
                cycle.startEpochDay, slots,
                events.filter { it.courseId == course.id && !it.isDone && it.dateEstimated && it.week != null }
                    .filter { it.week!! in 1..cycle.weeks }
                    .map { EstimateTarget(it.id, it.week!!, it.dateRule, it.dueDateEpochDay, it.dueMinuteOfDay) },
            )
            val pendingCards = events.count { it.courseId == course.id && !it.isDone }
            CourseDetailUi(
                loaded = true,
                course = course,
                cycle = cycle,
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
                syllabus = attachments.lastOrNull { it.kind == AttachmentKind.SYLLABUS },
                sessions = sessions,
                recompute = recompute,
                otherFinals = courses.filter { it.cycleId == course.cycleId && it.id != course.id }
                    .mapNotNull { c -> gradesOf(evaluationsOf(c.id, events)).rounded?.let { it to c.credits } },
            )
        }
    }

    val ui: StateFlow<CourseDetailUi> = combine(base, simulating, simTexts) { state, on, texts ->
        val course = state.course
        if (!on || course == null) {
            state
        } else {
            val parsed = texts.mapValues { GradeInput.parse(it.value) }
            val errors = texts.filter { it.value.isNotBlank() && parsed[it.key] == null }.keys
            val sim = GradeSimulation.course(
                state.evaluations.map { SimEval(it.id, it.value ?: 0.0, it.grade, parsed[it.id]) },
            )
            state.copy(
                simulation = SimulationUi(
                    grades = sim,
                    average = GradeSimulation.cycleAverage(state.otherFinals, sim.rounded, course.credits),
                    missing = state.evaluations.count { it.grade == null && parsed[it.id] == null },
                    texts = texts,
                    errors = errors,
                ),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CourseDetailUi())

    fun setSimulating(on: Boolean) {
        simulating.value = on
        if (!on) simTexts.value = emptyMap()
    }

    fun setSim(id: Long, text: String) {
        simTexts.value = simTexts.value + (id to text)
    }

    fun clearSim() {
        simTexts.value = emptyMap()
    }

    fun attachSyllabus(uri: Uri, onError: (String) -> Unit) {
        viewModelScope.launch {
            store.copy(uri, "application/pdf")
                .onSuccess { courseRepository.setSyllabus(courseId, it) }
                .onFailure { onError(it.message ?: "No pude adjuntar el archivo") }
        }
    }

    fun removeSyllabus(a: Attachment) {
        viewModelScope.launch { courseRepository.removeAttachment(a) }
    }

    fun saveSession(s: ClassSession) {
        viewModelScope.launch { courseRepository.saveSession(s.copy(courseId = courseId)) }
    }

    fun deleteSession(s: ClassSession) {
        viewModelScope.launch { courseRepository.deleteSession(s) }
    }

    fun applyRecompute(onDone: (Int) -> Unit = {}) {
        val changes = ui.value.recompute
        if (changes.isEmpty()) return
        viewModelScope.launch { onDone(eventRepository.applyDateChanges(changes)) }
    }

    fun openIntent(a: Attachment) = store.openIntent(a)

    fun fileOf(a: Attachment) = store.file(a.fileName)

    fun saveCourse(course: Course) {
        viewModelScope.launch { courseRepository.saveCourse(course) }
    }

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
        val est = EstimatedDates.forWeek(
            cycle.startEpochDay, week, state.sessions.map { SessionSlot(it.dayOfWeek, it.startMinute) }, DateRule.AUTO,
        )
        viewModelScope.launch {
            eventRepository.save(
                Event(
                    title = title.ifBlank { type.label },
                    type = type,
                    dueDateEpochDay = est.date.toEpochDay(),
                    dueMinuteOfDay = est.minuteOfDay,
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
                    dateRule = DateRule.AUTO,
                ),
            )
        }
    }

    companion object {
        fun factory(courseId: Long) = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                CourseDetailViewModel(courseId, container.repository, container.courseRepository, container.attachmentStore)
            }
        }
    }
}
