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
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventRepository
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.util.ValueFormats
import io.github.andru1001.centi.ocr.ImageLoader
import io.github.andru1001.centi.ocr.OcrLine
import io.github.andru1001.centi.ocr.PdfLoader
import io.github.andru1001.centi.ocr.SuggestionParser
import io.github.andru1001.centi.ocr.Suggestions
import io.github.andru1001.centi.ocr.TextRecognizerHelper
import io.github.andru1001.centi.ocr.ValueSuggestion
import io.github.andru1001.centi.settings.CycleSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

enum class PhotoStatus { NONE, READING, DONE, EMPTY, ERROR }

data class PhotoUi(val status: PhotoStatus = PhotoStatus.NONE, val thumbnail: Bitmap? = null)

data class EditUiState(
    val title: String = "",
    val type: EventType = EventType.TAREA,
    val subject: String = "",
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
)

class EditEventViewModel(
    private val repository: EventRepository,
    private val savedStateHandle: SavedStateHandle,
    private val appContext: Context,
    cycleSettings: CycleSettings,
) : ViewModel() {

    val cycleStart: StateFlow<LocalDate?> = cycleSettings.cycleStart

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
                    _state.value = EditUiState(
                        title = e.title,
                        type = e.type,
                        subject = e.subject,
                        date = e.dueDate,
                        minuteOfDay = e.dueMinuteOfDay,
                        notes = e.notes,
                        valueKind = e.valueKind,
                        valueText = e.value?.let { ValueFormats.number(it) }.orEmpty(),
                        valueOf = e.valueOf,
                        createdAt = e.createdAt,
                    )
                }
            }
        }
    }

    fun setTitle(v: String) = _state.update { it.copy(title = v, titleError = false) }
    fun setType(v: EventType) = _state.update { it.copy(type = v) }
    fun setSubject(v: String) = _state.update { it.copy(subject = v) }
    fun setDate(v: LocalDate) = _state.update { it.copy(date = v) }
    fun setMinuteOfDay(v: Int) = _state.update { it.copy(minuteOfDay = v) }
    fun setNotes(v: String) = _state.update { it.copy(notes = v) }
    fun setValueKind(v: ValueKind) = _state.update { it.copy(valueKind = v) }
    fun setValueText(v: String) = _state.update { it.copy(valueText = v) }
    fun setValueOf(v: String) = _state.update { it.copy(valueOf = v) }

    fun applyValue(v: ValueSuggestion) = _state.update {
        it.copy(valueKind = v.kind, valueText = ValueFormats.number(v.value), valueOf = v.of)
    }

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
        File(appContext.cacheDir, PHOTOS_DIR).deleteRecursively()
    }

    private fun EditUiState.valueNumber(): Double? =
        valueText.trim().replace(',', '.').toDoubleOrNull()

    private fun EditUiState.toEvent() = Event(
        id = if (isNew) 0L else eventId,
        title = title.trim(),
        type = type,
        subject = subject.trim(),
        dueDateEpochDay = date.toEpochDay(),
        dueMinuteOfDay = minuteOfDay,
        notes = notes,
        valueKind = if (valueNumber() == null) ValueKind.NONE else valueKind,
        value = if (valueKind == ValueKind.NONE) null else valueNumber(),
        valueOf = if (valueKind == ValueKind.NONE) "" else valueOf.trim(),
        createdAt = createdAt,
    )

    fun save(onDone: () -> Unit) {
        val current = _state.value
        if (current.title.isBlank()) {
            _state.update { it.copy(titleError = true) }
            return
        }
        viewModelScope.launch {
            repository.save(current.toEvent())
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        if (isNew) return
        viewModelScope.launch {
            repository.delete(_state.value.toEvent())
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
                    container.cycleSettings,
                )
            }
        }
    }
}
