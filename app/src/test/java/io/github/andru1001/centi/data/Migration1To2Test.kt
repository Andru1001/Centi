package io.github.andru1001.centi.data

import com.google.gson.JsonParser
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/** Adaptador de sqlite-jdbc al contrato [MigrationDb]. */
private class JdbcDb(val conn: Connection) : MigrationDb {
    override fun execSQL(sql: String, args: Array<Any?>) {
        conn.prepareStatement(sql).use { st ->
            args.forEachIndexed { i, v -> st.setObject(i + 1, v) }
            st.execute()
        }
    }

    override fun query(sql: String, args: Array<Any?>): List<List<Any?>> =
        conn.prepareStatement(sql).use { st ->
            args.forEachIndexed { i, v -> st.setObject(i + 1, v) }
            st.executeQuery().use { rs ->
                val n = rs.metaData.columnCount
                val out = mutableListOf<List<Any?>>()
                while (rs.next()) out += (1..n).map { rs.getObject(it) }
                out
            }
        }
}

class Migration1To2Test {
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
    }

    @After
    fun tearDown() = conn.close()

    @Test
    fun dataPreserved() {
        val rows = db.query("SELECT id, title, dueDateEpochDay, dueMinuteOfDay, value, valueOf, valueKind, notes FROM events ORDER BY id")
        assertEquals(6, rows.size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6).map { it.toLong() }, rows.map { (it[0] as Number).toLong() })
        assertEquals(listOf("PC 2", "TA 1", "Lab", "Informe", "Congreso", "Otro"), rows.map { it[1] })
        assertEquals(listOf(20700L, 20701L, 20702L, 20703L, 20704L, 20705L), rows.map { (it[2] as Number).toLong() })
        assertEquals(15.0, (rows[0][4] as Number).toDouble(), 0.0)
        assertNull(rows[1][4])
        assertEquals("de la nota", rows[0][5])
        assertEquals("PERCENT", rows[0][6])
        assertEquals("n1", rows[0][7])
        assertEquals(2.0, (rows[3][4] as Number).toDouble(), 0.0)
    }

    @Test
    fun subjectsBecomeCourses() {
        val courses = db.query("SELECT id, cycleId, name, credits, colorIndex, code FROM courses ORDER BY id")
        assertEquals(2, courses.size)
        assertEquals("Cálculo II", courses[0][2])
        assertEquals(0L, (courses[0][4] as Number).toLong())
        assertEquals("Física", courses[1][2])
        assertEquals(1L, (courses[1][4] as Number).toLong())
        courses.forEach {
            assertEquals(1L, (it[1] as Number).toLong())
            assertEquals(3L, (it[3] as Number).toLong())
            assertEquals("", it[5])
        }
        val calcId = (courses[0][0] as Number).toLong()
        val physId = (courses[1][0] as Number).toLong()
        val byEvent = db.query("SELECT id, courseId FROM events ORDER BY id").map { (it[1] as Number?)?.toLong() }
        assertEquals(listOf(calcId, calcId, calcId, physId, null, null), byEvent)
    }

    @Test
    fun typesMapped() {
        val types = db.query("SELECT type FROM events ORDER BY id").map { it[0] }
        assertEquals(listOf("EE", "TA", "TA", "TA", "CONGRESO", "OTRO"), types)
        val names = EventType.entries.joinToString(",") { "'${it.name}'" }
        assertEquals(0L, (db.query("SELECT COUNT(*) FROM events WHERE type NOT IN ($names)")[0][0] as Number).toLong())
    }

    @Test
    fun cycleSeeded() {
        val row = db.query("SELECT id, name, startEpochDay, weeks, isCurrent FROM cycles")
        assertEquals(1, row.size)
        assertEquals(listOf(1L, "2026-2", 20689L, 16L, 1L), row[0].map { if (it is Number) it.toLong() else it })
    }

    @Test
    fun defaults() {
        val rows = db.query("SELECT status, dateEstimated, modality, completedAt, grade, week, syllabusNumber FROM events")
        assertEquals(6, rows.size)
        rows.forEach {
            assertEquals("PENDING", it[0])
            assertEquals(0L, (it[1] as Number).toLong())
            assertEquals("", it[2])
            assertNull(it[3]); assertNull(it[4]); assertNull(it[5]); assertNull(it[6])
        }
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
    fun schemaMatchesExported2Json() {
        val dir = System.getProperty("room.schemaDir")
        assumeTrue("room.schemaDir no definido", dir != null)
        val file = File(dir, "io.github.andru1001.centi.data.AppDatabase/2.json")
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
            for (table in listOf("events", "courses", "cycles")) {
                assertEquals("columnas de $table", tableInfo(fresh, table), tableInfo(conn, table))
                assertEquals("índices de $table", indexInfo(fresh, table), indexInfo(conn, table))
            }
        }
        assertNotNull(file)
    }
}
