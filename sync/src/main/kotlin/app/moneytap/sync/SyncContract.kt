package app.moneytap.sync

import com.google.android.gms.wearable.DataMap

/**
 * Phone <-> watch contract over the Wear OS Data Layer. Versioned so either side can be
 * updated first: a receiver ignores payloads with a newer major [SCHEMA] than it understands.
 *
 * Durable transfer only (DataClient). Messages are never used for money.
 *
 *  - Watch writes one DataItem per queued expense at  /moneytap/v1/expense/<uuid>.
 *  - Phone ingests it idempotently (the uuid is the transaction id) and publishes
 *    /moneytap/v1/summary, which lists the ids it has stored (acks).
 *  - Watch sees its id acked, marks the outbox row SYNCED and deletes its DataItem.
 *
 * What crosses the link is minimal: amount, category, a short note and summary totals.
 * Raw SMS or notifications never do. See docs/ARCHITECTURE.md and docs/PRIVACY.md.
 */
object SyncContract {
    const val SCHEMA = 1
    const val EXPENSE_PREFIX = "/moneytap/v1/expense/"
    const val SUMMARY_PATH = "/moneytap/v1/summary"
    const val MAX_ACKS = 300

    fun expensePath(id: String) = EXPENSE_PREFIX + id
}

/** An expense created on the watch, waiting for the phone. */
data class WatchExpense(
    val id: String,
    val amountPaise: Long,
    val occurredAt: Long,
    val categoryId: String?,
    val note: String?,
    val method: String, // PaymentMethod name
    val createdAt: Long,
) {
    fun toDataMap(): DataMap = DataMap().apply {
        putInt("schema", SyncContract.SCHEMA)
        putString("id", id)
        putLong("amountPaise", amountPaise)
        putLong("occurredAt", occurredAt)
        categoryId?.let { putString("categoryId", it) }
        note?.let { putString("note", it.take(80)) }
        putString("method", method)
        putLong("createdAt", createdAt)
    }

    companion object {
        fun fromDataMap(m: DataMap): WatchExpense? {
            if (m.getInt("schema", 0) !in 1..SyncContract.SCHEMA) return null
            val id = m.getString("id") ?: return null
            val amount = m.getLong("amountPaise", 0)
            if (amount <= 0 || id.isBlank()) return null
            return WatchExpense(
                id = id,
                amountPaise = amount,
                occurredAt = m.getLong("occurredAt"),
                categoryId = m.getString("categoryId"),
                note = m.getString("note"),
                method = m.getString("method") ?: "CASH",
                createdAt = m.getLong("createdAt"),
            )
        }
    }
}

data class SyncCategory(val id: String, val name: String, val glyph: String)
data class SyncPreset(val id: String, val label: String, val amountPaise: Long, val categoryId: String?)
data class SyncRecent(val title: String, val amountPaise: Long, val occurredAt: Long, val needsReview: Boolean)

/** Everything the watch shows, computed on the phone (the authoritative ledger). */
data class PhoneSummary(
    val generatedAt: Long,
    val todayNetPaise: Long,
    val monthNetPaise: Long,
    val dailyBudgetPaise: Long?,
    val monthlyBudgetPaise: Long?,
    val needsReviewCount: Int,
    val hideAmounts: Boolean,
    val demoMode: Boolean,
    val categories: List<SyncCategory>,
    val presets: List<SyncPreset>,
    val recent: List<SyncRecent>,
    val ackedIds: List<String>,
) {
    fun toDataMap(): DataMap = DataMap().apply {
        putInt("schema", SyncContract.SCHEMA)
        putLong("generatedAt", generatedAt)
        putLong("todayNetPaise", todayNetPaise)
        putLong("monthNetPaise", monthNetPaise)
        putLong("dailyBudgetPaise", dailyBudgetPaise ?: -1)
        putLong("monthlyBudgetPaise", monthlyBudgetPaise ?: -1)
        putInt("needsReviewCount", needsReviewCount)
        putBoolean("hideAmounts", hideAmounts)
        putBoolean("demoMode", demoMode)
        putDataMapArrayList("categories", ArrayList(categories.map { c ->
            DataMap().apply { putString("id", c.id); putString("name", c.name); putString("glyph", c.glyph) }
        }))
        putDataMapArrayList("presets", ArrayList(presets.map { p ->
            DataMap().apply {
                putString("id", p.id); putString("label", p.label); putLong("amountPaise", p.amountPaise)
                p.categoryId?.let { putString("categoryId", it) }
            }
        }))
        putDataMapArrayList("recent", ArrayList(recent.map { r ->
            DataMap().apply {
                putString("title", r.title); putLong("amountPaise", r.amountPaise)
                putLong("occurredAt", r.occurredAt); putBoolean("needsReview", r.needsReview)
            }
        }))
        putStringArray("ackedIds", ackedIds.takeLast(SyncContract.MAX_ACKS).toTypedArray())
    }

    companion object {
        fun fromDataMap(m: DataMap): PhoneSummary? {
            if (m.getInt("schema", 0) !in 1..SyncContract.SCHEMA) return null
            return PhoneSummary(
                generatedAt = m.getLong("generatedAt"),
                todayNetPaise = m.getLong("todayNetPaise"),
                monthNetPaise = m.getLong("monthNetPaise"),
                dailyBudgetPaise = m.getLong("dailyBudgetPaise", -1).takeIf { it > 0 },
                monthlyBudgetPaise = m.getLong("monthlyBudgetPaise", -1).takeIf { it > 0 },
                needsReviewCount = m.getInt("needsReviewCount"),
                hideAmounts = m.getBoolean("hideAmounts"),
                demoMode = m.getBoolean("demoMode"),
                categories = m.getDataMapArrayList("categories").orEmpty().mapNotNull { c ->
                    SyncCategory(c.getString("id") ?: return@mapNotNull null, c.getString("name") ?: "", c.getString("glyph") ?: "•")
                },
                presets = m.getDataMapArrayList("presets").orEmpty().mapNotNull { p ->
                    SyncPreset(p.getString("id") ?: return@mapNotNull null, p.getString("label") ?: "", p.getLong("amountPaise"), p.getString("categoryId"))
                },
                recent = m.getDataMapArrayList("recent").orEmpty().map { r ->
                    SyncRecent(r.getString("title") ?: "", r.getLong("amountPaise"), r.getLong("occurredAt"), r.getBoolean("needsReview"))
                },
                ackedIds = m.getStringArray("ackedIds")?.toList().orEmpty(),
            )
        }
    }
}
