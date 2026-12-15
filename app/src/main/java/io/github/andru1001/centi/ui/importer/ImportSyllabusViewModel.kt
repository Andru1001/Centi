package io.github.andru1001.centi.ui.importer

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.withTransaction
import io.github.andru1001.centi.AppContainer
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.academic.EstimatedDates
import io.github.andru1001.centi.academic.SessionSlot
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.DateRule
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.syllabus.Modality
import io.github.andru1001.centi.syllabus.OcrTokenExtractor
import io.github.andru1001.centi.syllabus.ParsedSyllabus
import io.github.andru1001.centi.syllabus.PdfTextExtractor
import io.github.andru1001.centi.syllabus.PdfTextResult
import io.github.andru1001.centi.syllabus.PdfToken
import io.github.andru1001.centi.syllabus.SyllabusParser
import io.github.andru1001.centi.syllabus.SyllabusTypeMapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class ImportStatus { PICKING, READING, REVIEW, NO_TABLE, ERROR }

data class ImportRow(
    val include: Boolean,
    val number: Int?,
    val title: String,
    val type: EventType,
    val week: Int?,
    val date: LocalDate?,
    val weight: Double,
    val modality: String,
    val duplicate: Boolean,
    /** true si la fecha sale de la semana (viernes); false si la eligió el usuario. */
    val estimated: Boolean = true,
    /** Hora del día de la fecha (la de inicio de la 1.ª clase si hay horario; si no, 23:59). */
    val minute: Int = EstimatedDates.FRIDAY_MINUTE,
)

data class ImportUi(
    val status: ImportStatus = ImportStatus.PICKING,
    val usedOcr: Boolean = false,
    val errorMessage: String = "",
    val code: String = "",
    val courseName: String = "",
    val shortName: String = "",
    val credits: Int = 3,
    val colorIndex: Int = 0,
    val existingCourseId: Long? = null,
    val cycleId: Long = 0,
    val cycles: List<Cycle> = emptyList(),
    val rows: List<ImportRow> = emptyList(),
    val duplicates: Int = 0,
    /** Clases del curso existente (vacío si no hay horario). */
    val sessions: List<SessionSlot> = emptyList(),
) {
    val hasSchedule: Boolean get() = sessions.isNotEmpty()
    val cycle: Cycle? get() = cycles.firstOrNull { it.id == cycleId }
    val weightSum: Double get() = rows.sumOf { it.weight }
    val createCount: Int get() = rows.count { it.include && it.date != null }
    val canCreate: Boolean get() = createCount > 0 && courseName.isNotBlank()
}

class ImportSyllabusViewModel(
    application: Application,
    private val container: AppContainer,
) : AndroidViewModel(application) {

    private val _ui = MutableStateFlow(ImportUi())
    val ui: StateFlow<ImportUi> = _ui

    private var uri: Uri? = null
    private var parsed: ParsedSyllabus? = null
    private var started = false
    private var pickRequested = false

    /** true solo la primera vez: lanza el selector de PDF una única vez (sobrevive a la rotación). */
    fun shouldLaunchPicker(): Boolean {
        if (pickRequested) return false
        pickRequested = true
        return true
    }

    /** Con el PDF elegido. Solo la primera vez (sobrevive a la rotación). */
    fun onPicked(picked: Uri) {
        if (started) return
        started = true
        uri = picked
        load(ocr = false)
    }

    fun retryWithOcr() = load(ocr = true)

    private fun load(ocr: Boolean) {
        val source = uri ?: return
        _ui.update { it.copy(status = ImportStatus.READING, usedOcr = ocr || it.usedOcr) }
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            var usedOcr = ocr
            var tokens: List<PdfToken> = emptyList()
            if (!ocr) {
                when (val r = PdfTextExtractor.extract(ctx, source)) {
                    PdfTextResult.Protected -> return@launch fail("El PDF está protegido.")
                    PdfTextResult.Failed -> return@launch fail("No pude leer el PDF.")
                    is PdfTextResult.Tokens -> tokens = r.tokens
                }
            }
            if (ocr || tokens.count { t -> t.text.any { it.isLetter() } } < 30) {
                usedOcr = true
                tokens = try {
                    OcrTokenExtractor.extract(ctx, source)
                } catch (e: Throwable) {
                    return@launch fail("No pude leer el PDF.")
                }
            }
            val result = SyllabusParser.parse(tokens)
            parsed = result
            if (result.rows.isEmpty()) {
                _ui.update { it.copy(status = ImportStatus.NO_TABLE, usedOcr = usedOcr) }
                return@launch
            }
            val cycles = container.courseRepository.observeCycles().first()
            val cycle = cycles.firstOrNull { it.isCurrent } ?: cycles.firstOrNull()
                ?: return@launch fail("No hay ningún ciclo creado.")
            build(result, cycles, cycle, usedOcr)
        }
    }

    private fun fail(message: String) {
        _ui.update { it.copy(status = ImportStatus.ERROR, errorMessage = message) }
    }

    private suspend fun build(p: ParsedSyllabus, cycles: List<Cycle>, cycle: Cycle, usedOcr: Boolean) {
        val name = p.courseName.orEmpty()
        val code = p.code.orEmpty()
        val used = container.courseRepository.getCourses(cycle.id)
        val existing = if (name.isBlank() && code.isBlank()) null
        else container.courseRepository.findMatch(cycle.id, name, code)
        val existingEvents = existing?.let { container.repository.getByCourse(it.id) }.orEmpty()
        val sessions = existing?.let { container.courseRepository.getSessions(it.id) }.orEmpty()
            .map { SessionSlot(it.dayOfWeek, it.startMinute) }
        val rows = p.rows.map { r ->
            val type = SyllabusTypeMapper.map(r.typeText)
            val title = r.typeText.ifBlank { type.label }
            val est = r.week?.let { EstimatedDates.forWeek(cycle.startEpochDay, it, sessions, DateRule.AUTO) }
            val date = est?.date
            val duplicate = existingEvents.any { e ->
                (r.number != null && e.syllabusNumber == r.number) ||
                    (r.week != null && e.week == r.week && CourseNames.key(e.title) == CourseNames.key(title))
            }
            ImportRow(
                include = date != null && !duplicate,
                number = r.number,
                title = title,
                type = type,
                week = r.week,
                date = date,
                weight = r.weightPercent,
                modality = Modality.label(r.grading),
                duplicate = duplicate,
                minute = est?.minuteOfDay ?: EstimatedDates.FRIDAY_MINUTE,
            )
        }
        _ui.value = ImportUi(
            status = ImportStatus.REVIEW,
            usedOcr = usedOcr,
            code = code,
            courseName = existing?.name ?: name,
            shortName = existing?.shortName ?: CourseNames.shortName(name),
            credits = existing?.credits ?: p.credits ?: 3,
            colorIndex = existing?.colorIndex ?: CourseNames.nextColor(used.map { it.colorIndex }.toSet()),
            existingCourseId = existing?.id,
            cycleId = cycle.id,
            cycles = cycles,
            rows = rows,
            duplicates = rows.count { it.duplicate },
            sessions = sessions,
        )
    }

    fun selectCycle(id: Long) {
        val p = parsed ?: return
        val state = _ui.value
        val cycle = state.cycles.firstOrNull { it.id == id } ?: return
        viewModelScope.launch { build(p, state.cycles, cycle, state.usedOcr) }
    }

    fun setCourseName(value: String) = _ui.update {
        it.copy(courseName = value, shortName = if (it.existingCourseId == null) CourseNames.shortName(value) else it.shortName)
    }
    fun setShortName(value: String) = _ui.update { it.copy(shortName = value.take(18)) }
    fun setCredits(value: Int) = _ui.update { it.copy(credits = value.coerceIn(1, 10)) }
    fun setColor(index: Int) = _ui.update { it.copy(colorIndex = index) }

    private fun updateRow(index: Int, f: (ImportRow) -> ImportRow) = _ui.update { st ->
        st.copy(rows = st.rows.mapIndexed { i, r -> if (i == index) f(r) else r })
    }

    fun setInclude(index: Int, include: Boolean) = updateRow(index) { it.copy(include = include && it.date != null) }

    /** Edición desde el diálogo: título, tipo, semana (recalcula la fecha) y peso. */
    fun editRow(index: Int, title: String, type: EventType, week: Int?, weight: Double) {
        val cycle = _ui.value.cycle
        val sessions = _ui.value.sessions
        updateRow(index) { r ->
            val weekChanged = week != r.week
            val est = if (weekChanged && week != null && cycle != null) {
                EstimatedDates.forWeek(cycle.startEpochDay, week, sessions, DateRule.AUTO)
            } else null
            val date = est?.date ?: r.date
            r.copy(
                title = title.trim().ifBlank { type.label },
                type = type,
                week = week,
                date = date,
                estimated = if (weekChanged && week != null) true else r.estimated,
                minute = est?.minuteOfDay ?: r.minute,
                weight = weight,
                include = r.include && date != null,
            )
        }
    }

    fun setDate(index: Int, date: LocalDate) = updateRow(index) {
        it.copy(date = date, estimated = false, include = true, minute = EstimatedDates.FRIDAY_MINUTE)
    }

    /** Crea (o actualiza) el curso y todas las tareas marcadas en una sola transacción. */
    /** [onDone] recibe cuántas tareas se crearon y si el PDF quedó adjunto al curso. */
    fun create(onDone: (Int, Boolean) -> Unit) {
        val st = _ui.value
        if (!st.canCreate) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val rows = st.rows.filter { it.include && it.date != null }
            // El permiso del URI sigue vigente aquí; si falla se importan las tareas igual.
            val stored = uri?.let { container.attachmentStore.copy(it, "application/pdf").getOrNull() }
            var savedCourseId = 0L
            container.database.withTransaction {
                val courseId = if (st.existingCourseId != null) {
                    val old = container.courseRepository.getCourse(st.existingCourseId)
                    if (old != null) {
                        container.courseRepository.saveCourse(
                            old.copy(
                                shortName = st.shortName.ifBlank { old.shortName },
                                credits = st.credits,
                                colorIndex = st.colorIndex,
                                code = old.code.ifBlank { st.code },
                            ),
                        )
                    }
                    st.existingCourseId
                } else {
                    container.courseRepository.saveCourse(
                        Course(
                            cycleId = st.cycleId,
                            name = st.courseName.trim(),
                            shortName = st.shortName.ifBlank { CourseNames.shortName(st.courseName) },
                            code = st.code,
                            credits = st.credits,
                            colorIndex = st.colorIndex,
                            createdAt = now,
                        ),
                    )
                }
                savedCourseId = courseId
                container.repository.insertAll(
                    rows.map { r ->
                        Event(
                            title = r.title,
                            type = r.type,
                            dueDateEpochDay = r.date!!.toEpochDay(),
                            dueMinuteOfDay = r.minute,
                            notes = "",
                            valueKind = ValueKind.PERCENT,
                            value = r.weight,
                            valueOf = "de la nota",
                            createdAt = now,
                            courseId = courseId,
                            dateEstimated = r.estimated,
                            dateRule = DateRule.AUTO,
                            week = r.week,
                            modality = r.modality,
                            syllabusNumber = r.number,
                        )
                    },
                )
            }
            var pdfSaved = false
            if (stored != null) {
                try {
                    container.courseRepository.setSyllabus(savedCourseId, stored)
                    pdfSaved = true
                } catch (e: Exception) {
                    container.attachmentStore.delete(listOf(stored.fileName))
                }
            }
            onDone(rows.size, pdfSaved)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CentiApp
                ImportSyllabusViewModel(app, app.container)
            }
        }
    }
}
