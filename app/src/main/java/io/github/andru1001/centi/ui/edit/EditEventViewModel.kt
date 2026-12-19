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
import io.github.andru1001.centi.academic.PartInput
import io.github.andru1001.centi.academic.PartsMath
import io.github.andru1001.centi.academic.SessionSlot
import io.github.andru1001.centi.data.AttachmentChanges
import io.github.andru1001.centi.data.AttachmentDraft
import io.github.andru1001.centi.data.ClassSession
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.data.CourseRepository
import io.github.andru1001.centi.data.ref
import io.github.andru1001.centi.schedule.CourseLookup
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.DateRule
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventCategory
import io.github.andru1001.centi.data.EventRepository
import io.github.andru1001.centi.data.EventStatus
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.PartDraft
import io.github.andru1001.centi.data.PartValue
import io.github.andru1001.centi.data.PartsMode
import io.github.andru1001.centi.data.SubtaskDraft
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.files.AttachmentStore
import io.github.andru1001.centi.files.StoredFile
import io.github.andru1001.centi.ocr.PartGroup
import io.github.andru1001.centi.util.ValueFormats
import io.github.andru1001.centi.util.ValueOf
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

    val newCourseName: String? = null,
    val dateEstimated: Boolean = false,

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
    val ofCustom: Boolean = false,
    val ofText: String = "",
    val partsOn: Boolean = false,
    val partsMode: PartsMode = PartsMode.PERCENT,
    val parts: List<PartDraft> = emptyList(),
    val valueError: Boolean = false,
    val partsError: Boolean = false,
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

    fun cycleFor(courseId: Long?): Cycle? {
        val cycleId = courses.value.firstOrNull { it.id == courseId }?.cycleId
        return cycles.value.firstOrNull { it.id == cycleId } ?: currentCycle.value
    }

    fun slotsFor(courseId: Long?): List<SessionSlot> =
        if (courseId == null) emptyList()
        else allSessions.value.filter { it.courseId == courseId }.map { SessionSlot(it.dayOfWeek, it.startMinute) }

    fun estimateOptions(st: EditUiState): List<Pair<DateRule, EstimatedDate>> {
        val week = st.week ?: return emptyList()
        val cycle = cycleFor(st.courseId) ?: return emptyList()
        return EstimatedDates.options(cycle.startEpochDay, week, slotsFor(st.courseId))
    }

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
                        ofCustom = e.valueKind == ValueKind.PERCENT && !ValueOf.isTotal(e.valueOf),
                        ofText = if (e.valueKind == ValueKind.PERCENT && !ValueOf.isTotal(e.valueOf)) e.valueOf else "",
                        partsOn = e.partsMode != PartsMode.NONE,
                        partsMode = if (e.partsMode == PartsMode.NONE) PartsMode.PERCENT else e.partsMode,
                        parts = repository.getParts(e.id).map {
                            PartDraft(
                                it.id, it.name, ValueFormats.number(it.weight),
                                it.score?.let(ValueFormats::number).orEmpty(),
                            )
                        },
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

        val st = _state.value
        if (st.dateEstimated && st.week != null) applyRule(st.dateRule)
    }

    fun suggestCourse(name: String) {
        val cycleId = currentCycle.value?.id
        val pool = courses.value.filter { cycleId == null || it.cycleId == cycleId }
        val match = CourseLookup.forSyllabus(name, "", pool.map { it.ref() })
        if (match != null) setCourse(match)
        else _state.update { it.copy(courseId = null, newCourseName = CourseNames.prettify(name)) }
    }

    fun createCourse(course: Course) {
        viewModelScope.launch {
            val cycleId = currentCycle.value?.id ?: courseRepository.getCurrentCycle()?.id ?: 1L
            val id = courseRepository.saveCourse(course.copy(cycleId = cycleId))
            setCourse(id)
        }
    }

    fun suggestedColor(): Int {
        val cycleId = currentCycle.value?.id
        return CourseNames.nextColor(courses.value.filter { it.cycleId == cycleId }.map { it.colorIndex }.toSet())
    }

    fun setDate(v: LocalDate, estimated: Boolean = false) =
        _state.update { it.copy(date = v, dateEstimated = estimated) }

    fun pickWeek(week: Int) {
        _state.update { it.copy(week = week, dateRule = DateRule.AUTO) }
        applyRule(DateRule.AUTO)
    }

    fun applyRule(rule: DateRule) {
        val st = _state.value
        val week = st.week ?: return
        val cycle = cycleFor(st.courseId) ?: return
        val est = EstimatedDates.forWeek(cycle.startEpochDay, week, slotsFor(st.courseId), rule)
        _state.update {
            it.copy(date = est.date, minuteOfDay = est.minuteOfDay, dateEstimated = true, dateRule = rule)
        }
    }

    fun confirmDate(v: LocalDate) = _state.update { it.copy(date = v, dateEstimated = false) }

    fun setGradeText(v: String) = _state.update { it.copy(gradeText = v, gradeError = false) }
    fun setMinuteOfDay(v: Int) = _state.update { it.copy(minuteOfDay = v) }
    fun setNotes(v: String) = _state.update { it.copy(notes = v) }
    fun setValueKind(v: ValueKind) = _state.update { it.copy(valueKind = v, valueError = false) }
    fun setValueText(v: String) = _state.update { it.copy(valueText = v, valueError = false) }
    fun setOfCustom(v: Boolean) = _state.update { it.copy(ofCustom = v) }
    fun setOfText(v: String) = _state.update { it.copy(ofText = v) }

    fun applyValue(v: ValueSuggestion) = _state.update {
        val custom = !ValueOf.isTotal(v.of)
        it.copy(
            valueKind = ValueKind.PERCENT,
            valueText = ValueFormats.number(v.value),
            ofCustom = custom,
            ofText = if (custom) ValueOf.normalize(v.of) else "",
            valueError = false,
        )
    }

    fun setPartsOn(on: Boolean) = _state.update {
        it.copy(
            partsOn = on,
            valueKind = if (on && it.valueKind == ValueKind.NONE) ValueKind.PERCENT else it.valueKind,
            parts = if (on && it.parts.isEmpty()) List(2) { blankPart() } else it.parts,
            partsError = false,
        )
    }

    fun setPartsMode(mode: PartsMode) = _state.update { st ->
        if (st.partsMode == mode) return@update st
        st.copy(
            partsMode = mode,
            partsError = false,
            parts = st.parts.map { d ->
                val amount = PartsMath.parseAmount(st.partsMode, d.amountText)
                val score = PartsMath.parseScore(st.partsMode, amount, d.scoreText)
                val (a, sc) = PartsMath.convert(st.partsMode, mode, amount, score)
                d.copy(
                    amountText = a?.let { ValueFormats.number(it) } ?: d.amountText,
                    scoreText = sc?.let { ValueFormats.number(it) } ?: d.scoreText,
                )
            },
        )
    }

    private fun blankPart() = PartDraft(nextKey--, "", "", "")

    fun addPart() = _state.update { it.copy(parts = it.parts + blankPart()) }

    private fun updatePart(key: Long, f: (PartDraft) -> PartDraft) =
        _state.update { st -> st.copy(parts = st.parts.map { if (it.key == key) f(it) else it }, partsError = false) }

    fun setPartName(key: Long, v: String) = updatePart(key) { it.copy(name = v) }
    fun setPartAmount(key: Long, v: String) = updatePart(key) { it.copy(amountText = v) }
    fun setPartScore(key: Long, v: String) = updatePart(key) { it.copy(scoreText = v) }

    fun movePart(key: Long, delta: Int) = _state.update { st ->
        val list = st.parts.toMutableList()
        val from = list.indexOfFirst { it.key == key }
        val to = from + delta
        if (from < 0 || to !in list.indices) return@update st
        val item = list.removeAt(from)
        list.add(to, item)
        st.copy(parts = list)
    }

    fun removePart(key: Long) = _state.update { st -> st.copy(parts = st.parts.filter { it.key != key }, partsError = false) }

    fun usePartSuggestion(group: PartGroup) {
        _state.update { st ->
            val empty = st.parts.all { it.name.isBlank() && it.amountText.isBlank() && it.scoreText.isBlank() }
            val base = if (empty) emptyList() else st.parts
            val have = base.map { CourseNames.key(it.name) }.toMutableSet()
            val added = group.parts.filter { have.add(CourseNames.key(it.title)) }
                .map { PartDraft(nextKey--, it.title, it.points?.let(ValueFormats::number).orEmpty(), "") }
            st.copy(
                partsOn = true,
                partsMode = if (empty) PartsMode.POINTS else st.partsMode,
                parts = base + added,
                valueKind = if (st.valueKind == ValueKind.NONE) ValueKind.PERCENT else st.valueKind,
                partsError = false,
            )
        }
    }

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

    fun newCameraUri(): Uri {
        val dir = File(appContext.cacheDir, PHOTOS_DIR).apply { mkdirs() }
        val file = File(dir, "captura_${System.currentTimeMillis()}.jpg")
        savedStateHandle[KEY_CAMERA_PATH] = file.absolutePath
        return FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    }

    fun onCameraResult(success: Boolean) {
        val path = savedStateHandle.get<String>(KEY_CAMERA_PATH) ?: return
        val file = File(path)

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

        if (!saved) store.delete(_state.value.files.filter { it.isNew }.map { it.stored.fileName })
        File(appContext.cacheDir, PHOTOS_DIR).deleteRecursively()
    }

    private fun EditUiState.valueNumber(): Double? =
        valueText.trim().replace(',', '.').toDoubleOrNull()

    private class ParsedParts(val values: List<PartValue>, val error: Boolean)

    private fun parseParts(st: EditUiState): ParsedParts {
        val rows = st.parts.filter { it.name.isNotBlank() || it.amountText.isNotBlank() || it.scoreText.isNotBlank() }
        var error = false
        val values = rows.mapIndexedNotNull { i, d ->
            val amount = PartsMath.parseAmount(st.partsMode, d.amountText)
            val score = if (d.scoreText.isBlank()) null else PartsMath.parseScore(st.partsMode, amount, d.scoreText)
            if (amount == null || (d.scoreText.isNotBlank() && score == null)) {
                error = true
                null
            } else {
                PartValue(d.name.trim().ifBlank { "Parte ${i + 1}" }, amount, score)
            }
        }
        return ParsedParts(values, error)
    }

    private fun EditUiState.toEvent(resolvedCourseId: Long?, parts: List<PartValue>): Event {
        val academic = type.isAcademic
        val number = valueNumber()
        val kind = if (!academic || number == null) ValueKind.NONE else valueKind
        val mode = if (kind == ValueKind.PERCENT && partsOn && parts.isNotEmpty()) partsMode else PartsMode.NONE
        val grade = when {
            mode != PartsMode.NONE -> PartsMath.result(mode, parts.map { PartInput(it.name, it.weight, it.score) }).final
            academic && kind == ValueKind.PERCENT -> GradeInput.parse(gradeText)
            else -> null
        }
        val of = when {
            kind == ValueKind.NONE -> ""
            ofCustom -> ValueOf.normalize(ofText)
            else -> ValueOf.TOTAL
        }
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
                valueOf = of,
                courseId = resolvedCourseId,
                dateEstimated = dateEstimated,
                week = week,
                dateRule = dateRule,
                grade = if (kind == ValueKind.PERCENT) grade else base.grade,
                partsMode = mode,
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
                valueOf = of,
                createdAt = createdAt,
                courseId = resolvedCourseId,
                dateEstimated = dateEstimated,
                week = week,
                dateRule = dateRule,
                grade = grade,
                partsMode = mode,
            )
        }
    }

    fun save(onDone: (Event) -> Unit) {
        val current = _state.value
        if (current.title.isBlank()) {
            _state.update { it.copy(titleError = true) }
            return
        }
        if (!current.partsOn && current.gradeText.isNotBlank() && GradeInput.parse(current.gradeText) == null) {
            _state.update { it.copy(gradeError = true) }
            return
        }
        val splitting = current.type.isAcademic && current.valueKind == ValueKind.PERCENT && current.partsOn
        if (splitting) {
            val weight = current.valueNumber()
            if (weight == null || weight <= 0.0) {
                _state.update { it.copy(valueError = true) }
                return
            }
        }
        val parsedParts = if (splitting) parseParts(current) else ParsedParts(emptyList(), false)
        if (parsedParts.error) {
            _state.update { it.copy(partsError = true) }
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
            val event = current.toEvent(courseId, parsedParts.values)
            val id = repository.saveWithExtras(
                event,
                current.steps,
                AttachmentChanges(
                    added = current.files.filter { it.isNew }.map { it.stored },
                    removedIds = current.removedFileIds,
                ),
                parsedParts.values,
            )
            saved = true
            onDone(event.copy(id = id))
        }
    }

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

fun draftInputs(st: EditUiState): List<PartInput> =
    st.parts.filter { it.name.isNotBlank() || it.amountText.isNotBlank() || it.scoreText.isNotBlank() }
        .mapIndexed { i, d ->
            val amount = PartsMath.parseAmount(st.partsMode, d.amountText) ?: 0.0
            PartInput(
                d.name.trim().ifBlank { "Parte ${i + 1}" },
                amount,
                if (d.scoreText.isBlank()) null else PartsMath.parseScore(st.partsMode, amount, d.scoreText),
            )
        }
