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
import io.github.andru1001.centi.academic.PartsMath
import io.github.andru1001.centi.academic.PartsResult
import io.github.andru1001.centi.academic.SimEval
import io.github.andru1001.centi.academic.SimPart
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
import io.github.andru1001.centi.data.GradePart
import io.github.andru1001.centi.data.PartsMode
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.util.ValueOf
import io.github.andru1001.centi.files.AttachmentStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
    val today: LocalDate = LocalDate.now(),
    val usedColors: Set<Int> = emptySet(),

    val syllabus: Attachment? = null,

    val sessions: List<ClassSession> = emptyList(),

    val recompute: List<DateChange> = emptyList(),

    val otherFinals: List<Pair<Int, Int>> = emptyList(),

    val siblings: List<Pair<Course, Int>> = emptyList(),

    val parts: Map<Long, List<GradePart>> = emptyMap(),
    val partResults: Map<Long, PartsResult> = emptyMap(),

    val simulation: SimulationUi? = null,
)

data class SimulationUi(
    val grades: CourseGrades,

    val average: Double?,

    val missing: Int,
    val texts: Map<Long, String>,
    val errors: Set<Long>,
    val partTexts: Map<Long, String> = emptyMap(),
    val partErrors: Set<Long> = emptySet(),
)

private data class Snapshot(
    val courses: List<Course>,
    val cycles: List<Cycle>,
    val events: List<Event>,
    val attachments: List<Attachment>,
    val sessions: List<ClassSession>,
    val parts: Map<Long, List<GradePart>>,
)

private data class Live(
    val weights: Map<Long, Double> = emptyMap(),
    val grades: Map<Long, Double?> = emptyMap(),
) {
    fun applyTo(e: Event): Event {
        val w = weights[e.id]
        val hasGrade = grades.containsKey(e.id)
        if (w == null && !hasGrade) return e
        return e.copy(value = w ?: e.value, grade = if (hasGrade) grades[e.id] else e.grade)
    }
}

private data class Sim(
    val on: Boolean = false,
    val texts: Map<Long, String> = emptyMap(),
    val partTexts: Map<Long, String> = emptyMap(),
)

class CourseDetailViewModel(
    private val courseId: Long,
    private val eventRepository: EventRepository,
    private val courseRepository: CourseRepository,
    private val store: AttachmentStore,
    private val appScope: CoroutineScope,
) : ViewModel() {

    private val live = MutableStateFlow(Live())
    private val sim = MutableStateFlow(Sim())

    private val snapshot = combine(
        courseRepository.observeAllCourses(),
        courseRepository.observeCycles(),
        eventRepository.observeAllWithParts(),
        courseRepository.observeCourseAttachments(courseId),
        courseRepository.observeSessions(courseId),
    ) { courses, cycles, withParts, attachments, sessions ->
        Snapshot(courses, cycles, withParts.first, attachments, sessions, withParts.second)
    }

    val ui: StateFlow<CourseDetailUi> = combine(snapshot, live, sim) { s, l, m ->
        buildUi(s, s.events.map(l::applyTo), m)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CourseDetailUi())

    private fun buildUi(s: Snapshot, events: List<Event>, m: Sim): CourseDetailUi {
        val course = s.courses.firstOrNull { it.id == courseId } ?: return CourseDetailUi(loaded = true)
        val evals = evaluationsOf(course.id, events).sortedWith(compareBy({ it.dueDateEpochDay }, { it.id }))
        val g = gradesOf(evals, s.parts)
        val cycle = s.cycles.firstOrNull { it.id == course.cycleId }
        val slots = s.sessions.map { SessionSlot(it.dayOfWeek, it.startMinute) }
        val recompute = if (cycle == null) emptyList() else EstimatedDates.recompute(
            cycle.startEpochDay, slots,
            events.filter { it.courseId == course.id && !it.isDone && it.dateEstimated && it.week != null }
                .filter { it.week!! in 1..cycle.weeks }
                .map { EstimateTarget(it.id, it.week!!, it.dateRule, it.dueDateEpochDay, it.dueMinuteOfDay) },
        )
        val pendingCards = events.count { it.courseId == course.id && !it.isDone }
        val others = s.courses.filter { it.cycleId == course.cycleId && it.id != course.id }
        val otherFinals = others.mapNotNull { c -> gradesOf(evaluationsOf(c.id, events), s.parts).rounded?.let { it to c.credits } }
        val state = CourseDetailUi(
            loaded = true,
            course = course,
            cycle = cycle,
            grades = g,
            line = GradeMessages.courseLine(g, pendingCards),
            warning = GradeMessages.weightWarning(g.totalWeight),
            evaluations = evals,
            today = LocalDate.now(),
            usedColors = others.map { it.colorIndex }.toSet(),
            syllabus = s.attachments.lastOrNull { it.kind == AttachmentKind.SYLLABUS },
            sessions = s.sessions,
            recompute = recompute,
            otherFinals = otherFinals,
            siblings = others.map { c -> c to events.count { it.courseId == c.id } },
            parts = s.parts,
            partResults = evals.filter { it.partsMode != PartsMode.NONE }.associate { e ->
                e.id to PartsMath.result(e.partsMode, partInputs(s.parts[e.id].orEmpty()))
            },
        )
        if (!m.on) return state
        val parsed = m.texts.mapValues { GradeInput.parse(it.value) }
        val errors = m.texts.filter { it.value.isNotBlank() && parsed[it.key] == null }.keys
        val partParsed = evals.filter { it.partsMode != PartsMode.NONE }.flatMap { e ->
            s.parts[e.id].orEmpty().map { p -> p.id to PartsMath.parseScore(e.partsMode, p.weight, m.partTexts[p.id].orEmpty()) }
        }.toMap()
        val partErrors = m.partTexts.filter { it.value.isNotBlank() && partParsed[it.key] == null }.keys
        val simEvals = evals.map { e ->
            SimEval(
                e.id, e.value ?: 0.0, e.grade, parsed[e.id], e.partsMode,
                s.parts[e.id].orEmpty().map { p -> SimPart(p.id, p.name, p.weight, p.score, partParsed[p.id]) },
            )
        }
        val simGrades = GradeSimulation.course(simEvals)
        return state.copy(
            simulation = SimulationUi(
                grades = simGrades,
                average = GradeSimulation.cycleAverage(otherFinals, simGrades.rounded, course.credits),
                missing = GradeSimulation.missing(simEvals),
                texts = m.texts,
                errors = errors,
                partTexts = m.partTexts,
                partErrors = partErrors,
            ),
        )
    }

    private val jobs = HashMap<String, Job>()
    private val pending = LinkedHashMap<String, suspend () -> Unit>()

    private fun schedule(key: String, delayMs: Long, action: suspend () -> Unit) {
        pending[key] = action
        jobs.remove(key)?.cancel()
        jobs[key] = viewModelScope.launch {
            delay(delayMs)
            pending.remove(key)?.invoke()
        }
    }

    private fun takePending(): List<suspend () -> Unit> {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        val list = pending.values.toList()
        pending.clear()
        return list
    }

    fun typeWeight(id: Long, text: String) {
        val v = GradeInput.parseWeight(text) ?: return
        live.update { it.copy(weights = it.weights + (id to v)) }
        schedule("w$id", LIVE_SAVE_MS) { eventRepository.getById(id)?.let { eventRepository.save(it.copy(value = v)) } }
    }

    fun typeGrade(id: Long, text: String) {
        if (text.isBlank()) return
        val g = GradeInput.parse(text) ?: return
        live.update { it.copy(grades = it.grades + (id to g)) }
        schedule("g$id", LIVE_SAVE_MS) { eventRepository.setGrade(id, g) }
    }

    fun clearGrade(id: Long) {
        live.update { it.copy(grades = it.grades + (id to null)) }
        schedule("g$id", 0L) { eventRepository.setGrade(id, null) }
    }

    fun flushPending(then: () -> Unit = {}) {
        val list = takePending()
        viewModelScope.launch {
            list.forEach { it() }
            then()
        }
    }

    fun dropLive() {
        if (pending.isEmpty()) live.value = Live()
    }

    override fun onCleared() {
        val list = takePending()
        if (list.isNotEmpty()) appScope.launch { list.forEach { it() } }
    }

    fun setSimulating(on: Boolean) {
        sim.value = if (on) sim.value.copy(on = true) else Sim()
    }

    fun setSim(id: Long, text: String) {
        sim.update { it.copy(texts = it.texts + (id to text)) }
    }

    fun setSimPart(partId: Long, text: String) {
        sim.update { it.copy(partTexts = it.partTexts + (partId to text)) }
    }

    fun clearSim() {
        sim.update { it.copy(texts = emptyMap(), partTexts = emptyMap()) }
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

    fun merge(otherId: Long, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val merged = courseRepository.mergeCourses(courseId, otherId) ?: return@launch
            val cycle = courseRepository.observeCycles().first().firstOrNull { it.id == merged.cycleId }
            var n = 0
            if (cycle != null) {
                val sessions = courseRepository.getSessions(courseId)
                val targets = eventRepository.getEstimatedPending(courseId).filter { it.week != null && it.week in 1..cycle.weeks }
                val changes = EstimatedDates.recompute(
                    cycle.startEpochDay,
                    sessions.map { SessionSlot(it.dayOfWeek, it.startMinute) },
                    targets.map { EstimateTarget(it.id, it.week!!, it.dateRule, it.dueDateEpochDay, it.dueMinuteOfDay) },
                )
                n = eventRepository.applyDateChanges(changes)
            }
            onDone(n)
        }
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
                    valueOf = ValueOf.TOTAL,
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
        const val LIVE_SAVE_MS = 400L

        fun factory(courseId: Long) = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                CourseDetailViewModel(
                    courseId, container.repository, container.courseRepository, container.attachmentStore,
                    container.applicationScope,
                )
            }
        }
    }
}
