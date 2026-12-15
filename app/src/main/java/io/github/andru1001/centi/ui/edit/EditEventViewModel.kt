package io.github.andru1001.centi.ui.edit

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.academic.EstimatedDate
import io.github.andru1001.centi.academic.EstimatedDates
import io.github.andru1001.centi.academic.GradeInput
import io.github.andru1001.centi.academic.SessionSlot
import io.github.andru1001.centi.data.AttachmentChanges
import io.github.andru1001.centi.data.AttachmentDraft
import io.github.andru1001.centi.data.ClassSession
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.data.CourseRepository
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.DateRule
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventCategory
import io.github.andru1001.centi.data.EventRepository
import io.github.andru1001.centi.data.EventStatus
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.SubtaskDraft
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.files.AttachmentStore
import io.github.andru1001.centi.files.StoredFile
import io.github.andru1001.centi.ocr.SubtaskSuggestion
import io.github.andru1001.centi.util.ValueFormats
import io.github.andru1001.centi.ocr.ImageLoader
import io.github.andru1001.centi.ocr.OcrLine
import io.github.andru1001.centi.ocr.PdfLoader
import io.github.andru1001.centi.ocr.SuggestionParser
import io.github.andru1001.centi.ocr.Suggestions
import io.github.andru1001.centi.ocr.TextRecognizerHelper
import io.github.andru1001.centi.ocr.ValueSuggestion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

enum class PhotoStatus { NONE, READING, DONE, EMPTY, ERROR }

data class PhotoUi(val status: PhotoStatus = PhotoStatus.NONE, val thumbnail: Bitmap? = null)

data class EditUiState(
    val title: String = "",
    val category: EventCategory = EventCategory.ACADEMIC,
    val type: EventType = EventType.TA,
    val courseId: Long? = null,
    /** Curso propuesto por la foto (aún no existe); se crea al guardar. */
    val newCourseName: String? = null,
    val dateEstimated: Boolean = false,
    /** Semana del sílabo (si la fecha se calculó a partir de ella). */
    val week: Int? = null,
    val dateRule: DateRule = DateRule.AUTO,
    val gradeText: String = "",
    val gradeError: Boolean = false,
    val status: EventStatus = EventStatus.PENDING,
    val completedAt: Long? = null,
    val date: LocalDate = LocalDate.now().plusDays(1),
    val minuteOfDay: Int = 23 * 60 + 59,
    val notes: String = "",
    val valueKind: ValueKind = ValueKind.NONE,
    val valueText: String = "",
    val valueOf: String = "",
    val notFound: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val titleError: Boolean = false,
    val photo: PhotoUi = PhotoUi(),
    val suggestions: Suggestions = Suggestions.EMPTY,
    val steps: List<SubtaskDraft> = emptyList(),
    val files: List<AttachmentDraft> = emptyList(),
    val removedFileIds: List<Long> = emptyList(),
    val fileError: String? = null,
)

class EditEventViewModel(
    private val repository: EventRepository,
    private val savedStateHandle: SavedStateHandle,
    private val appContext: Context,
    private val courseRepository: CourseRepository,
    private val store: AttachmentStore,
) : ViewModel() {

    val currentCycle: StateFlow<Cycle?> = courseRepository.observeCurrentCycle()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val courses: StateFlow<List<Course>> = courseRepository.observeAllCourses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val cycles: StateFlow<List<Cycle>> = courseRepository.observeCycles()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val allSessions: StateFlow<List<ClassSession>> = courseRepository.observeAllSessions()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Ciclo del curso elegido (o el actual) para convertir semanas en fechas. */
    fun cycleFor(courseId: Long?): Cycle? {
        val cycleId = courses.value.firstOrNull { it.id == courseId }?.cycleId
        return cycles.value.firstOrNull { it.id == cycleId } ?: currentCycle.value
    }

    /** Clases del curso (vacío si no tiene horario). */
    fun slotsFor(courseId: Long?): List<SessionSlot> =
        if (courseId == null) emptyList()
        else allSessions.value.filter { it.courseId == courseId }.map { SessionSlot(it.dayOfWeek, it.startMinute) }

    /** Opciones de fecha estimada (1.ª clase, 2.ª clase, viernes) para la semana de la tarea. */
    fun estimateOptions(st: EditUiState): List<Pair<DateRule, EstimatedDate>> {
        val week = st.week ?: return emptyList()
        val cycle = cycleFor(st.courseId) ?: return emptyList()
        return EstimatedDates.options(cycle.startEpochDay, week, slotsFor(st.courseId))
    }

    /** Evento cargado: al guardar se parte de él para no perder ningún campo. */
    private var loaded: Event? = null

    val pickMode: String = savedStateHandle.get<String>("pick").orEmpty()

    private val recognizer = TextRecognizerHelper()
    private var readJob: Job? = null

    val eventId: Long = savedStateHandle.get<Long>("eventId") ?: -1L
    val isNew: Boolean get() = eventId == -1L

    private val _state = MutableStateFlow(EditUiState())
    val state: StateFlow<EditUiState> = _state

    init {
        if (!isNew) {
            viewModelScope.launch {
                val e = repository.getById(eventId)
                if (e == null) {
                    _state.update { it.copy(notFound = true) }
                } else {
                    loaded = e
                    _state.value = EditUiState(
                        title = e.title,
                        category = e.type.category,
                        type = e.type,
                        courseId = e.courseId,
                        dateEstimated = e.dateEstimated,
                        week = e.week,
                        dateRule = e.dateRule,
                        gradeText = e.grade?.let { ValueFormats.number(it) }.orEmpty(),
                        status = e.status,
                        completedAt = e.completedAt,
                        date = e.dueDate,
                        minuteOfDay = e.dueMinuteOfDay,
                        notes = e.notes,
                        valueKind = e.valueKind,
                        valueText = e.value?.let { ValueFormats.number(it) }.orEmpty(),
                        valueOf = e.valueOf,
                        createdAt = e.createdAt,
                        steps = repository.getSubtasks(e.id).map {
                            SubtaskDraft(it.id, it.id, it.title, it.done, it.points)
                        },
                        files = repository.getAttachments(e.id).map {
                            AttachmentDraft(
                                it.id, it.id,
                                StoredFile(it.fileName, it.displayName, it.mimeType, it.sizeBytes),
                                isNew = false,
                            )
                        },
                    )
                }
            }
        }
    }

    fun setTitle(v: String) = _state.update { it.copy(title = v, titleError = false) }
    fun setType(v: EventType) = _state.update { it.copy(type = v) }

    fun setCategory(v: EventCategory) = _state.update {
        if (it.category == v) it else it.copy(
            category = v,
            type = if (v == EventCategory.ACADEMIC) EventType.TA else EventType.CONGRESO,
        )
    }

    fun setCourse(id: Long?) {
        _state.update { it.copy(courseId = id, newCourseName = null) }
        // Con otro curso cambia el horario: se recalcula la fecha estimada con la misma regla.
        val st = _state.value
        if (st.dateEstimated && st.week != null) applyRule(st.dateRule)
    }

    /** Chip de materia de la foto: elige el curso que coincide o propone crearlo. */
    fun suggestCourse(name: String) {
        val match = courses.value.firstOrNull { CourseNames.key(it.name) == CourseNames.key(name) }
        if (match != null) setCourse(match.id)
        else _state.update { it.copy(courseId = null, newCourseName = CourseNames.prettify(name)) }
    }

    /** Crea el curso en el ciclo actual (diálogo "Nuevo curso…") y lo selecciona. */
    fun createCourse(course: Course) {
        viewModelScope.launch {
            val cycleId = currentCycle.value?.id ?: courseRepository.getCurrentCycle()?.id ?: 1L
            val id = courseRepository.saveCourse(course.copy(cycleId = cycleId))
            setCourse(id)
        }
    }

    /** Primer color libre del ciclo actual. */
    fun suggestedColor(): Int {
        val cycleId = currentCycle.value?.id
        return CourseNames.nextColor(courses.value.filter { it.cycleId == cycleId }.map { it.colorIndex }.toSet())
    }

    /** Cambiar la fecha a mano deja de ser "estimada"; las fechas de semana sí lo son. */
    fun setDate(v: LocalDate, estimated: Boolean = false) =
        _state.update { it.copy(date = v, dateEstimated = estimated) }

    /** Chip "Sem. N" de la foto: fecha de la 1.ª clase de esa semana (o viernes sin horario). */
    fun pickWeek(week: Int) {
        _state.update { it.copy(week = week, dateRule = DateRule.AUTO) }
        applyRule(DateRule.AUTO)
    }

    /** Elige 1.ª clase, 2.ª clase o viernes: cambia fecha y hora y sigue siendo estimada. */
    fun applyRule(rule: DateRule) {
        val st = _state.value
        val week = st.week ?: return
        val cycle = cycleFor(st.courseId) ?: return
        val est = EstimatedDates.forWeek(cycle.startEpochDay, week, slotsFor(st.courseId), rule)
        _state.update {
            it.copy(date = est.date, minuteOfDay = est.minuteOfDay, dateEstimated = true, dateRule = rule)
        }
    }

    /** "Confirmar fecha": la fecha elegida deja de ser estimada. */
    fun confirmDate(v: LocalDate) = _state.update { it.copy(date = v, dateEstimated = false) }

    fun setGradeText(v: String) = _state.update { it.copy(gradeText = v, gradeError = false) }
    fun setMinuteOfDay(v: Int) = _state.update { it.copy(minuteOfDay = v) }
    fun setNotes(v: String) = _state.update { it.copy(notes = v) }
    fun setValueKind(v: ValueKind) = _state.update { it.copy(valueKind = v) }
    fun setValueText(v: String) = _state.update { it.copy(valueText = v) }
    fun setValueOf(v: String) = _state.update { it.copy(valueOf = v) }

    fun applyValue(v: ValueSuggestion) = _state.update {
        it.copy(valueKind = v.kind, valueText = ValueFormats.number(v.value), valueOf = v.of)
    }

    // ------------------------------------------------------------ pasos

    private var nextKey = -1L
    private var saved = false

    fun addStep(title: String, points: Double? = null) {
        val t = title.trim()
        if (t.isEmpty()) return
        _state.update { it.copy(steps = it.steps + SubtaskDraft(nextKey--, null, t, false, points)) }
    }

    fun toggleStep(key: Long) = updateStep(key) { it.copy(done = !it.done) }

    fun renameStep(key: Long, title: String) {
        val t = title.trim()
        if (t.isNotEmpty()) updateStep(key) { it.copy(title = t) }
    }

    private fun updateStep(key: Long, f: (SubtaskDraft) -> SubtaskDraft) =
        _state.update { st -> st.copy(steps = st.steps.map { if (it.key == key) f(it) else it }) }

    fun moveStep(key: Long, delta: Int) = _state.update { st ->
        val list = st.steps.toMutableList()
        val from = list.indexOfFirst { it.key == key }
        val to = from + delta
        if (from < 0 || to !in list.indices) return@update st
        val item = list.removeAt(from)
        list.add(to, item)
        st.copy(steps = list)
    }

    fun removeStep(key: Long) = _state.update { st -> st.copy(steps = st.steps.filter { it.key != key }) }

    fun addSuggestedSteps(list: List<SubtaskSuggestion>) {
        _state.update { st ->
            val have = st.steps.map { CourseNames.key(it.title) }.toMutableSet()
            val added = list.filter { have.add(CourseNames.key(it.title)) }
                .map { SubtaskDraft(nextKey--, null, it.title, false, it.points) }
            st.copy(steps = st.steps + added)
        }
    }

    // ------------------------------------------------------------ archivos

    /** Copia el archivo elegido a la app en el momento (el permiso del URI dura poco). */
    fun attach(uri: Uri) {
        viewModelScope.launch {
            store.copy(uri).onSuccess { stored ->
                _state.update {
                    it.copy(files = it.files + AttachmentDraft(nextKey--, null, stored, isNew = true), fileError = null)
                }
            }.onFailure { e ->
                _state.update { it.copy(fileError = e.message ?: "No pude adjuntar el archivo") }
            }
        }
    }

    fun fileOf(fileName: String): File = store.file(fileName)

    fun clearFileError() = _state.update { it.copy(fileError = null) }

    fun removeFile(key: Long) {
        val draft = _state.value.files.firstOrNull { it.key == key } ?: return
        if (draft.isNew) store.delete(listOf(draft.stored.fileName))
        _state.update { st ->
            st.copy(
                files = st.files.filter { it.key != key },
                removedFileIds = if (draft.id != null) st.removedFileIds + draft.id else st.removedFileIds,
            )
        }
    }

    fun openIntent(draft: AttachmentDraft) = store.openIntent(
        io.github.andru1001.centi.data.Attachment(
            id = draft.id ?: 0, eventId = null, courseId = null,
            kind = io.github.andru1001.centi.data.AttachmentKind.FILE,
            displayName = draft.stored.displayName, mimeType = draft.stored.mimeType,
            fileName = draft.stored.fileName, sizeBytes = draft.stored.sizeBytes, createdAt = 0,
        ),
    )

    // ------------------------------------------------------------ foto / PDF

    /** Crea el archivo de la captura y guarda su ruta (MIUI puede matar la app con la cámara abierta). */
    fun newCameraUri(): Uri {
        val dir = File(appContext.cacheDir, PHOTOS_DIR).apply { mkdirs() }
        val file = File(dir, "captura_${System.currentTimeMillis()}.jpg")
        savedStateHandle[KEY_CAMERA_PATH] = file.absolutePath
        return FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    }

    fun onCameraResult(success: Boolean) {
        val path = savedStateHandle.get<String>(KEY_CAMERA_PATH) ?: return
        val file = File(path)
        // Algunos móviles devuelven false aunque la foto se guardó.
        if (file.exists() && file.length() > 0) {
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            readImages { listOfNotNull(ImageLoader.decode(appContext, uri)) }
        } else if (success) {
            _state.update { it.copy(photo = PhotoUi(PhotoStatus.ERROR)) }
        }
    }

    fun onImagePicked(uri: Uri) = readImages { listOfNotNull(ImageLoader.decode(appContext, uri)) }

    fun onPdfPicked(uri: Uri) = readImages { PdfLoader.renderPages(appContext, uri) }

    fun clearPhoto() {
        readJob?.cancel()
        _state.update { it.copy(photo = PhotoUi(), suggestions = Suggestions.EMPTY) }
    }

    private fun readImages(load: suspend () -> List<Bitmap>) {
        readJob?.cancel()
        readJob = viewModelScope.launch {
            _state.update { it.copy(photo = PhotoUi(PhotoStatus.READING), suggestions = Suggestions.EMPTY) }
            var thumbnail: Bitmap? = null
            try {
                val bitmaps = load()
                if (bitmaps.isEmpty()) {
                    _state.update { it.copy(photo = PhotoUi(PhotoStatus.ERROR)) }
                    return@launch
                }
                thumbnail = ImageLoader.thumbnail(bitmaps.first())
                _state.update { it.copy(photo = PhotoUi(PhotoStatus.READING, thumbnail)) }
                val lines = mutableListOf<OcrLine>()
                for (bitmap in bitmaps) lines += recognizer.recognize(bitmap)
                bitmaps.forEach { it.recycle() }
                val parsed = withContext(Dispatchers.Default) { SuggestionParser.parse(lines, LocalDate.now()) }
                val status = if (parsed.isEmpty) PhotoStatus.EMPTY else PhotoStatus.DONE
                _state.update { it.copy(photo = PhotoUi(status, thumbnail), suggestions = parsed) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(photo = PhotoUi(PhotoStatus.ERROR, thumbnail)) }
            } catch (_: OutOfMemoryError) {
                _state.update { it.copy(photo = PhotoUi(PhotoStatus.ERROR, thumbnail)) }
            }
        }
    }

    override fun onCleared() {
        recognizer.close()
        // Sin guardar: los archivos copiados en esta sesión no sirven.
        if (!saved) store.delete(_state.value.files.filter { it.isNew }.map { it.stored.fileName })
        File(appContext.cacheDir, PHOTOS_DIR).deleteRecursively()
    }

    private fun EditUiState.valueNumber(): Double? =
        valueText.trim().replace(',', '.').toDoubleOrNull()

    private fun EditUiState.toEvent(resolvedCourseId: Long?): Event {
        val academic = type.isAcademic
        val number = valueNumber()
        val kind = if (!academic || number == null) ValueKind.NONE else valueKind
        val grade = if (academic && kind == ValueKind.PERCENT) GradeInput.parse(gradeText) else null
        val base = loaded
        return if (base != null) {
            base.copy(
                title = title.trim(),
                type = type,
                dueDateEpochDay = date.toEpochDay(),
                dueMinuteOfDay = minuteOfDay,
                notes = notes,
                valueKind = kind,
                value = if (kind == ValueKind.NONE) null else number,
                valueOf = if (kind == ValueKind.NONE) "" else valueOf.trim(),
                courseId = resolvedCourseId,
                dateEstimated = dateEstimated,
                week = week,
                dateRule = dateRule,
                grade = if (kind == ValueKind.PERCENT) grade else base.grade,
            )
        } else {
            Event(
                title = title.trim(),
                type = type,
                dueDateEpochDay = date.toEpochDay(),
                dueMinuteOfDay = minuteOfDay,
                notes = notes,
                valueKind = kind,
                value = if (kind == ValueKind.NONE) null else number,
                valueOf = if (kind == ValueKind.NONE) "" else valueOf.trim(),
                createdAt = createdAt,
                courseId = resolvedCourseId,
                dateEstimated = dateEstimated,
                week = week,
                dateRule = dateRule,
                grade = grade,
            )
        }
    }

    fun save(onDone: (Event) -> Unit) {
        val current = _state.value
        if (current.title.isBlank()) {
            _state.update { it.copy(titleError = true) }
            return
        }
        if (current.gradeText.isNotBlank() && GradeInput.parse(current.gradeText) == null) {
            _state.update { it.copy(gradeError = true) }
            return
        }
        viewModelScope.launch {
            var courseId = current.courseId
            val proposed = current.newCourseName
            if (courseId == null && proposed != null) {
                val cycleId = courseRepository.getCurrentCycle()?.id ?: 1L
                val existing = courseRepository.getCourses(cycleId)
                courseId = courseRepository.saveCourse(
                    Course(
                        cycleId = cycleId,
                        name = proposed,
                        shortName = CourseNames.shortName(proposed),
                        code = "",
                        credits = 3,
                        colorIndex = CourseNames.nextColor(existing.map { it.colorIndex }.toSet()),
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
            val event = current.toEvent(courseId)
            val id = repository.saveWithExtras(
                event,
                current.steps,
                AttachmentChanges(
                    added = current.files.filter { it.isNew }.map { it.stored },
                    removedIds = current.removedFileIds,
                ),
            )
            saved = true
            onDone(event.copy(id = id))
        }
    }

    /** "Marcar como pendiente" desde Editar. */
    fun markPending() {
        val e = loaded ?: return
        viewModelScope.launch {
            repository.undoDone(e)
            loaded = e.copy(status = EventStatus.PENDING, completedAt = null)
            _state.update { it.copy(status = EventStatus.PENDING, completedAt = null) }
        }
    }

    fun delete(onDone: () -> Unit) {
        if (isNew) return
        viewModelScope.launch {
            val e = loaded ?: return@launch
            repository.delete(e)
            onDone()
        }
    }

    companion object {
        private const val PHOTOS_DIR = "photos"
        private const val KEY_CAMERA_PATH = "cameraPath"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                EditEventViewModel(
                    container.repository,
                    createSavedStateHandle(),
                    this[APPLICATION_KEY] as CentiApp,
                    container.courseRepository,
                    container.attachmentStore,
                )
            }
        }
    }
}
