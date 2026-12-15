package io.github.andru1001.centi.academic

import io.github.andru1001.centi.data.DateRule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class EstimatedDatesTest {
    private val start = 20689L // lun 2026-08-24
    private val tueWed = listOf(SessionSlot(2, 7 * 60), SessionSlot(3, 7 * 60))

    @Test fun threeRules() {
        assertEquals(EstimatedDate(LocalDate.of(2026, 9, 8), 420), EstimatedDates.forWeek(start, 3, tueWed, DateRule.AUTO))
        assertEquals(EstimatedDate(LocalDate.of(2026, 9, 9), 420), EstimatedDates.forWeek(start, 3, tueWed, DateRule.SECOND))
        assertEquals(EstimatedDate(LocalDate.of(2026, 9, 11), 1439), EstimatedDates.forWeek(start, 3, tueWed, DateRule.FRIDAY))
    }

    @Test fun unsortedInputSameResult() {
        assertEquals(
            EstimatedDates.forWeek(start, 3, tueWed, DateRule.AUTO),
            EstimatedDates.forWeek(start, 3, tueWed.reversed(), DateRule.AUTO),
        )
    }

    @Test fun twoSessionsSameDay() {
        val s = listOf(SessionSlot(1, 18 * 60), SessionSlot(1, 8 * 60))
        assertEquals(EstimatedDate(LocalDate.of(2026, 9, 7), 480), EstimatedDates.forWeek(start, 3, s, DateRule.AUTO))
        assertEquals(EstimatedDate(LocalDate.of(2026, 9, 7), 1080), EstimatedDates.forWeek(start, 3, s, DateRule.SECOND))
    }

    @Test fun noSessionsIsFriday() {
        for (r in DateRule.values()) {
            assertEquals(EstimatedDate(LocalDate.of(2026, 9, 11), 1439), EstimatedDates.forWeek(start, 3, emptyList(), r))
        }
    }

    @Test fun singleSessionSecondIsFirst() {
        val s = listOf(SessionSlot(2, 420))
        assertEquals(
            EstimatedDates.forWeek(start, 3, s, DateRule.AUTO),
            EstimatedDates.forWeek(start, 3, s, DateRule.SECOND),
        )
    }

    @Test fun optionsCount() {
        assertEquals(1, EstimatedDates.options(start, 3, emptyList()).size)
        assertEquals(2, EstimatedDates.options(start, 3, listOf(SessionSlot(2, 420))).size)
        assertEquals(3, EstimatedDates.options(start, 3, tueWed).size)
    }

    @Test fun recomputeOnlyChanges() {
        val ok = EstimateTarget(1, 3, DateRule.AUTO, LocalDate.of(2026, 9, 8).toEpochDay(), 420)
        val old = EstimateTarget(2, 3, DateRule.AUTO, LocalDate.of(2026, 9, 11).toEpochDay(), 1439)
        val changes = EstimatedDates.recompute(start, tueWed, listOf(ok, old))
        assertEquals(listOf(DateChange(2, LocalDate.of(2026, 9, 8), 420)), changes)
    }

    @Test fun fridayRuleDoesNotChange() {
        val t = EstimateTarget(1, 3, DateRule.FRIDAY, LocalDate.of(2026, 9, 11).toEpochDay(), 1439)
        assertEquals(emptyList<DateChange>(), EstimatedDates.recompute(start, tueWed, listOf(t)))
    }
}
