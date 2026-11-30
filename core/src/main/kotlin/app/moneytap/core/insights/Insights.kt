package app.moneytap.core.insights

import app.moneytap.core.ledger.LedgerMath
import app.moneytap.core.merchant.MerchantKey
import app.moneytap.core.model.Direction
import app.moneytap.core.model.Transaction
import app.moneytap.core.time.IndiaTime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** Descriptive summaries built on [LedgerMath]. Not financial advice. */
object Insights {

    data class PeriodTotal(val label: String, val range: IndiaTime.Range, val netPaise: Long)
    data class MerchantTotal(val name: String, val netPaise: Long, val count: Int)
    data class Comparison(val currentPaise: Long, val previousPaise: Long) {
        /** Percent change, or null when the previous period had no spending. */
        val changePercent: Int? get() = if (previousPaise <= 0) null else (((currentPaise - previousPaise) * 100) / previousPaise).toInt()
    }

    /** IST week, Monday to Sunday. */
    fun weekOf(date: LocalDate): IndiaTime.Range {
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return IndiaTime.Range(IndiaTime.day(monday).startMs, IndiaTime.day(monday.plusDays(7)).startMs)
    }

    fun lastMonths(tx: List<Transaction>, nowMs: Long, count: Int): List<PeriodTotal> {
        val current = IndiaTime.monthOf(nowMs)
        return (count - 1 downTo 0).map { back ->
            val m: YearMonth = current.minusMonths(back.toLong())
            val r = IndiaTime.month(m)
            PeriodTotal(m.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, r, LedgerMath.summarize(tx, r).netSpentPaise)
        }
    }

    fun lastDays(tx: List<Transaction>, nowMs: Long, count: Int): List<PeriodTotal> {
        val today = IndiaTime.dateOf(nowMs)
        return (count - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            val r = IndiaTime.day(d)
            PeriodTotal(d.dayOfWeek.name.take(1), r, LedgerMath.summarize(tx, r).netSpentPaise)
        }
    }

    fun topMerchants(tx: List<Transaction>, range: IndiaTime.Range, limit: Int = 5): List<MerchantTotal> {
        data class Acc(var name: String, var net: Long = 0, var count: Int = 0)
        val acc = LinkedHashMap<String, Acc>()
        for (t in tx) {
            if (t.occurredAt !in range || !t.isSettled) continue
            val key = MerchantKey.of(t.merchant) ?: continue
            val a = acc.getOrPut(key) { Acc(t.merchant!!) }
            when (t.direction) {
                Direction.EXPENSE -> { a.net += t.amountPaise; a.count++ }
                Direction.REFUND -> a.net -= t.amountPaise
                else -> Unit
            }
        }
        return acc.values.filter { it.net > 0 }.sortedByDescending { it.net }.take(limit).map { MerchantTotal(it.name, it.net, it.count) }
    }

    /** This month so far vs the same number of days at the start of last month. Fair comparison. */
    fun monthToDate(tx: List<Transaction>, nowMs: Long): Comparison {
        val today = IndiaTime.dateOf(nowMs)
        val start = today.withDayOfMonth(1)
        val cur = IndiaTime.Range(IndiaTime.day(start).startMs, IndiaTime.day(today).endMs)
        val prevStart = start.minusMonths(1)
        val prevEndDay = minOf(today.dayOfMonth, YearMonth.from(prevStart).lengthOfMonth())
        val prev = IndiaTime.Range(IndiaTime.day(prevStart).startMs, IndiaTime.day(prevStart.withDayOfMonth(prevEndDay)).endMs)
        return Comparison(LedgerMath.summarize(tx, cur).netSpentPaise, LedgerMath.summarize(tx, prev).netSpentPaise)
    }
}
