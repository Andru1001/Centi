package io.github.andru1001.centi.data

import io.github.andru1001.centi.data.EventCategory.ACADEMIC
import io.github.andru1001.centi.data.EventCategory.EVENT

/** Tipos de carta. Las etiquetas viven aquí (sin `R`) para poder probarlas en JVM. */
enum class EventType(val category: EventCategory, val abbr: String, val label: String, val badge: String) {
    EE(ACADEMIC, "EE", "Examen", "EXAMEN"),
    PR(ACADEMIC, "PR", "Práctica", "PRÁCTICA"),
    LB(ACADEMIC, "LB", "Laboratorio calificado", "LABORATORIO"),
    TI(ACADEMIC, "TI", "Trabajo de investigación / proyecto", "TRABAJO"),
    IF(ACADEMIC, "IF", "Informe", "INFORME"),
    SU(ACADEMIC, "SU", "Sustentación / exposición", "SUSTENTACIÓN"),
    EC(ACADEMIC, "EC", "Ejercicio o evaluación continua", "EV. CONTINUA"),
    PP(ACADEMIC, "PP", "Participación", "PARTICIPACIÓN"),
    TA(ACADEMIC, "TA", "Tarea", "TAREA"),
    CONGRESO(EVENT, "", "Congreso", "CONGRESO"),
    CHARLA(EVENT, "", "Charla", "CHARLA"),
    TALLER(EVENT, "", "Taller", "TALLER"),
    SESION_LAB(EVENT, "", "Sesión de laboratorio", "SESIÓN DE LAB"),
    VISITA(EVENT, "", "Visita técnica", "VISITA TÉCNICA"),
    OTRO(EVENT, "", "Otro", "EVENTO");

    val isAcademic: Boolean get() = category == EventCategory.ACADEMIC

    /** "EXAMEN · EE" o "CHARLA" */
    val badgeText: String get() = if (abbr.isEmpty()) badge else "$badge · $abbr"

    companion object {
        val academic: List<EventType> = entries.filter { it.isAcademic }
        val events: List<EventType> = entries.filter { !it.isAcademic }
    }
}
