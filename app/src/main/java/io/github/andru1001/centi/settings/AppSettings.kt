package io.github.andru1001.centi.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Ajustes en SharedPreferences `centi_settings`, expuestos como StateFlow. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("centi_settings", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        prefs.getString(KEY_THEME, null)
            ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            ?: ThemeMode.SYSTEM,
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode

    private val _weightedReminders = MutableStateFlow(prefs.getBoolean(KEY_WEIGHTED, true))
    val weightedReminders: StateFlow<Boolean> = _weightedReminders

    private val _startNudges = MutableStateFlow(prefs.getBoolean(KEY_START_NUDGES, true))
    val startNudges: StateFlow<Boolean> = _startNudges

    private val _centiHiddenUntil = MutableStateFlow(
        if (prefs.contains(KEY_HIDDEN)) prefs.getLong(KEY_HIDDEN, 0L) else null,
    )
    val centiHiddenUntil: StateFlow<Long?> = _centiHiddenUntil

    init {
        // Ajuste de v2 sustituido por los ciclos.
        if (prefs.contains(KEY_OLD_CYCLE_START)) prefs.edit().remove(KEY_OLD_CYCLE_START).apply()
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    fun setWeightedReminders(value: Boolean) {
        prefs.edit().putBoolean(KEY_WEIGHTED, value).apply()
        _weightedReminders.value = value
    }

    fun setStartNudges(value: Boolean) {
        prefs.edit().putBoolean(KEY_START_NUDGES, value).apply()
        _startNudges.value = value
    }

    fun setCentiHiddenUntil(epochDay: Long?) {
        prefs.edit().apply {
            if (epochDay == null) remove(KEY_HIDDEN) else putLong(KEY_HIDDEN, epochDay)
        }.apply()
        _centiHiddenUntil.value = epochDay
    }

    private companion object {
        const val KEY_THEME = "themeMode"
        const val KEY_WEIGHTED = "weightedReminders"
        const val KEY_START_NUDGES = "startNudges"
        const val KEY_HIDDEN = "centiHiddenUntilEpochDay"
        const val KEY_OLD_CYCLE_START = "cycleStartEpochDay"
    }
}
