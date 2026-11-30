package app.moneytap.core.demo

import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentMethod
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.Transaction
import app.moneytap.core.time.IndiaTime
import java.time.LocalDate
import kotlin.random.Random

/**
 * Synthetic, clearly labelled demo transactions for development and screenshots.
 *
 * These are invented, not Kamal's spending habits. They are only ever written to the
 * separate demo database (money_tap_demo.db) and every record has source = DEMO and an id
 * starting with "demo-", so they can be recognised and refused anywhere else.
 */
object DemoLedger {
    const val ID_PREFIX = "demo-"

    private data class Template(val merchant: String, val categoryId: String, val minRupees: Int, val maxRupees: Int, val method: PaymentMethod)

    private val templates = listOf(
        Template("Campus Canteen (demo)", "food", 30, 120, PaymentMethod.UPI),
        Template("Chai stall (demo)", "food", 10, 30, PaymentMethod.CASH),
        Template("Auto rickshaw (demo)", "transport", 30, 90, PaymentMethod.CASH),
        Template("Metro card top-up (demo)", "transport", 100, 300, PaymentMethod.UPI),
        Template("Stationery shop (demo)", "education", 20, 250, PaymentMethod.UPI),
        Template("Grocery store (demo)", "shopping", 80, 600, PaymentMethod.UPI),
        Template("Movie tickets (demo)", "entertainment", 150, 450, PaymentMethod.CARD),
        Template("Music streaming (demo)", "subscriptions", 59, 119, PaymentMethod.UPI),
        Template("Pharmacy (demo)", "health", 40, 350, PaymentMethod.UPI),
        Template("Mobile recharge (demo)", "bills", 199, 349, PaymentMethod.UPI),
    )

    fun isDemo(t: Transaction): Boolean = t.source == EntrySource.DEMO || t.id.startsWith(ID_PREFIX)

    /** About five weeks of history ending today, plus one record awaiting review and one failed payment. */
    fun generate(nowMs: Long, seed: Int = 7): List<Transaction> {
        val rnd = Random(seed)
        val today = IndiaTime.dateOf(nowMs)
        val out = ArrayList<Transaction>()
        var n = 0
        for (daysAgo in 35 downTo 0) {
            val date: LocalDate = today.minusDays(daysAgo.toLong())
            val dayStart = IndiaTime.day(date).startMs
            val perDay = rnd.nextInt(1, 5)
            for (i in 0 until perDay) {
                val t = templates[rnd.nextInt(templates.size)]
                // 08:00 to 21:59 IST, but never in the future.
                val at = dayStart + (8 * 60 + rnd.nextInt(14 * 60)) * 60_000L
                if (at > nowMs) continue
                out += tx(++n, t.merchant, t.categoryId, rnd.nextInt(t.minRupees, t.maxRupees + 1) * 100L, at, t.method)
            }
        }
        val recent = (nowMs - 2 * 60 * 60_000L).coerceAtLeast(IndiaTime.dayContaining(nowMs).startMs)
        out += tx(++n, "Unknown UPI payee (demo)", null, 8000, recent, PaymentMethod.UPI,
            review = ReviewState.NEEDS_REVIEW, confidence = 62, source = EntrySource.DEMO)
        out += tx(++n, "Bookstore (demo)", "education", 45000, recent - 60_000, PaymentMethod.UPI,
            status = PaymentStatus.FAILED)
        out += tx(++n, "Bookstore refund (demo)", "education", 12000, recent - 30_000, PaymentMethod.UPI,
            direction = Direction.REFUND)
        return out
    }

    private fun tx(
        n: Int, merchant: String, categoryId: String?, paise: Long, at: Long, method: PaymentMethod,
        direction: Direction = Direction.EXPENSE,
        status: PaymentStatus = PaymentStatus.SUCCESS,
        review: ReviewState = ReviewState.CONFIRMED,
        confidence: Int? = null,
        source: EntrySource = EntrySource.DEMO,
    ) = Transaction(
        id = "$ID_PREFIX${n.toString().padStart(4, '0')}",
        amountPaise = paise, occurredAt = at, direction = direction, paymentStatus = status,
        reviewState = review, merchant = merchant, categoryId = categoryId, paymentMethod = method,
        source = source, note = "Demo data", confidence = confidence, createdAt = at, updatedAt = at,
    )
}
