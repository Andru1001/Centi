package io.github.andru1001.centi.ui.schedule

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.AppContainer
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.academic.DateChange
import io.github.andru1001.centi.academic.EstimateTarget
import io.github.andru1001.centi.academic.EstimatedDates
import io.github.andru1001.centi.academic.SessionSlot
import io.github.andru1001.centi.data.ClassSession
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.ocr.ImageLoader
import io.github.andru1001.centi.ocr.PdfLoader
import io.github.andru1001.centi.ocr.TextRecognizerHelper
import io.github.andru1001.centi.schedule.CourseMatcher
import io.github.andru1001.centi.schedule.ParsedBlock
import io.github.andru1001.centi.schedule.ScheduleFormats
import io.github.andru1001.centi.schedule.ScheduleParseResult
import io.github.andru1001.centi.schedule.ScheduleParser
import io.github.andru1001.centi.schedule.groupBlocks
import io.github.andru1001.centi.syllabus.PdfToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ScheduleStatus { PICKING, READING, REVIEW, NO_HEADER, NO_BLOCKS, ERROR }

data class SessionDraft(
    val dayOfWeek: Int,
    val start: Int,
    val end: Int,
    val room: String,
    val timeEstimated: Boolean,
)

sealed interface Target {
    data class Existing(val courseId: Long) : Target
    data object New : Target
    data object Skip : Target
}

data class GroupUi(
    val key: String,
    val rawName: String,
    val sessions: List<SessionDraft>,
    val target: Target,
    val newName: String,
    /** Clases que ya tiene el curso destino y que se sustituirían. */
    val replacing: Int = 0,
)

data class ScheduleImportUi(
    val status: ScheduleStatus = ScheduleStatus.PICKING,
    val groups: List<GroupUi> = emptyList(),
    val courses: List<Course> = emptyList(),
    /** Tareas con fecha estimada que cambiarían con este horario. */
    val recomputeCount: Int = 0,
    val recompute: Boolean = true,
    val saving: Boolean = false,
) {
    val classCount: Int get() = groups.filter { it.target != Target.Skip }.sumOf { it.sessions.size }
    val courseCount: Int get() = groups.count { it.target != Target.Skip }
    val canSave: Boolean
        get() = !saving && classCount > 0 &&
            groups.none { it.target == Target.New && it.newName.isBlank() }
}

/** Importa el horario desde una captura (imagen o PDF) con OCR por posiciones y pantalla de revisión. */
class ImportScheduleViewModel(
    application: Application,
    private val container: AppContainer,
) : AndroidViewModel(application) {

    private val _ui = MutableStateFlow(ScheduleImportUi())
    val ui: StateFlow<ScheduleImportUi> = _ui

    private var started = false
    private var pickRequested = false

    private var cycle: Cycle? = null
    private var courses: List<Course> = emptyList()
    private var existingSessions: Map<Long, List<ClassSession>> = emptyMap()
    private var estimatedEvents: Map<Long, List<Event>> = emptyMap()

    /** true solo la primera vez: lanza el selector una única vez (sobrevive a la rotación). */
    fun shouldLaunchPicker(): Boolean {
        if (pickRequested) return false
        pickRequested = true
        return true
    }

    fun onPicked(uri: Uri) {
        if (started) return
        started = true
        read(uri)
    }

    /** Vuelve a pedir otra captura (desde los mensajes de error). */
    fun pickAgain() {
        started = false
        pickRequested = false
        _ui.value = ScheduleImportUi()
    }

    private fun read(uri: Uri) {
        _ui.update { it.copy(status = ScheduleStatus.READING) }
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val recognizer = TextRecognizerHelper()
            var tokens: List<PdfToken> = emptyList()
            try {
                val isPdf = ctx.contentResolver.getType(uri) == "application/pdf"
                if (isPdf) {
                    PdfLoader.forEachPage(ctx, uri, maxPages = 1, maxSide = 2400) { page, bitmap ->
                        tokens = recognizer.recognizeTokens(bitmap, page)
                    }
                } else {
                    val bitmap: Bitmap? = ImageLoader.decode(ctx, uri, maxSide = 3000)
                    if (bitmap == null) {
                        _ui.update { it.copy(status = ScheduleStatus.ERROR) }
                        return@launch
                    }
                    try {
                        tokens = recognizer.recognizeTokens(bitmap, 1)
                    } finally {
                        bitmap.recycle()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.update { it.copy(status = ScheduleStatus.ERROR) }
                return@launch
            } catch (_: OutOfMemoryError) {
                _ui.update { it.copy(status = ScheduleStatus.ERROR) }
                return@launch
            } finally {
                recognizer.close()
            }
            when (val r = withContext(Dispatchers.Default) { ScheduleParser.parse(tokens) }) {
                ScheduleParseResult.NoHeader -> _ui.update { it.copy(status = ScheduleStatus.NO_HEADER) }
                ScheduleParseResult.NoBlocks -> _ui.update { it.copy(status = ScheduleStatus.NO_BLOCKS) }
                is ScheduleParseResult.Ok -> prepare(r.blocks)
            }
        }
    }

    private suspend fun prepare(blocks: List<ParsedBlock>) {
        val cycles = container.courseRepository.observeCycles().first()
        val current = cycles.firstOrNull { it.isCurrent } ?: cycles.firstOrNull()
        if (current == null) {
            _ui.update { it.copy(status = ScheduleStatus.ERROR) }
            return
        }
        cycle = current
        courses = container.courseRepository.getCourses(current.id)
        existingSessions = courses.associate { it.id to container.courseRepository.getSessions(it.id) }
        estimatedEvents = courses.associate { it.id to container.repository.getEstimatedPending(it.id) }
        val pairs = courses.map { it.id to it.name }
        val groups = groupBlocks(blocks).map { g ->
            val drafts = g.blocks.map { SessionDraft(it.dayOfWeek, it.start, it.end, ScheduleFormats.prettyRoom(it.room), it.timeEstimated) }
            val alias = if (g.key.isEmpty()) null
            else courses.firstOrNull { it.scheduleName.isNotEmpty() && CourseMatcher.key(it.scheduleName) == g.key }?.id
            val matched = alias ?: if (g.key.isEmpty()) null else CourseMatcher.best(g.rawName, pairs)
            val target: Target = when {
                g.key.isEmpty() -> Target.Skip
                matched != null -> Target.Existing(matched)
                else -> Target.New
            }
            GroupUi(g.key, g.rawName, drafts, target, CourseNames.prettify(g.rawName))
        }
        _ui.value = derive(ScheduleImportUi(ScheduleStatus.REVIEW, groups, courses))
    }

    /** Recalcula "sustituye N clases" y cuántas fechas estimadas cambiarían. */
    private fun derive(st: ScheduleImportUi): ScheduleImportUi {
        val groups = st.groups.map { g ->
            val replacing = (g.target as? Target.Existing)?.let { existingSessions[it.courseId]?.size } ?: 0
            g.copy(replacing = replacing)
        }
        return st.copy(groups = groups, recomputeCount = changes(groups).size)
    }

    private fun changes(groups: List<GroupUi>): List<DateChange> {
        val c = cycle ?: return emptyList()
        val byCourse = groups.mapNotNull { g -> (g.target as? Target.Existing)?.let { it.courseId to g } }
            .groupBy({ it.first }, { it.second })
        return byCourse.flatMap { (courseId, gs) ->
            val slots = gs.flatMap { it.sessions }.map { SessionSlot(it.dayOfWeek, it.start) }
            EstimatedDates.recompute(
                c.startEpochDay, slots,
                estimatedEvents[courseId].orEmpty().filter { it.week != null && it.week in 1..c.weeks }
                    .map { EstimateTarget(it.id, it.week!!, it.dateRule, it.dueDateEpochDay, it.dueMinuteOfDay) },
            )
        }
    }

    private fun updateGroups(f: (List<GroupUi>) -> List<GroupUi>) =
        _ui.update { derive(it.copy(groups = f(it.groups))) }

    fun setTarget(index: Int, target: Target) = updateGroups { list ->
        list.mapIndexed { i, g -> if (i == index) g.copy(target = target) else g }
    }

    fun setNewName(index: Int, name: String) = updateGroups { list ->
        list.mapIndexed { i, g -> if (i == index) g.copy(newName = name) else g }
    }

    fun editSession(group: Int, session: Int, draft: SessionDraft) = updateGroups { list ->
        list.mapIndexed { gi, g ->
            if (gi != group) g else g.copy(
                sessions = g.sessions.mapIndexed { si, s -> if (si == session) draft else s }
                    .sortedWith(compareBy({ it.dayOfWeek }, { it.start })),
            )
        }
    }

    fun removeSession(group: Int, session: Int) = updateGroups { list ->
        list.mapIndexed { gi, g ->
            if (gi != group) g else g.copy(sessions = g.sessions.filterIndexed { si, _ -> si != session })
        }
    }

    fun setRecompute(value: Boolean) = _ui.update { it.copy(recompute = value) }

    /** Guarda el horario (cursos nuevos incluidos) y, si se pidió, recalcula las fechas estimadas. */
    fun save(onDone: (updated: Int) -> Unit) {
        val st = _ui.value
        val current = cycle ?: return
        if (!st.canSave) return
        _ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            val repo = container.courseRepository
            val now = System.currentTimeMillis()
            val used = courses.map { it.colorIndex }.toMutableSet()
            // Curso destino -> (nombre leído, clases). Varios grupos al mismo curso se juntan.
            val result = LinkedHashMap<Long, Pair<String, MutableList<SessionDraft>>>()
            repo.inTransaction {
                for (g in st.groups) {
                    val courseId = when (val t = g.target) {
                        Target.Skip -> continue
                        is Target.Existing -> t.courseId
                        Target.New -> {
                            val color = CourseNames.nextColor(used)
                            used += color
                            val name = g.newName.trim()
                            repo.saveCourse(
                                Course(
                                    cycleId = current.id, name = name, shortName = CourseNames.shortName(name),
                                    code = "", credits = 3, colorIndex = color, createdAt = now,
                                    scheduleName = g.rawName,
                                ),
                            )
                        }
                    }
                    val entry = result.getOrPut(courseId) { g.rawName to mutableListOf() }
                    entry.second += g.sessions
                }
                for ((courseId, entry) in result) {
                    repo.replaceSessions(
                        courseId,
                        entry.second.map { ClassSession(courseId = courseId, dayOfWeek = it.dayOfWeek, startMinute = it.start, endMinute = it.end, room = it.room) },
                    )
                    val course = repo.getCourse(courseId)
                    if (course != null && course.scheduleName != entry.first) {
                        repo.saveCourse(course.copy(scheduleName = entry.first))
                    }
                }
            }
            var updated = 0
            if (st.recompute) updated = container.repository.applyDateChanges(changes(st.groups))
            onDone(updated)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CentiApp
                ImportScheduleViewModel(app, app.container)
            }
        }
    }
}
