package io.github.andru1001.centi.schedule

object ScheduleFormats {
    private val DAYS = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
    private val VIRTUAL = Regex("^VIRTUAL\\s*(\\d+)$")

    fun dayShort(d: Int): String = DAYS[(d - 1).coerceIn(0, 6)]

    fun time(minute: Int): String = "${minute / 60}:${"%02d".format(minute % 60)}"

    fun range(start: Int, end: Int): String = "${time(start)}–${time(end)}"

    fun session(day: Int, start: Int, end: Int, room: String): String {
        val base = "${dayShort(day)} ${range(start, end)}"
        return if (room.isBlank()) base else "$base · $room"
    }

    /** "VIRTUAL 59" → "Virtual 59"; el resto, tal cual en mayúsculas (no se corrige O/0). */
    fun prettyRoom(raw: String): String {
        val up = raw.trim().uppercase()
        val v = VIRTUAL.find(up)
        return if (v != null) "Virtual ${v.groupValues[1]}" else up
    }
}
