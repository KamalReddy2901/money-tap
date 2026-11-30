package app.moneytap.phone.detect

import app.moneytap.core.detect.BankSmsParser
import app.moneytap.core.detect.Dedup
import app.moneytap.core.merchant.MerchantKey
import app.moneytap.core.merchant.MerchantMemory
import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentMethod
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.Transaction
import app.moneytap.phone.data.LedgerRepository
import app.moneytap.phone.data.SettingsStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Turns a bank message into a ledger record. Always writes to the REAL ledger.
 * The raw text is passed in, parsed, and dropped; it is never stored or logged.
 */
class DetectionProcessor(
    private val ledger: LedgerRepository,
    private val settings: SettingsStore,
    private val notifier: Notifier?,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onChanged: () -> Unit,
) {
    enum class Channel { SMS, NOTIFICATION, BACKFILL }

    sealed interface Result {
        data class Added(val id: String, val needsReview: Boolean) : Result
        data class AlreadyRecorded(val existingId: String) : Result
        data object Ignored : Result
        data object Unrecognised : Result
        data object Disabled : Result
    }

    private val mutex = Mutex() // SMS and notification for the same payment can arrive together

    suspend fun process(sender: String, body: String, receivedAt: Long, channel: Channel): Result {
        val s = settings.current
        val enabled = when (channel) {
            Channel.SMS, Channel.BACKFILL -> s.smsDetection
            Channel.NOTIFICATION -> s.notificationDetection
        }
        if (!enabled) return Result.Disabled
        return when (val outcome = BankSmsParser.parse(sender, body, receivedAt)) {
            is BankSmsParser.Outcome.Dropped -> Result.Ignored
            is BankSmsParser.Outcome.Unrecognised -> {
                settings.update { it.copy(unrecognisedBankMessages = it.unrecognisedBankMessages + 1) }
                Result.Unrecognised
            }
            is BankSmsParser.Outcome.Parsed -> mutex.withLock { record(outcome.detected, channel) }
        }
    }

    private suspend fun record(d: BankSmsParser.Detected, channel: Channel): Result {
        val payee = d.payee?.let { MerchantKey.display(it) }
        val candidates = ledger.dedupCandidates(d.amountPaise, d.occurredAt, d.reference, Dedup.WINDOW_MS)
        val verdict = Dedup.check(Dedup.Candidate(d.amountPaise, Direction.EXPENSE, d.occurredAt, d.reference, payee), candidates)
        // A reference we have already seen (even on a record later deleted) is never recorded twice.
        if (verdict is Dedup.Verdict.Duplicate) return Result.AlreadyRecorded(verdict.existingId)
        if (d.reference != null && candidates.any { it.externalRef == d.reference && it.amountPaise == d.amountPaise }) {
            return Result.AlreadyRecorded(candidates.first { it.externalRef == d.reference }.id)
        }

        val rule = ledger.ruleFor(payee)?.let { app.moneytap.core.merchant.MerchantRule(it.merchantKey, it.categoryId, it.confirmations, it.autoConfirm) }
        val possibleDup = (verdict as? Dedup.Verdict.PossibleDuplicate)?.existingId
        val auto = possibleDup == null && MerchantMemory.shouldAutoConfirm(rule, settings.current.autoConfirmTrusted, d.confidence)
        val now = clock()
        val id = d.reference?.let { "sms-${d.bank.name.lowercase()}-$it" } ?: UUID.randomUUID().toString()
        val tx = Transaction(
            id = id,
            amountPaise = d.amountPaise,
            occurredAt = d.occurredAt,
            direction = if (d.isDebit) Direction.EXPENSE else Direction.INCOME,
            paymentStatus = PaymentStatus.SUCCESS,
            reviewState = if (auto) ReviewState.CONFIRMED else ReviewState.NEEDS_REVIEW,
            merchant = payee,
            categoryId = MerchantMemory.suggest(rule),
            paymentMethod = if (d.rail == "UPI") PaymentMethod.UPI else PaymentMethod.BANK_TRANSFER,
            source = if (channel == Channel.NOTIFICATION) EntrySource.NOTIFICATION else EntrySource.BANK_SMS,
            sourceApp = d.bank.label,
            externalRef = d.reference,
            accountMask = d.accountMask,
            confidence = d.confidence,
            possibleDuplicateOf = possibleDup,
            createdAt = now,
            updatedAt = now,
        )
        if (!ledger.insertIfAbsent(tx)) return Result.AlreadyRecorded(id)
        if (!auto && channel != Channel.BACKFILL) notifier?.notifyReview(tx, ledger.categories())
        onChanged()
        return Result.Added(id, !auto)
    }
}
