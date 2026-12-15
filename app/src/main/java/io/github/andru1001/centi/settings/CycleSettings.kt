package io.github.andru1001.centi.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

/** Inicio del ciclo académico (lunes de la semana 1), para convertir "Semana N" en fecha. */
class CycleSettings(context: Context) {
    private val prefs = context.getSharedPreferences("centi_settings", Context.MODE_PRIVATE)

    private val _cycleStart = MutableStateFlow(
        if (prefs.contains(KEY)) LocalDate.ofEpochDay(prefs.getLong(KEY, 0L)) else null,
    )
    val cycleStart: StateFlow<LocalDate?> = _cycleStart

    fun setCycleStart(date: LocalDate?) {
        prefs.edit().apply {
            if (date == null) remove(KEY) else putLong(KEY, date.toEpochDay())
        }.apply()
        _cycleStart.value = date
    }

    private companion object {
        const val KEY = "cycleStartEpochDay"
    }
}
