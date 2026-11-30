package app.moneytap.core

import app.moneytap.core.ledger.LedgerMath
import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.Transaction
import app.moneytap.core.time.IndiaTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class LedgerMathTest {
    private val noon = Instant.parse("2026-11-29T06:30:00Z").toEpochMilli() // 12:00 IST, 29 Nov
    private var n = 0

    private fun tx(
        paise: Long,
        direction: Direction = Direction.EXPENSE,
        status: PaymentStatus = PaymentStatus.SUCCESS,
        review: ReviewState = ReviewState.CONFIRMED,
        at: Long = noon,
        category: String? = "food",
        deleted: Boolean = false,
    ) = Transaction(
        id = "t${++n}", amountPaise = paise, occurredAt = at, direction = direction, paymentStatus = status,
        reviewState = review, categoryId = category, source = EntrySource.MANUAL_PHONE,
        createdAt = at, updatedAt = at, deletedAt = if (deleted) at else null,
    )

    @Test fun onlySettledExpensesCount() {
        val s = LedgerMath.summarize(listOf(
            tx(8000),
            tx(8000), // a second legitimate ₹80, must not be merged
            tx(4000, status = PaymentStatus.FAILED),
            tx(4000, status = PaymentStatus.PENDING),
            tx(4000, status = PaymentStatus.REQUESTED),
            tx(4000, status = PaymentStatus.REVERSED),
            tx(9900, review = ReviewState.NEEDS_REVIEW),
            tx(9900, review = ReviewState.REJECTED),
            tx(5000, deleted = true),
        ))
        assertEquals(16000, s.spentPaise)
        assertEquals(2, s.expenseCount)
        assertEquals(1, s.needsReviewCount)
    }

    @Test fun refundsReduceSpendingAndTransfersAreIgnored() {
        val s = LedgerMath.summarize(listOf(
            tx(50000),
            tx(12000, direction = Direction.REFUND),
            tx(200000, direction = Direction.OWN_TRANSFER),
            tx(100000, direction = Direction.INCOME),
        ))
        assertEquals(50000, s.spentPaise)
        assertEquals(12000, s.refundedPaise)
        assertEquals(38000, s.netSpentPaise)
        assertEquals(100000, s.incomePaise)
    }

    @Test fun refundInQuietPeriodCanMakeNetNegative() {
        val s = LedgerMath.summarize(listOf(tx(30000, direction = Direction.REFUND)))
        assertEquals(-30000, s.netSpentPaise)
    }

    @Test fun rangeFiltersOnIstDay() {
        val day = IndiaTime.day(LocalDate.of(2026, 11, 29))
        val justBefore = day.startMs - 1
        val s = LedgerMath.summarize(listOf(tx(8000), tx(2000, at = justBefore), tx(100, at = day.endMs)), day)
        assertEquals(8000, s.spentPaise)
    }

    @Test fun categoryBreakdownIsNetAndSorted() {
        val shares = LedgerMath.byCategory(listOf(
            tx(8000, category = "food"), tx(2000, category = "food"),
            tx(30000, category = "shopping"), tx(30000, category = "shopping", direction = Direction.REFUND),
            tx(15000, category = "transport"), tx(500, category = null),
        ))
        assertEquals(listOf("transport", "food", null), shares.map { it.categoryId })
        assertEquals(10000, shares[1].netPaise)
        assertEquals(2, shares[1].count)
    }

    @Test fun averagePerDayUsesIntegerMath() {
        assertEquals(3333, LedgerMath.averagePerDay(10000, 3))
        assertEquals(-3334, LedgerMath.averagePerDay(-10000, 3))
    }

    @Test fun integerOverflowIsAnErrorNotAWrongNumber() {
        assertThrows(ArithmeticException::class.java) {
            LedgerMath.summarize(listOf(tx(Long.MAX_VALUE), tx(1)))
        }
    }

    @Test fun modelRejectsNonPositiveAmounts() {
        assertThrows(IllegalArgumentException::class.java) { tx(0) }
        assertThrows(IllegalArgumentException::class.java) { tx(-100) }
    }
}
