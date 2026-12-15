package io.github.andru1001.centi.data

import androidx.annotation.StringRes
import io.github.andru1001.centi.R

enum class EventType(@StringRes val labelRes: Int) {
    TAREA(R.string.type_tarea),
    EXAMEN(R.string.type_examen),
    CONGRESO(R.string.type_congreso),
    OTRO(R.string.type_otro),
}
