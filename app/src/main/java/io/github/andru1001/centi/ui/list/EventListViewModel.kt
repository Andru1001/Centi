package io.github.andru1001.centi.ui.list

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
import io.github.andru1001.centi.util.DateFormats
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class EventSection(val label: String, val events: List<Event>)

@OptIn(ExperimentalCoroutinesApi::class)
class EventListViewModel(
    private val repository: EventRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now())

    val showCompleted: StateFlow<Boolean> = savedStateHandle.getStateFlow(KEY_SHOW_COMPLETED, false)

    private val upcoming = today.flatMapLatest { day ->
        repository.observeUpcoming(day).map { events -> day to events }
    }

    val sections: StateFlow<List<EventSection>> =
        combine(upcoming, showCompleted) { (day, events), showDone ->
            events
                .filter { showDone || !it.completed }
                .groupBy { if (it.dueDate.isBefore(day)) LocalDate.MIN else it.dueDate }
                .map { (date, list) -> EventSection(DateFormats.sectionLabel(date, day), list) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun refreshToday() {
        today.value = LocalDate.now()
    }

    fun toggleShowCompleted() {
        savedStateHandle[KEY_SHOW_COMPLETED] = !showCompleted.value
    }

    fun setCompleted(id: Long, done: Boolean) {
        viewModelScope.launch { repository.setCompleted(id, done) }
    }

    companion object {
        private const val KEY_SHOW_COMPLETED = "showCompleted"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                EventListViewModel(container.repository, createSavedStateHandle())
            }
        }
    }
}
