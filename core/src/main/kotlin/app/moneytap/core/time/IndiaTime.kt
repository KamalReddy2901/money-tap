package app.moneytap.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * All day and month boundaries in Money Tap are computed in Asia/Kolkata (IST, UTC+05:30),
 * independent of the device time zone. A ₹80 lunch at 00:15 IST on the 1st belongs to the
 * new month even if the phone is set to UTC or the person is travelling.
 */
object IndiaTime {
    val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

    /** Half-open range [startMs, endMs) in epoch milliseconds. */
    data class Range(val startMs: Long, val endMs: Long) {
        init { require(endMs > startMs) { "empty range" } }
        operator fun contains(epochMs: Long): Boolean = epochMs >= startMs && epochMs < endMs
    }

    fun dateOf(epochMs: Long): LocalDate = Instant.ofEpochMilli(epochMs).atZone(ZONE).toLocalDate()

    fun monthOf(epochMs: Long): YearMonth = YearMonth.from(Instant.ofEpochMilli(epochMs).atZone(ZONE))

    fun day(date: LocalDate): Range = Range(
        date.atStartOfDay(ZONE).toInstant().toEpochMilli(),
        date.plusDays(1).atStartOfDay(ZONE).toInstant().toEpochMilli(),
    )

    fun month(month: YearMonth): Range = Range(
        month.atDay(1).atStartOfDay(ZONE).toInstant().toEpochMilli(),
        month.plusMonths(1).atDay(1).atStartOfDay(ZONE).toInstant().toEpochMilli(),
    )

    fun dayContaining(epochMs: Long): Range = day(dateOf(epochMs))
    fun monthContaining(epochMs: Long): Range = month(monthOf(epochMs))

    /** Days elapsed in the month up to and including today (for an honest "average per day"). */
    fun daysElapsedInMonth(nowMs: Long): Int = dateOf(nowMs).dayOfMonth
}
