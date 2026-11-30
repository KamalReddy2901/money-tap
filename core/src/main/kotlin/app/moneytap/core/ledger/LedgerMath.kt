package app.moneytap.core.ledger

import app.moneytap.core.model.Direction
import app.moneytap.core.model.Transaction
import app.moneytap.core.time.IndiaTime

/**
 * The single place where totals are calculated. Every screen, tile and complication
 * should use these functions so numbers always agree.
 *
 * Rules (see docs/DATA_MODEL.md):
 *  - Only settled records count: CONFIRMED, payment SUCCESS, not deleted.
 *  - EXPENSE adds to spending. REFUND subtracts from spending in the period it arrives.
 *  - INCOME is tracked separately and never offsets spending.
 *  - OWN_TRANSFER is ignored by every total.
 *  - Records needing review are counted, never summed.
 */
object LedgerMath {

    data class Summary(
        val spentPaise: Long,
        val refundedPaise: Long,
        val incomePaise: Long,
        val expenseCount: Int,
        val needsReviewCount: Int,
    ) {
        /** Spending after refunds. Can be negative when a large refund lands in a quiet period. */
        val netSpentPaise: Long get() = spentPaise - refundedPaise
    }

    data class CategoryShare(val categoryId: String?, val netPaise: Long, val count: Int)

    fun summarize(transactions: Iterable<Transaction>, range: IndiaTime.Range? = null): Summary {
        var spent = 0L
        var refunded = 0L
        var income = 0L
        var count = 0
        var review = 0
        for (t in transactions) {
            if (range != null && t.occurredAt !in range) continue
            if (t.needsReview) review++
            if (!t.isSettled) continue
            when (t.direction) {
                Direction.EXPENSE -> { spent = Math.addExact(spent, t.amountPaise); count++ }
                Direction.REFUND -> refunded = Math.addExact(refunded, t.amountPaise)
                Direction.INCOME -> income = Math.addExact(income, t.amountPaise)
                Direction.OWN_TRANSFER -> Unit
            }
        }
        return Summary(spent, refunded, income, count, review)
    }

    /** Net spending per category, largest first. Refunds reduce their own category. */
    fun byCategory(transactions: Iterable<Transaction>, range: IndiaTime.Range? = null): List<CategoryShare> {
        val net = LinkedHashMap<String?, Long>()
        val counts = HashMap<String?, Int>()
        for (t in transactions) {
            if (range != null && t.occurredAt !in range) continue
            if (!t.isSettled) continue
            val delta = when (t.direction) {
                Direction.EXPENSE -> t.amountPaise
                Direction.REFUND -> -t.amountPaise
                else -> continue
            }
            net[t.categoryId] = Math.addExact(net[t.categoryId] ?: 0L, delta)
            if (t.direction == Direction.EXPENSE) counts[t.categoryId] = (counts[t.categoryId] ?: 0) + 1
        }
        return net.entries
            .filter { it.value > 0 }
            .map { CategoryShare(it.key, it.value, counts[it.key] ?: 0) }
            .sortedByDescending { it.netPaise }
    }

    /**
     * Average net spending per elapsed day of the month so far (integer paise, rounded down).
     * This is a description of the past, not a limit; a daily budget is a separate setting.
     */
    fun averagePerDay(monthNetPaise: Long, daysElapsed: Int): Long {
        require(daysElapsed > 0)
        return Math.floorDiv(monthNetPaise, daysElapsed.toLong())
    }
}
