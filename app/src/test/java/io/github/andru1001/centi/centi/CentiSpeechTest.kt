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

    @Test
    fun noForbiddenWords() {
        val bad = Regex("(?i)\\b(mazo|cartas?|patas?)\\b")
        val contexts = listOf(
            ctx(),
            ctx(done = 25),
            ctx(listOf(task("Informe 1", LocalDate.of(2026, 10, 4)), task("Práctica 2", LocalDate.of(2026, 10, 6), 5.0))),
            ctx(listOf(task("Examen", LocalDate.of(2026, 10, 10), 30.0, EventType.EE)), risks = listOf(CourseRisk("Suelos", 14.0))),
            ctx(listOf(task("Informe 9", LocalDate.of(2026, 10, 25)))),
        )
        for (day in 0L until 14L) for (hour in listOf(8, 15, 21)) for (c in contexts) {
            val c2 = c.copy(now = now.plusDays(day).withHour(hour))
            for (m in CentiSpeech.messages(c2)) assertFalse(m.text, bad.containsMatchIn(m.text))
        }
    }
}
