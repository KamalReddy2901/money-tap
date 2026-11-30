package app.moneytap.core.model

/** Which way money moved, from the owner's point of view. */
enum class Direction {
    /** Money spent. Counts toward spending. */
    EXPENSE,
    /** Money received from someone else. Never counts as spending. */
    INCOME,
    /** Money returned for an earlier expense. Reduces net spending in the period it arrives. */
    REFUND,
    /** Between the owner's own accounts or wallets. Never spending, never income. */
    OWN_TRANSFER,
}

/** What the payment rail says happened. Only SUCCESS ever reaches totals. */
enum class PaymentStatus { SUCCESS, PENDING, FAILED, REVERSED, REQUESTED }

/**
 * Whether the owner trusts this record. Manual entries are CONFIRMED at once.
 * Automatic detections (v0.3) start as NEEDS_REVIEW unless the merchant is trusted.
 */
enum class ReviewState { CONFIRMED, NEEDS_REVIEW, REJECTED }

enum class PaymentMethod { CASH, UPI, CARD, BANK_TRANSFER, WALLET, OTHER }

/** Where a record came from. DEMO records only ever live in the separate demo database. */
enum class EntrySource { MANUAL_PHONE, MANUAL_WATCH, BANK_SMS, NOTIFICATION, IMPORT, DEMO }

/** Sync bookkeeping for the phone-watch link (v0.2). The phone ledger is authoritative. */
enum class SyncState { LOCAL_ONLY, QUEUED, SYNCED }

/**
 * One ledger record. Amounts are always positive integer paise; [direction] carries the sign.
 * Times are epoch milliseconds (UTC instants); calendar logic lives in [app.moneytap.core.time.IndiaTime].
 */
data class Transaction(
    val id: String,
    val amountPaise: Long,
    val currency: String = "INR",
    val occurredAt: Long,
    val direction: Direction,
    val paymentStatus: PaymentStatus,
    val reviewState: ReviewState,
    val merchant: String? = null,
    val categoryId: String? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.OTHER,
    val source: EntrySource,
    val sourceApp: String? = null,
    val externalRef: String? = null,
    /** Masked account from a bank alert, e.g. "XX1234". */
    val accountMask: String? = null,
    val note: String? = null,
    /** 0..100 for automatic detections; null for manual entries, where it does not apply. */
    val confidence: Int? = null,
    /** For a refund or reversal: the expense it relates to, when known. */
    val linkedTransactionId: String? = null,
    /** Set when dedup thinks this may be the same payment as another record; the owner decides. */
    val possibleDuplicateOf: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    /** Soft delete, so undo works and the watch can be told about the deletion. */
    val deletedAt: Long? = null,
    val syncState: SyncState = SyncState.LOCAL_ONLY,
    /** "phone" or "watch"; which device created the record. */
    val originDevice: String = "phone",
) {
    init {
        require(amountPaise > 0) { "amountPaise must be positive; direction carries the sign" }
        require(currency == "INR") { "only INR is supported in v1" }
        require(confidence == null || confidence in 0..100) { "confidence must be 0..100" }
    }

    /** True when this record is trusted, successful and not deleted. */
    val isSettled: Boolean
        get() = deletedAt == null && reviewState == ReviewState.CONFIRMED && paymentStatus == PaymentStatus.SUCCESS

    val needsReview: Boolean
        get() = deletedAt == null && reviewState == ReviewState.NEEDS_REVIEW
}
