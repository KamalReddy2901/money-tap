package app.moneytap.core.detect

import app.moneytap.core.model.Direction
import app.moneytap.core.model.Transaction

/**
 * Decides whether a newly detected payment is already in the ledger.
 *
 * - Same transaction reference and same amount: certainly the same payment.
 * - No reference on either side, same amount and direction within [WINDOW_MS], and compatible
 *   merchant: possibly the same payment. The UI asks; it never merges silently.
 * - Same amount alone is never enough. Two ₹80 lunches with different references are two lunches.
 */
object Dedup {
    const val WINDOW_MS = 3 * 60_000L

    data class Candidate(
        val amountPaise: Long,
        val direction: Direction,
        val occurredAt: Long,
        val reference: String?,
        val merchant: String?,
    )

    sealed interface Verdict {
        data object New : Verdict
        data class Duplicate(val existingId: String) : Verdict
        data class PossibleDuplicate(val existingId: String) : Verdict
    }

    fun check(candidate: Candidate, existing: Iterable<Transaction>): Verdict {
        var possible: String? = null
        for (t in existing) {
            if (t.deletedAt != null) continue
            if (t.amountPaise != candidate.amountPaise || t.direction != candidate.direction) continue
            val refA = candidate.reference?.takeIf { it.isNotBlank() }
            val refB = t.externalRef?.takeIf { it.isNotBlank() }
            if (refA != null && refB != null) {
                if (refA == refB) return Verdict.Duplicate(t.id)
                continue // different references: different payments
            }
            val close = kotlin.math.abs(t.occurredAt - candidate.occurredAt) <= WINDOW_MS
            if (close && merchantsCompatible(candidate.merchant, t.merchant)) possible = possible ?: t.id
        }
        return possible?.let { Verdict.PossibleDuplicate(it) } ?: Verdict.New
    }

    /** Unknown on either side is compatible; otherwise one normalised name must contain the other. */
    fun merchantsCompatible(a: String?, b: String?): Boolean {
        val x = normalise(a) ?: return true
        val y = normalise(b) ?: return true
        return x.contains(y) || y.contains(x)
    }

    private fun normalise(s: String?): String? =
        s?.lowercase()?.replace(Regex("""[^a-z0-9]"""), "")?.ifBlank { null }
}
