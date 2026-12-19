package io.github.andru1001.centi.data

import io.github.andru1001.centi.util.ValueFormats
import io.github.andru1001.centi.util.ValueOf

object Migration3To4 {
    val SQL: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `grade_parts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eventId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `name` TEXT NOT NULL, `weight` REAL NOT NULL, `score` REAL, FOREIGN KEY(`eventId`) REFERENCES `events`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_grade_parts_eventId` ON `grade_parts` (`eventId`)",
        "ALTER TABLE `events` ADD COLUMN `partsMode` TEXT NOT NULL DEFAULT 'NONE'",
    )

    fun pointsNote(value: Double?, notes: String): String {
        if (value == null) return notes
        val head = "${ValueFormats.number(value)} pts"
        return if (notes.isBlank()) head else "$head\n$notes"
    }

    fun run(db: MigrationDb) {
        SQL.forEach { db.execSQL(it) }
        for (row in db.query("SELECT id, value, notes FROM events WHERE valueKind = 'POINTS'")) {
            val id = (row[0] as Number).toLong()
            val value = (row[1] as Number?)?.toDouble()
            val notes = row[2] as String? ?: ""
            db.execSQL(
                "UPDATE events SET valueKind = 'NONE', value = NULL, valueOf = '', notes = ? WHERE id = ?",
                arrayOf(pointsNote(value, notes), id),
            )
        }
        for (row in db.query("SELECT id, valueOf FROM events WHERE valueKind = 'PERCENT'")) {
            val id = (row[0] as Number).toLong()
            val old = row[1] as String? ?: ""
            val now = ValueOf.normalize(old)
            if (now != old) db.execSQL("UPDATE events SET valueOf = ? WHERE id = ?", arrayOf(now, id))
        }
    }
}
