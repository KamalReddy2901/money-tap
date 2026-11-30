package app.moneytap.phone.backup

import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentMethod
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.SyncState
import app.moneytap.core.model.Transaction
import app.moneytap.phone.data.CategoryEntity
import app.moneytap.phone.data.LedgerRepository
import app.moneytap.phone.data.MerchantRuleEntity
import app.moneytap.phone.data.PresetEntity
import org.json.JSONArray
import org.json.JSONObject

/**
 * Portable JSON backup of the real ledger (format "money-tap-backup", version 1).
 * Restore never overwrites: records whose id already exists are skipped, so restoring the
 * same file twice, or onto a phone that already has some of the data, creates no duplicates.
 */
object Backup {
    const val FORMAT = "money-tap-backup"
    const val VERSION = 1

    data class RestoreReport(val added: Int, val skipped: Int, val categoriesAdded: Int)

    suspend fun export(ledger: LedgerRepository, now: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
        root.put("format", FORMAT).put("version", VERSION).put("exportedAt", now).put("currency", "INR")
        root.put("categories", JSONArray().apply {
            ledger.categoryEntities().forEach { c ->
                put(JSONObject().put("id", c.id).put("name", c.name).put("glyph", c.glyph).put("sortOrder", c.sortOrder)
                    .put("archived", c.archived).putOpt("monthlyBudgetPaise", c.monthlyBudgetPaise))
            }
        })
        root.put("merchantRules", JSONArray().apply {
            ledger.rules().forEach { r ->
                put(JSONObject().put("merchantKey", r.merchantKey).put("displayName", r.displayName).put("categoryId", r.categoryId)
                    .put("confirmations", r.confirmations).put("autoConfirm", r.autoConfirm))
            }
        })
        root.put("presets", JSONArray().apply {
            ledger.presets().forEach { p ->
                put(JSONObject().put("id", p.id).put("label", p.label).put("amountPaise", p.amountPaise)
                    .putOpt("categoryId", p.categoryId).put("sortOrder", p.sortOrder))
            }
        })
        root.put("transactions", JSONArray().apply {
            ledger.everything().filter { it.deletedAt == null }.forEach { t -> put(toJson(t)) }
        })
        return root.toString(1)
    }

    fun toJson(t: Transaction): JSONObject = JSONObject()
        .put("id", t.id).put("amountPaise", t.amountPaise).put("currency", t.currency).put("occurredAt", t.occurredAt)
        .put("direction", t.direction.name).put("paymentStatus", t.paymentStatus.name).put("reviewState", t.reviewState.name)
        .putOpt("merchant", t.merchant).putOpt("categoryId", t.categoryId).put("paymentMethod", t.paymentMethod.name)
        .put("source", t.source.name).putOpt("sourceApp", t.sourceApp).putOpt("externalRef", t.externalRef)
        .putOpt("accountMask", t.accountMask).putOpt("note", t.note).putOpt("confidence", t.confidence)
        .putOpt("linkedTransactionId", t.linkedTransactionId).put("createdAt", t.createdAt).put("updatedAt", t.updatedAt)
        .put("originDevice", t.originDevice)

    fun fromJson(o: JSONObject): Transaction = Transaction(
        id = o.getString("id"),
        amountPaise = o.getLong("amountPaise"),
        currency = o.optString("currency", "INR"),
        occurredAt = o.getLong("occurredAt"),
        direction = Direction.valueOf(o.getString("direction")),
        paymentStatus = PaymentStatus.valueOf(o.getString("paymentStatus")),
        reviewState = ReviewState.valueOf(o.getString("reviewState")),
        merchant = o.optStringOrNull("merchant"),
        categoryId = o.optStringOrNull("categoryId"),
        paymentMethod = runCatching { PaymentMethod.valueOf(o.getString("paymentMethod")) }.getOrDefault(PaymentMethod.OTHER),
        source = runCatching { EntrySource.valueOf(o.getString("source")) }.getOrDefault(EntrySource.IMPORT),
        sourceApp = o.optStringOrNull("sourceApp"),
        externalRef = o.optStringOrNull("externalRef"),
        accountMask = o.optStringOrNull("accountMask"),
        note = o.optStringOrNull("note"),
        confidence = if (o.has("confidence")) o.getInt("confidence") else null,
        linkedTransactionId = o.optStringOrNull("linkedTransactionId"),
        createdAt = o.getLong("createdAt"),
        updatedAt = o.getLong("updatedAt"),
        syncState = SyncState.SYNCED,
        originDevice = o.optString("originDevice", "phone"),
    )

    /** Throws IllegalArgumentException for files that are not Money Tap backups. */
    suspend fun restore(ledger: LedgerRepository, text: String): RestoreReport {
        val root = runCatching { JSONObject(text) }.getOrElse { throw IllegalArgumentException("Not a Money Tap backup") }
        require(root.optString("format") == FORMAT) { "Not a Money Tap backup" }
        require(root.optInt("version") in 1..VERSION) { "This backup was made by a newer version of Money Tap" }
        var catsAdded = 0
        root.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val c = arr.getJSONObject(i)
                val e = CategoryEntity(c.getString("id"), c.getString("name"), c.optString("glyph", "•"), c.optInt("sortOrder"),
                    c.optBoolean("archived"), if (c.has("monthlyBudgetPaise")) c.getLong("monthlyBudgetPaise") else null)
                if (ledger.insertCategoryIfAbsent(e)) catsAdded++
            }
        }
        val existingRules = ledger.rules().map { it.merchantKey }.toSet()
        root.optJSONArray("merchantRules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val r = arr.getJSONObject(i)
                if (r.getString("merchantKey") in existingRules) continue
                ledger.upsertRule(MerchantRuleEntity(r.getString("merchantKey"), r.optString("displayName"), r.getString("categoryId"),
                    r.optInt("confirmations", 1), r.optBoolean("autoConfirm"), System.currentTimeMillis()))
            }
        }
        val existingPresets = ledger.presets().map { it.id }.toSet()
        root.optJSONArray("presets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                if (p.getString("id") in existingPresets) continue
                ledger.savePreset(PresetEntity(p.getString("id"), p.getString("label"), p.getLong("amountPaise"),
                    p.optStringOrNull("categoryId"), p.optInt("sortOrder")))
            }
        }
        var added = 0; var skipped = 0
        root.optJSONArray("transactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val t = runCatching { fromJson(arr.getJSONObject(i)) }.getOrNull()
                if (t == null) { skipped++; continue }
                if (runCatching { ledger.insertIfAbsent(t) }.getOrDefault(false)) added++ else skipped++
            }
        }
        return RestoreReport(added, skipped, catsAdded)
    }

    private fun JSONObject.optStringOrNull(k: String): String? = if (has(k) && !isNull(k)) getString(k) else null
}
