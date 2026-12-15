package io.github.andru1001.centi.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleTimeTest {
    private fun t(text: String): Pair<Int, Int>? = ScheduleTime.find(text)?.range?.let { it.start to it.end }
    private fun hm(h: Int, m: Int = 0) = h * 60 + m

    @Test fun reqFormats() {
        assertEquals(hm(7) to hm(9), t("7–9 AM · O2-504"))
        assertEquals(hm(11) to hm(13), t("11 AM–1 PM · I2-104"))
        assertEquals(hm(20) to hm(22), t("8–10 PM · VIRTUAL 61"))
        assertEquals(hm(9) to hm(11), t("9–11 AM · O2-203"))
        assertEquals(hm(7) to hm(10), t("7:00 – 10:00 AM"))
        assertEquals(hm(11) to hm(14), t("11:00 AM – 2:00 PM"))
    }

    @Test fun meridiemCrossings() {
        assertEquals(hm(12) to hm(14), t("12–2 PM"))
        assertEquals(hm(10) to hm(12), t("10–12 PM"))
        assertEquals(hm(11) to hm(13), t("11–1 PM"))
    }

    @Test fun otherFormats() {
        assertEquals(hm(7) to hm(9), t("07:00 - 09:00"))
        assertEquals(hm(7) to hm(9), t("7:00 a. m. - 9:00 a. m."))
        assertEquals(hm(22) to hm(23, 59), t("10 PM - 12 AM"))
    }

    @Test fun ocrVariants() {
        assertEquals(hm(7) to hm(9), t("7-9AM·02-504"))
        assertEquals(hm(9) to hm(11), t("9-11 AM.VIRTUAL 59"))
        assertEquals(hm(14) to hm(16), t("2-4 PM:VIRTUAL 54"))
    }

    @Test fun notTimes() {
        for (s in listOf("2026-2", "O2-504", "02-504", "12-104", "1-2", "VIRTUAL 59", "7 AM")) assertNull(s, t(s))
    }

    @Test fun matchedAllowsTrimmingTime() {
        val n = ScheduleTime.normalize("7–9 AM · O2-504")
        val m = ScheduleTime.find("7–9 AM · O2-504")!!
        assertEquals(" · O2-504", n.substring(m.matched.last + 1))
    }
}
