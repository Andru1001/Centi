package com.agendau.data

import androidx.annotation.StringRes
import com.agendau.R

enum class EventType(@StringRes val labelRes: Int) {
    TAREA(R.string.type_tarea),
    EXAMEN(R.string.type_examen),
    CONGRESO(R.string.type_congreso),
    OTRO(R.string.type_otro),
}
