package app.moneytap.core

import app.moneytap.core.detect.Dedup
import app.moneytap.core.detect.Dedup.Candidate
import app.moneytap.core.detect.Dedup.Verdict
import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Test

class DedupTest {
    private val t0 = 1_800_000_000_000L

    private fun existing(id: String, paise: Long, at: Long, ref: String?, merchant: String?, deleted: Boolean = false) = Transaction(
        id = id, amountPaise = paise, occurredAt = at, direction = Direction.EXPENSE,
        paymentStatus = PaymentStatus.SUCCESS, reviewState = ReviewState.CONFIRMED, merchant = merchant,
        source = EntrySource.NOTIFICATION, externalRef = ref, createdAt = at, updatedAt = at,
        deletedAt = if (deleted) at else null,
    )

    private fun cand(paise: Long = 8000, at: Long = t0, ref: String? = null, merchant: String? = null) =
        Candidate(paise, Direction.EXPENSE, at, ref, merchant)

    @Test fun sameReferenceIsDuplicate() {
        val v = Dedup.check(cand(ref = "900000000001"), listOf(existing("a", 8000, t0 + 90_000, "900000000001", "Canteen")))
        assertEquals(Verdict.Duplicate("a"), v)
    }

    @Test fun twoLegitimateIdenticalPaymentsStaySeparate() {
        val v = Dedup.check(cand(ref = "900000000002"), listOf(existing("a", 8000, t0, "900000000001", "Canteen")))
        assertEquals(Verdict.New, v)
    }

    @Test fun noReferenceCloseInTimeIsOnlyPossible() {
        val v = Dedup.check(cand(merchant = "CANTEEN"), listOf(existing("a", 8000, t0 + 60_000, null, "Campus Canteen")))
        assertEquals(Verdict.PossibleDuplicate("a"), v)
    }

    @Test fun manualCashEntryAndLaterSmsAreFlaggedForReview() {
        // Kamal logs ₹80 on the watch, then the bank SMS arrives with a reference.
        val v = Dedup.check(cand(ref = "900000000003", merchant = "Canteen"), listOf(existing("w", 8000, t0 - 30_000, null, null)))
        assertEquals(Verdict.PossibleDuplicate("w"), v)
    }

    @Test fun differentMerchantOrFarApartIsNew() {
        assertEquals(Verdict.New, Dedup.check(cand(merchant = "Bookstore"), listOf(existing("a", 8000, t0, null, "Canteen"))))
        assertEquals(Verdict.New, Dedup.check(cand(), listOf(existing("a", 8000, t0 + Dedup.WINDOW_MS + 1, null, null))))
        assertEquals(Verdict.New, Dedup.check(cand(), listOf(existing("a", 8001, t0, null, null))))
    }

    @Test fun deletedRecordsDoNotBlock() {
        assertEquals(Verdict.New, Dedup.check(cand(ref = "1"), listOf(existing("a", 8000, t0, "1", null, deleted = true))))
    }
}
