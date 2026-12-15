package io.github.andru1001.centi.ui.edit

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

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
)

class EditEventViewModel(
    private val repository: EventRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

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
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                EditEventViewModel(container.repository, createSavedStateHandle())
            }
        }
    }
}
