package io.github.andru1001.centi.data

/** Migración Room 2 → 3: horario, subtareas y adjuntos, sin perder datos. */
object Migration2To3 {
    val SQL: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `class_sessions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `courseId` INTEGER NOT NULL, `dayOfWeek` INTEGER NOT NULL, `startMinute` INTEGER NOT NULL, `endMinute` INTEGER NOT NULL, `room` TEXT NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_class_sessions_courseId` ON `class_sessions` (`courseId`)",
        "CREATE TABLE IF NOT EXISTS `subtasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eventId` INTEGER NOT NULL, `title` TEXT NOT NULL, `done` INTEGER NOT NULL, `position` INTEGER NOT NULL, `points` REAL, `createdAt` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_subtasks_eventId` ON `subtasks` (`eventId`)",
        "CREATE TABLE IF NOT EXISTS `attachments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `eventId` INTEGER, `courseId` INTEGER, `kind` TEXT NOT NULL, `displayName` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `fileName` TEXT NOT NULL, `sizeBytes` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_attachments_eventId` ON `attachments` (`eventId`)",
        "CREATE INDEX IF NOT EXISTS `index_attachments_courseId` ON `attachments` (`courseId`)",
        "ALTER TABLE `events` ADD COLUMN `dateRule` TEXT NOT NULL DEFAULT 'AUTO'",
        "ALTER TABLE `courses` ADD COLUMN `scheduleName` TEXT NOT NULL DEFAULT ''",
    )

    fun run(db: MigrationDb) = SQL.forEach { db.execSQL(it) }
}
