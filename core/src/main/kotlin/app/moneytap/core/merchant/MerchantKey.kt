package app.moneytap.core.merchant

/**
 * Normalises a merchant or payee name so "CAMPUS CANTEEN", "Campus  Canteen." and
 * "campus canteen" share one remembered category.
 */
object MerchantKey {
    fun of(name: String?): String? =
        name?.lowercase()
            ?.replace(Regex("""[^a-z0-9 ]"""), " ")
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            ?.ifBlank { null }

    /** "RAGHU KUMAR" -> "Raghu Kumar"; keeps short all-caps brands like "KFC" as they are. */
    fun display(name: String): String {
        val trimmed = name.trim().replace(Regex("""\s+"""), " ")
        if (trimmed.length <= 4) return trimmed
        if (trimmed != trimmed.uppercase()) return trimmed
        return trimmed.lowercase().split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    }
}

/** A remembered merchant -> category association, learned from the owner's confirmations. */
data class MerchantRule(
    val merchantKey: String,
    val categoryId: String,
    val confirmations: Int,
    /** When true, new detections for this merchant are confirmed without asking. Owner opt-in only. */
    val autoConfirm: Boolean,
)

object MerchantMemory {
    /** Suggest only after the owner has confirmed the same category at least once. */
    fun suggest(rule: MerchantRule?): String? = rule?.takeIf { it.confirmations >= 1 }?.categoryId

    /** Auto-confirm needs both the owner's opt-in for this merchant and the global setting. */
    fun shouldAutoConfirm(rule: MerchantRule?, globalAutoEnabled: Boolean, confidence: Int): Boolean =
        globalAutoEnabled && rule != null && rule.autoConfirm && rule.confirmations >= 2 && confidence >= 85

    fun learn(existing: MerchantRule?, key: String, categoryId: String): MerchantRule = when {
        existing == null -> MerchantRule(key, categoryId, 1, false)
        existing.categoryId == categoryId -> existing.copy(confirmations = existing.confirmations + 1)
        // The owner changed their mind: start counting again and drop auto-confirm.
        else -> MerchantRule(key, categoryId, 1, false)
    }
}
