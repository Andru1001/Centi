package io.github.andru1001.centi.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.andru1001.centi.AppContainer
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.settings.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val themeMode: StateFlow<ThemeMode> = container.settings.themeMode
    val startNudges: StateFlow<Boolean> = container.settings.startNudges
    val weightedReminders: StateFlow<Boolean> = container.settings.weightedReminders

    val cycles: StateFlow<List<Cycle>> = container.courseRepository.observeCycles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setThemeMode(mode: ThemeMode) = container.settings.setThemeMode(mode)

    fun setStartNudges(value: Boolean) = container.setStartNudges(value)
    fun setWeightedReminders(value: Boolean) = container.setWeightedReminders(value)

    fun setCurrent(id: Long) {
        viewModelScope.launch { container.courseRepository.setCurrentCycle(id) }
    }

    /** Crea o actualiza un ciclo; el nuevo puede marcarse como actual. */
    fun saveCycle(cycle: Cycle, makeCurrent: Boolean) {
        viewModelScope.launch {
            val id = container.courseRepository.saveCycle(cycle)
            if (makeCurrent) container.courseRepository.setCurrentCycle(id)
        }
    }

    fun scheduleTest() = container.reminderScheduler.scheduleTest()

    companion object {
        val Factory = viewModelFactory {
            initializer { SettingsViewModel((this[APPLICATION_KEY] as CentiApp).container) }
        }
    }
}
