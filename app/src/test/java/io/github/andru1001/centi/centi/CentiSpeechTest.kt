package io.github.andru1001.centi.centi

import io.github.andru1001.centi.data.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CentiSpeechTest {
    private val now = LocalDateTime.of(2026, 10, 6, 15, 0)

    private fun ctx(
        pending: List<SpeechTask> = emptyList(),
        now: LocalDateTime = this.now,
        done: Int? = null,
        risks: List<CourseRisk> = emptyList(),
    ) = SpeechContext(now, pending, justCompletedCount = done, risks = risks)

    private fun task(title: String, due: LocalDate, w: Double? = null, type: EventType = EventType.PR) =
        SpeechTask(title = title, courseShort = "TECNO", type = type, due = due, weightPercent = w)

    @Test
    fun overdueThenToday() {
        val m = CentiSpeech.messages(
            ctx(listOf(task("Informe 1", LocalDate.of(2026, 10, 4)), task("Práctica 2", LocalDate.of(2026, 10, 6), 5.0))),
        )
        assertEquals("OVERDUE", m[0].key)
        assertTrue(m[0].text, m[0].text.contains("hace 2 días"))
        assertEquals("Informe 1", m[0].highlight)
        assertEquals("TODAY", m[1].key)
    }

    @Test
    fun bigExam() {
        val m = CentiSpeech.messages(ctx(listOf(task("Examen Escrito 2", LocalDate.of(2026, 10, 10), 30.0, EventType.EE))))
        assertEquals("BIG_EXAM", m[0].key)
        assertTrue(m[0].text, m[0].text.contains("30%"))
        assertTrue(m[0].text, m[0].text.contains("4 días"))
    }

    @Test
    fun stepsDoneBeforeOverdue() {
        val steps = SpeechTask(
            id = 7, title = "Informe 3", courseShort = "TECNO", type = EventType.TA,
            due = LocalDate.of(2026, 10, 20), weightPercent = null, stepsTotal = 3, stepsDone = 3,
        )
        val m = CentiSpeech.messages(ctx(listOf(task("Informe 1", LocalDate.of(2026, 10, 4)), steps)))
        assertEquals("STEPS_DONE", m[0].key)
        assertEquals(BubbleAction.OPEN_SHEET, m[0].action)
        assertEquals(7L, m[0].eventId)
        assertTrue(m[0].text, m[0].text.contains("Informe 3"))
        assertEquals("OVERDUE", m[1].key)
        val partial = steps.copy(stepsDone = 2)
        assertFalse(CentiSpeech.messages(ctx(listOf(partial))).any { it.key == "STEPS_DONE" })
    }

    @Test
    fun done() {
        val d = CentiSpeech.messages(ctx(done = 35))
        assertEquals("DONE", d[0].key)
        assertTrue(d[0].text.contains("35"))
        assertEquals(BubbleAction.NEXT, d[0].action)
    }

    @Test
    fun emptyThenGreeting() {
        val m = CentiSpeech.messages(ctx())
        assertEquals("EMPTY", m[0].key)
        assertEquals("GREETING", m[1].key)
        assertTrue(CentiSpeech.messages(ctx(now = now.withHour(8))).last().text.contains("Buenos días"))
        assertTrue(CentiSpeech.messages(ctx(now = now.withHour(21))).last().text.contains("Buenas noches"))
    }

    @Test
    fun risk() {
        val m = CentiSpeech.messages(ctx(risks = listOf(CourseRisk("Suelos", 14.0))))
        val r = m.first { it.key == "RISK" }
        assertTrue(r.text.contains("Suelos"))
        assertTrue(r.text.contains("14"))
        assertFalse(r.text.contains("14,0"))
    }

    @Test
    fun deterministicAndTapIndex() {
        val c = ctx(listOf(task("Informe 1", LocalDate.of(2026, 10, 4))))
        assertEquals(CentiSpeech.message(c), CentiSpeech.message(c))
        val all = CentiSpeech.messages(c)
        assertEquals(all[1], CentiSpeech.message(c, 1))
        assertEquals(all[0], CentiSpeech.message(c, all.size))
    }

    @Test
    fun rotationAcrossDays() {
        val texts = (0L until 7L).map { d ->
            CentiSpeech.messages(ctx(now = now.plusDays(d))).first { it.key == "EMPTY" }.text
        }.toSet()
        assertTrue(texts.size >= 2)
    }

    @Test
    fun freeWeek() {
        val m = CentiSpeech.messages(ctx(listOf(task("Informe 9", LocalDate.of(2026, 10, 25)))))
        assertEquals("FREE_WEEK", m[0].key)
    }


    private val cycleStart = 20689L // lunes 2026-08-24

    @Test
    fun startToday() {
        val ee = SpeechTask(id = 3, title = "EE final", courseShort = "SUELOS", type = EventType.EE,
            due = LocalDate.of(2026, 10, 20), weightPercent = 30.0)
        val m = CentiSpeech.messages(ctx(listOf(task("Informe 1", LocalDate.of(2026, 10, 6)), ee)))
        assertEquals(listOf("TODAY", "START_TODAY"), m.map { it.key }.take(2))
        val s = m[1]
        assertTrue(s.text, s.text.contains("30%") && s.text.contains("14 días"))
        // Creada hoy después de la fecha sugerida: no es hoy.
        val late = ee.copy(createdOn = LocalDate.of(2026, 10, 7))
        assertFalse(CentiSpeech.messages(ctx(listOf(late))).any { it.key == "START_TODAY" })
        // Un evento no cuenta.
        val ev = ee.copy(type = EventType.CHARLA)
        assertFalse(CentiSpeech.messages(ctx(listOf(ev))).any { it.key == "START_TODAY" })
    }

    @Test
    fun dateTbc() {
        val t = SpeechTask(id = 9, title = "TI 1", courseShort = "TECNO", type = EventType.TI,
            due = LocalDate.of(2026, 10, 20), weightPercent = 10.0, dateEstimated = true)
        val m = CentiSpeech.messages(ctx(listOf(t))).first { it.key == "DATE_TBC" }
        assertTrue(m.text, m.text.contains("en 2 semanas"))
        assertEquals(BubbleAction.OPEN_EVENT, m.action)
        assertEquals(9L, m.eventId)
        val far = t.copy(due = LocalDate.of(2026, 10, 21))
        assertFalse(CentiSpeech.messages(ctx(listOf(far))).any { it.key == "DATE_TBC" })
        val exact = t.copy(dateEstimated = false)
        assertFalse(CentiSpeech.messages(ctx(listOf(exact))).any { it.key == "DATE_TBC" })
    }

    private fun heavyCtx(pending: List<SpeechTask>) =
        ctx(pending).copy(cycleStartEpochDay = cycleStart, cycleWeeks = 18)

    @Test
    fun heavyWeek() {
        val a = SpeechTask(title = "EE 1", courseShort = "A", type = EventType.EE, due = LocalDate.of(2026, 10, 13), weightPercent = 20.0)
        val b = a.copy(title = "EE 2", due = LocalDate.of(2026, 10, 15))
        val m = CentiSpeech.messages(heavyCtx(listOf(a, b))).first { it.key == "HEAVY_WEEK" }
        assertTrue(m.text, m.text.contains("semana 8"))
        assertTrue(m.text, m.text.contains("2 exámenes"))
        assertTrue(m.text, m.text.contains("40%"))
        assertEquals("semana 8", m.highlight)
        // Sin datos del ciclo no aparece.
        assertFalse(CentiSpeech.messages(ctx(listOf(a, b))).any { it.key == "HEAVY_WEEK" })
    }

    @Test
    fun fullOrder() {
        val overdue = task("Vencida", LocalDate.of(2026, 10, 4))
        val today = task("Hoy", LocalDate.of(2026, 10, 6), 5.0)
        val start = SpeechTask(id = 1, title = "Grande", courseShort = "A", type = EventType.TI, due = LocalDate.of(2026, 10, 20), weightPercent = 30.0)
        val tbc = SpeechTask(id = 2, title = "Estimada", courseShort = "A", type = EventType.TI, due = LocalDate.of(2026, 10, 12), weightPercent = 1.0, dateEstimated = true)
        val h1 = SpeechTask(id = 3, title = "H1", courseShort = "A", type = EventType.EE, due = LocalDate.of(2026, 10, 13), weightPercent = 20.0)
        val h2 = h1.copy(id = 4, title = "H2", due = LocalDate.of(2026, 10, 14))
        val c = heavyCtx(listOf(overdue, today, start, tbc, h1, h2)).copy(risks = listOf(CourseRisk("Suelos", 14.0)))
        val keys = CentiSpeech.messages(c).map { it.key }
        val order = listOf("OVERDUE", "TODAY", "START_TODAY", "DATE_TBC", "HEAVY_WEEK", "RISK", "GREETING")
        assertEquals(order, keys.filter { it in order })
    }

    @Test
    fun noForbiddenWords() {
        val bad = Regex("(?i)\\b(mazo|cartas?|patas?)\\b")
        val contexts = listOf(
            ctx(),
            ctx(done = 25),
            ctx(listOf(task("Informe 1", LocalDate.of(2026, 10, 4)), task("Práctica 2", LocalDate.of(2026, 10, 6), 5.0))),
            ctx(listOf(task("Examen", LocalDate.of(2026, 10, 10), 30.0, EventType.EE)), risks = listOf(CourseRisk("Suelos", 14.0))),
            ctx(listOf(task("Informe 9", LocalDate.of(2026, 10, 25)))),
            heavyCtx(
                listOf(
                    SpeechTask(id = 1, title = "A", courseShort = "X", type = EventType.EE, due = LocalDate.of(2026, 10, 13), weightPercent = 20.0),
                    SpeechTask(id = 2, title = "B", courseShort = "X", type = EventType.EE, due = LocalDate.of(2026, 10, 14), weightPercent = 20.0, dateEstimated = true),
                    SpeechTask(id = 3, title = "C", courseShort = "X", type = EventType.TI, due = LocalDate.of(2026, 10, 20), weightPercent = 30.0),
                ),
            ),
        )
        for (day in 0L until 14L) for (hour in listOf(8, 15, 21)) for (c in contexts) {
            val c2 = c.copy(now = now.plusDays(day).withHour(hour))
            for (m in CentiSpeech.messages(c2)) assertFalse(m.text, bad.containsMatchIn(m.text))
        }
    }
}
