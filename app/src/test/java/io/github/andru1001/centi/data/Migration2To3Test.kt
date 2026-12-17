package io.github.andru1001.centi.data

import com.google.gson.JsonParser
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

class Migration2To3Test {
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
        db.execSQL(ins, arrayOf("PC 2", "EXAMEN", "Cálculo II", 20700L, 1439L, "n1", "PERCENT", 15.0, "de la nota", 3L))
        db.execSQL(ins, arrayOf("TA 1", "TAREA", " cálculo ii ", 20701L, 1439L, "", "NONE", null, "", 1L))
        db.execSQL(ins, arrayOf("Lab", "TAREA", "Cálculo II", 20702L, 600L, "", "NONE", null, "", 5L))
        db.execSQL(ins, arrayOf("Informe", "TAREA", "Física", 20703L, 600L, "", "POINTS", 2.0, "", 2L))
        db.execSQL(ins, arrayOf("Congreso", "CONGRESO", "", 20704L, 600L, "", "NONE", null, "", 4L))
        db.execSQL(ins, arrayOf("Otro", "OTRO", "   ", 20705L, 600L, "", "NONE", null, "", 6L))
        Migration1To2.run(db, 1_000L)
        db.execSQL("UPDATE events SET status='DONE', completedAt=5, grade=14.5, dateEstimated=1, week=3 WHERE id=1")
        Migration2To3.run(db)
    }

    @After
    fun tearDown() = conn.close()

    @Test
    fun dataPreserved() {
        val rows = db.query("SELECT id, title, status, grade, week, courseId FROM events ORDER BY id")
        assertEquals(6, rows.size)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L), rows.map { (it[0] as Number).toLong() })
        assertEquals(listOf("PC 2", "TA 1", "Lab", "Informe", "Congreso", "Otro"), rows.map { it[1] })
        assertEquals("DONE", rows[0][2])
        assertEquals("PENDING", rows[1][2])
        assertEquals(14.5, (rows[0][3] as Number).toDouble(), 0.0)
        assertNull(rows[1][3])
        assertEquals(3L, (rows[0][4] as Number).toLong())
        assertNull(rows[1][4])
        assertEquals(listOf(1L, 1L, 1L, 2L, null, null), rows.map { (it[5] as Number?)?.toLong() })
        val courses = db.query("SELECT name, colorIndex FROM courses ORDER BY id")
        assertEquals(2, courses.size)
        assertEquals("Cálculo II", courses[0][0])
        assertEquals("Física", courses[1][0])
        assertEquals(0L, (courses[0][1] as Number).toLong())
        assertEquals(1L, (courses[1][1] as Number).toLong())
    }

    @Test
    fun defaults() {
        val rules = db.query("SELECT dateRule FROM events").map { it[0] }
        assertEquals(6, rules.size)
        rules.forEach { assertEquals("AUTO", it) }
        val names = db.query("SELECT scheduleName FROM courses").map { it[0] }
        assertEquals(2, names.size)
        names.forEach { assertEquals("", it) }
    }

    @Test
    fun newTablesUsable() {
        db.execSQL("INSERT INTO class_sessions (courseId, dayOfWeek, startMinute, endMinute, room) VALUES (1, 3, 420, 540, 'O2-504')")
        db.execSQL("INSERT INTO subtasks (eventId, title, done, position, points, createdAt) VALUES (1, 'Póster', 0, 0, NULL, 9)")
        db.execSQL("INSERT INTO attachments (eventId, courseId, kind, displayName, mimeType, fileName, sizeBytes, createdAt) VALUES (NULL, 1, 'SYLLABUS', 'silabo.pdf', 'application/pdf', 'x.pdf', 10, 9)")
        val s = db.query("SELECT courseId, dayOfWeek, startMinute, endMinute, room FROM class_sessions")
        assertEquals(listOf(1L, 3L, 420L, 540L, "O2-504"), s[0].map { if (it is Number) it.toLong() else it })
        val t = db.query("SELECT eventId, title, done, position, points FROM subtasks")
        assertEquals("Póster", t[0][1])
        assertNull(t[0][4])
        val a = db.query("SELECT eventId, courseId, kind, fileName FROM attachments")
        assertNull(a[0][0])
        assertEquals(1L, (a[0][1] as Number).toLong())
        assertEquals("SYLLABUS", a[0][2])
    }

    @Test
    fun indexesExist() {
        val names = db.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_%'").map { it[0] as String }.toSet()
        val expected = setOf(
            "index_events_dueDateEpochDay", "index_events_courseId", "index_events_status",
            "index_courses_cycleId", "index_class_sessions_courseId", "index_subtasks_eventId",
            "index_attachments_eventId", "index_attachments_courseId",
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

    @Test
    fun schemaMatchesExported3Json() {
        val dir = System.getProperty("room.schemaDir")
        assumeTrue("room.schemaDir no definido", dir != null)
        val file = File(dir, "io.github.andru1001.centi.data.AppDatabase/3.json")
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
            for (table in listOf("events", "courses", "cycles", "class_sessions", "subtasks", "attachments")) {
                assertEquals("columnas de $table", tableInfo(fresh, table), tableInfo(conn, table))
                assertEquals("índices de $table", indexInfo(fresh, table), indexInfo(conn, table))
            }
        }
    }
}
