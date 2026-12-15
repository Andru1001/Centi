package io.github.andru1001.centi.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Compartido por las pestañas Mazo y Todas. */
class TasksViewModel(
    private val repository: EventRepository,
    private val appScope: CoroutineScope,
) : ViewModel() {

    /** Todas las tareas pendientes, ordenadas por fecha y hora (las vencidas quedan primero). */
    val tasks: StateFlow<List<Event>> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today

    fun refreshToday() {
        _today.value = LocalDate.now()
    }

    // En el ámbito de la aplicación: "Deshacer" debe funcionar aunque la pantalla ya no exista.
    fun complete(event: Event) {
        appScope.launch { repository.complete(event) }
    }

    fun restore(event: Event) {
        appScope.launch { repository.restore(event) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as CentiApp).container
                TasksViewModel(container.repository, container.applicationScope)
            }
        }
    }
}
