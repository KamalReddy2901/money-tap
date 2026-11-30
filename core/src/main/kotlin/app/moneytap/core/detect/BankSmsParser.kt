package app.moneytap.core.detect

import app.moneytap.core.time.IndiaTime
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Deterministic, source-specific parsing of bank transaction SMS. Runs on the phone only.
 *
 * Design rules (see docs/PRIVACY.md):
 *  - The sender must be on the allowlist; everything else is dropped without being read further.
 *  - Messages that look like OTPs or authentication codes are dropped even from allowed senders.
 *  - Only formats verified against real (redacted) samples are parsed. An allowed sender with an
 *    unknown format yields [Outcome.Unrecognised], never a guess.
 *  - The raw body is never stored or logged; only the extracted fields leave this function.
 *
 * Verified formats (2026-11-30, Axis Bank, sender AD-AXISBK-S):
 *   "INR 55.00 debited A/c no. XX1234 29-11-26, 18:20:05 UPI/P2M/123456789012/SOME PAYEE Not you? SMS BLOCKUPI Cust ID to 91XXXXXXXXXX Axis Bank"
 */
object BankSmsParser {

    enum class Bank(val label: String) { AXIS("Axis Bank") }

    data class Detected(
        val bank: Bank,
        val amountPaise: Long,
        val isDebit: Boolean,
        /** Epoch ms from the timestamp printed in the SMS (IST); falls back to receive time if unreadable. */
        val occurredAt: Long,
        /** Masked account, e.g. "XX1234". Lets us tell the owner's accounts apart for own-transfer detection. */
        val accountMask: String?,
        val rail: String?,       // "UPI"
        val upiKind: String?,    // "P2M", "P2A", ...
        val reference: String?,  // UPI RRN, 12 digits
        val payee: String?,      // as printed; may be a person or a merchant
        /** 0..100. How sure we are this is a real, successful outgoing payment with the right amount. */
        val confidence: Int,
    )

    enum class DropReason { SENDER_NOT_ALLOWED, LOOKS_LIKE_OTP, NOT_A_TRANSACTION }

    sealed interface Outcome {
        data class Parsed(val detected: Detected) : Outcome
        /** Allowed sender, mentions money, but no verified format matched. Ask for a redacted sample. */
        data class Unrecognised(val bank: Bank) : Outcome
        data class Dropped(val reason: DropReason) : Outcome
    }

    // DLT sender ids look like "AD-AXISBK", "VM-AXISBK-S", "JD-AXISBK-T".
    private val axisSender = Regex("""^[A-Z]{2}-AXISBK(-[A-Z])?$""")

    private val otpHints = Regex("""\b(otp|one[- ]time password|password|passcode|verification code|cvv|pin)\b""", RegexOption.IGNORE_CASE)

    private val axisUpiDebit = Regex(
        """INR\s+([\d,]+(?:\.\d{1,2})?)\s+debited\s+A/c\s+no\.\s*(XX\d{3,6})\s+(\d{2}-\d{2}-\d{2}),\s*(\d{2}:\d{2}:\d{2})\s+UPI/([A-Z0-9]{2,4})/(\d{6,20})/(.+?)\s+Not you\?""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val moneyWords = Regex("""\b(debited|credited|INR|Rs\.?)\b""", RegexOption.IGNORE_CASE)
    private val dateFmt = DateTimeFormatter.ofPattern("dd-MM-yy")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")

    fun bankFor(sender: String): Bank? = when {
        axisSender.matches(sender.trim().uppercase()) -> Bank.AXIS
        else -> null
    }

    fun parse(sender: String, body: String, receivedAt: Long): Outcome {
        val bank = bankFor(sender) ?: return Outcome.Dropped(DropReason.SENDER_NOT_ALLOWED)
        if (otpHints.containsMatchIn(body)) return Outcome.Dropped(DropReason.LOOKS_LIKE_OTP)
        val text = body.replace(Regex("""\s+"""), " ").trim()
        return when (bank) {
            Bank.AXIS -> parseAxis(text, receivedAt)
        }
    }

    private fun parseAxis(text: String, receivedAt: Long): Outcome {
        val m = axisUpiDebit.find(text)
            ?: return if (moneyWords.containsMatchIn(text)) Outcome.Unrecognised(Bank.AXIS)
            else Outcome.Dropped(DropReason.NOT_A_TRANSACTION)
        val (amount, account, date, time, kind, ref, payee) = m.destructured
        val paise = toPaise(amount) ?: return Outcome.Unrecognised(Bank.AXIS)
        val printedAt = runCatching {
            LocalDate.parse(date, dateFmt).atTime(LocalTime.parse(time, timeFmt))
                .atZone(IndiaTime.ZONE).toInstant().toEpochMilli()
        }.getOrNull()
        // A printed time far from when the SMS arrived is suspicious (delayed or replayed SMS).
        val timeTrusted = printedAt != null && kotlin.math.abs(printedAt - receivedAt) <= 6 * 60 * 60_000L
        val cleanPayee = payee.trim().trimEnd('.', ',').replace(Regex("""\s+"""), " ").ifBlank { null }
        return Outcome.Parsed(
            Detected(
                bank = Bank.AXIS,
                amountPaise = paise,
                isDebit = true,
                occurredAt = if (timeTrusted) printedAt else receivedAt,
                accountMask = account.uppercase(),
                rail = "UPI",
                upiKind = kind.uppercase(),
                reference = ref,
                payee = cleanPayee,
                confidence = if (timeTrusted) 92 else 75,
            ),
        )
    }

    private fun toPaise(amount: String): Long? {
        val parts = amount.replace(",", "").split('.')
        val rupees = parts[0].toLongOrNull() ?: return null
        val frac = parts.getOrNull(1)?.padEnd(2, '0')?.toLongOrNull() ?: 0L
        val p = rupees * 100 + frac
        return if (p > 0) p else null
    }
}
