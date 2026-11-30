package app.moneytap.core

import app.moneytap.core.time.IndiaTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class IndiaTimeTest {
    private fun utc(s: String) = Instant.parse(s).toEpochMilli()

    @Test fun dayStartsAtIstMidnight() {
        val r = IndiaTime.day(LocalDate.of(2026, 12, 1))
        assertEquals(utc("2026-11-30T18:30:00Z"), r.startMs)
        assertEquals(utc("2026-12-01T18:30:00Z"), r.endMs)
    }

    @Test fun lateUtcEveningIsNextIstDay() {
        // 19:00 UTC on 30 Nov is 00:30 IST on 1 Dec.
        val t = utc("2026-11-30T19:00:00Z")
        assertEquals(LocalDate.of(2026, 12, 1), IndiaTime.dateOf(t))
        assertEquals(YearMonth.of(2026, 12), IndiaTime.monthOf(t))
    }

    @Test fun monthBoundaryIsHalfOpen() {
        val nov = IndiaTime.month(YearMonth.of(2026, 11))
        val lastMsOfNov = utc("2026-11-30T18:29:59.999Z")
        val firstMsOfDec = utc("2026-11-30T18:30:00Z")
        assertTrue(lastMsOfNov in nov)
        assertFalse(firstMsOfDec in nov)
        assertTrue(firstMsOfDec in IndiaTime.month(YearMonth.of(2026, 12)))
    }

    @Test fun leapFebruary() {
        val feb = IndiaTime.month(YearMonth.of(2028, 2))
        assertEquals(29L * 24 * 60 * 60 * 1000, feb.endMs - feb.startMs)
    }

    @Test fun independentOfDeviceZone() {
        val old = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Los_Angeles"))
            assertEquals(LocalDate.of(2026, 12, 1), IndiaTime.dateOf(utc("2026-11-30T19:00:00Z")))
        } finally {
            java.util.TimeZone.setDefault(old)
        }
    }

    @Test fun daysElapsed() {
        assertEquals(1, IndiaTime.daysElapsedInMonth(utc("2026-11-30T19:00:00Z")))
        assertEquals(30, IndiaTime.daysElapsedInMonth(utc("2026-11-30T18:00:00Z")))
    }
}
