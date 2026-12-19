package io.github.andru1001.centi.data

import com.google.gson.JsonParser
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

class Migration3To4Test {
    private val v1Schema = listOf(
        "CREATE TABLE IF NOT EXISTS `events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `type` TEXT NOT NULL, `subject` TEXT NOT NULL, `dueDateEpochDay` INTEGER NOT NULL, `dueMinuteOfDay` INTEGER NOT NULL, `notes` TEXT NOT NULL, `valueKind` TEXT NOT NULL, `value` REAL, `valueOf` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_events_dueDateEpochDay` ON `events` (`dueDateEpochDay`)",
    )

    private lateinit var conn: Connection
    private lateinit var db: JdbcDb

    @Before
    fun setUp() {
        conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        db = JdbcDb(conn)
        v1Schema.forEach { db.execSQL(it) }
        val ins = "INSERT INTO events (title,type,subject,dueDateEpochDay,dueMinuteOfDay,notes,valueKind,value,valueOf,createdAt) VALUES (?,?,?,?,?,?,?,?,?,?)"
        db.execSQL(ins, arrayOf("Examen", "EXAMEN", "Cálculo II", 20700L, 1439L, "", "PERCENT", 20.0, "de la nota", 1L))
        db.execSQL(ins, arrayOf("TA 1", "TAREA", "Cálculo II", 20701L, 1439L, "", "PERCENT", 5.0, "", 2L))
        db.execSQL(ins, arrayOf("TI", "TAREA", "Cálculo II", 20702L, 600L, "", "PERCENT", 15.0, "nota de EVC", 3L))
        db.execSQL(ins, arrayOf("Avance", "TAREA", "Física", 20703L, 600L, "", "PERCENT", 5.0, "de la nota EVC", 4L))
        db.execSQL(ins, arrayOf("Bonus", "PRACTICA", "Física", 20704L, 600L, "", "POINTS", 2.0, "", 5L))
        db.execSQL(ins, arrayOf("Lab", "PRACTICA", "Física", 20705L, 600L, "traer USB", "POINTS", 2.5, "", 6L))
        db.execSQL(ins, arrayOf("Charla", "CHARLA", "", 20706L, 600L, "x", "NONE", null, "", 7L))
        Migration1To2.run(db, 1_000L)
        db.execSQL("UPDATE events SET status='DONE', completedAt=5, grade=14.5 WHERE id=1")
        Migration2To3.run(db)
        db.execSQL("INSERT INTO subtasks (eventId, title, done, position, points, createdAt) VALUES (1, 'Repasar', 0, 0, NULL, 9)")
        Migration3To4.run(db)
    }

    @After
    fun tearDown() = conn.close()

    @Test
    fun noPointsLeft() {
        val n = db.query("SELECT COUNT(*) FROM events WHERE valueKind = 'POINTS'")[0][0] as Number
        assertEquals(0L, n.toLong())
    }

    @Test
    fun pointsMovedToDescription() {
        val r = db.query("SELECT valueKind, value, valueOf, notes FROM events WHERE id IN (5, 6) ORDER BY id")
        assertEquals(listOf("NONE", null, "", "2 pts"), r[0])
        assertEquals(listOf("NONE", null, "", "2,5 pts\ntraer USB"), r[1])
    }

    @Test
    fun valueOfNormalized() {
        val r = db.query("SELECT valueOf FROM events ORDER BY id").map { it[0] }
        assertEquals("de la nota total", r[0])
        assertEquals("de la nota total", r[1])
        assertEquals("de la nota de EVC", r[2])
        assertEquals("de la nota EVC", r[3])
        assertEquals("", r[6])
        assertEquals("x", db.query("SELECT notes FROM events WHERE id = 7")[0][0])
    }

    @Test
    fun dataPreserved() {
        val rows = db.query("SELECT id, title, status, grade, courseId FROM events ORDER BY id")
        assertEquals(7, rows.size)
        assertEquals((1L..7L).toList(), rows.map { (it[0] as Number).toLong() })
        assertEquals(listOf("Examen", "TA 1", "TI", "Avance", "Bonus", "Lab", "Charla"), rows.map { it[1] })
        assertEquals("DONE", rows[0][2])
        assertEquals(14.5, (rows[0][3] as Number).toDouble(), 0.0)
        assertEquals(1L, (rows[0][4] as Number).toLong())
        assertEquals(2L, (rows[3][4] as Number).toLong())
        val sub = db.query("SELECT eventId, title FROM subtasks")
        assertEquals(1, sub.size)
        assertEquals("Repasar", sub[0][1])
    }

    @Test
    fun partsModeDefault() {
        val modes = db.query("SELECT partsMode FROM events").map { it[0] }
        assertEquals(7, modes.size)
        modes.forEach { assertEquals("NONE", it) }
    }

    @Test
    fun foreignKeyCascade() {
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("INSERT INTO grade_parts (eventId, position, name, weight, score) VALUES (1, 0, 'Informe', 40, 15)")
        assertEquals(1, db.query("SELECT * FROM grade_parts").size)
        db.execSQL("DELETE FROM events WHERE id = 1")
        assertTrue(db.query("SELECT * FROM grade_parts").isEmpty())
    }

    @Test
    fun foreignKeyDeclared() {
        val fk = db.query("PRAGMA foreign_key_list(grade_parts)")
        assertEquals(1, fk.size)
        assertEquals("events", fk[0][2])
        assertEquals("eventId", fk[0][3])
        assertEquals("id", fk[0][4])
        assertEquals("CASCADE", fk[0][6])
    }

    @Test
    fun partsTableUsable() {
        db.execSQL("INSERT INTO grade_parts (eventId, position, name, weight, score) VALUES (2, 0, 'Póster', 8, NULL)")
        val r = db.query("SELECT eventId, position, name, weight, score FROM grade_parts")
        assertEquals("Póster", r[0][2])
        assertNull(r[0][4])
    }

    @Test
    fun indexesExist() {
        val names = db.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_%'").map { it[0] as String }.toSet()
        val expected = setOf(
            "index_events_dueDateEpochDay", "index_events_courseId", "index_events_status",
            "index_courses_cycleId", "index_class_sessions_courseId", "index_subtasks_eventId",
            "index_attachments_eventId", "index_attachments_courseId", "index_grade_parts_eventId",
        )
        assertEquals(expected, names)
    }

    private data class ColInfo(val type: String, val notNull: Int, val default: String?, val pk: Int)

    private fun tableInfo(c: Connection, table: String): Map<String, ColInfo> =
        JdbcDb(c).query("PRAGMA table_info(`$table`)").associate {
            it[1] as String to ColInfo(
                (it[2] as String), (it[3] as Number).toInt(), it[4] as String?, (it[5] as Number).toInt(),
            )
        }

    private fun indexInfo(c: Connection, table: String): Map<String, Pair<Int, List<Any?>>> {
        val d = JdbcDb(c)
        return d.query("PRAGMA index_list(`$table`)")
            .filter { (it[1] as String).startsWith("index_") }
            .associate { r ->
                val name = r[1] as String
                name to ((r[2] as Number).toInt() to d.query("PRAGMA index_info(`$name`)").map { it[2] })
            }
    }

    private fun foreignKeys(c: Connection, table: String): List<List<Any?>> =
        JdbcDb(c).query("PRAGMA foreign_key_list(`$table`)").map { listOf(it[2], it[3], it[4], it[5], it[6]) }

    @Test
    fun schemaMatchesExported4Json() {
        val dir = System.getProperty("room.schemaDir")
        assumeTrue("room.schemaDir no definido", dir != null)
        val file = File(dir, "io.github.andru1001.centi.data.AppDatabase/4.json")
        assertEquals("falta ${file.absolutePath}", true, file.exists())

        val fresh = DriverManager.getConnection("jdbc:sqlite::memory:")
        fresh.use {
            val database = JsonParser.parseString(file.readText()).asJsonObject.getAsJsonObject("database")
            val fd = JdbcDb(fresh)
            for (entity in database.getAsJsonArray("entities")) {
                val e = entity.asJsonObject
                val table = e.get("tableName").asString
                fd.execSQL(e.get("createSql").asString.replace("\${TABLE_NAME}", table))
                e.getAsJsonArray("indices")?.forEach { idx ->
                    val o = idx.asJsonObject
                    fd.execSQL(
                        o.get("createSql").asString
                            .replace("\${TABLE_NAME}", table)
                            .replace("\${INDEX_NAME}", o.get("name").asString),
                    )
                }
            }
            for (table in listOf("events", "courses", "cycles", "class_sessions", "subtasks", "attachments", "grade_parts")) {
                assertEquals("columnas de $table", tableInfo(fresh, table), tableInfo(conn, table))
                assertEquals("índices de $table", indexInfo(fresh, table), indexInfo(conn, table))
                assertEquals("claves foráneas de $table", foreignKeys(fresh, table), foreignKeys(conn, table))
            }
        }
    }
}
