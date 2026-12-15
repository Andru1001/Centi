package io.github.andru1001.centi.data

/** Acceso mínimo a la base para poder probar la migración en JVM (sqlite-jdbc). */
interface MigrationDb {
    fun execSQL(sql: String, args: Array<Any?> = emptyArray())
    fun query(sql: String, args: Array<Any?> = emptyArray()): List<List<Any?>>
}

/** Migración Room 1 → 2: ciclos, cursos y columnas nuevas de `events`, sin perder datos. */
object Migration1To2 {
    val SCHEMA_SQL: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `cycles` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `startEpochDay` INTEGER NOT NULL, `weeks` INTEGER NOT NULL, `isCurrent` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `courses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `cycleId` INTEGER NOT NULL, `name` TEXT NOT NULL, `shortName` TEXT NOT NULL, `code` TEXT NOT NULL, `credits` INTEGER NOT NULL, `colorIndex` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_courses_cycleId` ON `courses` (`cycleId`)",
        "ALTER TABLE `events` ADD COLUMN `courseId` INTEGER",
        "ALTER TABLE `events` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'PENDING'",
        "ALTER TABLE `events` ADD COLUMN `completedAt` INTEGER",
        "ALTER TABLE `events` ADD COLUMN `grade` REAL",
        "ALTER TABLE `events` ADD COLUMN `dateEstimated` INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE `events` ADD COLUMN `week` INTEGER",
        "ALTER TABLE `events` ADD COLUMN `modality` TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE `events` ADD COLUMN `syllabusNumber` INTEGER",
        "CREATE INDEX IF NOT EXISTS `index_events_courseId` ON `events` (`courseId`)",
        "CREATE INDEX IF NOT EXISTS `index_events_status` ON `events` (`status`)",
    )

    const val SEED_CYCLE_SQL =
        "INSERT INTO `cycles` (`id`, `name`, `startEpochDay`, `weeks`, `isCurrent`) VALUES (1, '2026-2', 20689, 16, 1)"

    /** CONGRESO y OTRO conservan el nombre. */
    val TYPE_SQL: List<String> = listOf(
        "UPDATE `events` SET `type` = 'TA' WHERE `type` = 'TAREA'",
        "UPDATE `events` SET `type` = 'EE' WHERE `type` = 'EXAMEN'",
    )

    fun run(db: MigrationDb, now: Long) {
        SCHEMA_SQL.forEach { db.execSQL(it) }
        db.execSQL(SEED_CYCLE_SQL)
        TYPE_SQL.forEach { db.execSQL(it) }
        coursesFromSubjects(db, now)
    }

    private class Variant(val text: String, val count: Long, val minCreated: Long, val maxCreated: Long)

    private fun num(v: Any?): Long = (v as? Number)?.toLong() ?: 0L

    private fun coursesFromSubjects(db: MigrationDb, now: Long) {
        val rows = db.query(
            "SELECT TRIM(subject), COUNT(*), MIN(createdAt), MAX(createdAt) FROM events " +
                "WHERE TRIM(subject) <> '' GROUP BY TRIM(subject)",
        )
        val variants = rows.map { Variant(it[0] as String, num(it[1]), num(it[2]), num(it[3])) }
        val groups = variants.groupBy { CourseNames.key(it.text) }.values.map { g ->
            val best = g.sortedWith(compareByDescending<Variant> { it.count }.thenByDescending { it.maxCreated }).first()
            Triple(CourseNames.prettify(best.text), g, g.minOf { it.minCreated })
        }.sortedBy { it.third }

        groups.forEachIndexed { index, (name, group, _) ->
            db.execSQL(
                "INSERT INTO courses (cycleId, name, shortName, code, credits, colorIndex, createdAt) " +
                    "VALUES (1, ?, ?, '', 3, ?, ?)",
                arrayOf(name, CourseNames.shortName(name), (index % 8).toLong(), now),
            )
            val id = num(db.query("SELECT last_insert_rowid()")[0][0])
            for (v in group) {
                db.execSQL("UPDATE events SET courseId = ? WHERE TRIM(subject) = ?", arrayOf(id, v.text))
            }
        }
    }
}
