package app.moneytap.core

import app.moneytap.core.detect.BankSmsParser
import app.moneytap.core.detect.BankSmsParser.DropReason
import app.moneytap.core.detect.BankSmsParser.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Fixtures are SYNTHETIC. They copy the layout of real Axis Bank SMS that Kamal shared,
 * with every name, reference, account digit and phone number replaced.
 */
class BankSmsParserTest {
    private val sender = "AD-AXISBK-S"
    // 29-11-26 18:20:05 IST == 12:50:05 UTC
    private val printed = Instant.parse("2026-11-29T12:50:05Z").toEpochMilli()
    private val received = printed + 4_000

    private fun axisDebit(amount: String, payee: String, ref: String = "900000000001", kind: String = "P2M") =
        "INR $amount debited\nA/c no. XX0000\n29-11-26, 18:20:05\nUPI/$kind/$ref/$payee\nNot you? SMS BLOCKUPI Cust ID to 910000000000\nAxis Bank"

    private fun parsed(body: String, at: Long = received) =
        (BankSmsParser.parse(sender, body, at) as Outcome.Parsed).detected

    @Test fun merchantDebit() {
        val d = parsed(axisDebit("176.00", "Blinkit"))
        assertEquals(17600, d.amountPaise)
        assertTrue(d.isDebit)
        assertEquals("Blinkit", d.payee)
        assertEquals("900000000001", d.reference)
        assertEquals("P2M", d.upiKind)
        assertEquals("XX0000", d.accountMask)
        assertEquals(printed, d.occurredAt)
        assertTrue(d.confidence >= 90)
    }

    @Test fun personNameAcrossLines() {
        val d = parsed(axisDebit("55.00", "TEST\nPAYEE NAME"))
        assertEquals(5500, d.amountPaise)
        assertEquals("TEST PAYEE NAME", d.payee)
    }

    @Test fun indianGroupedAmount() {
        assertEquals(123456, parsed(axisDebit("1,234.56", "Store")).amountPaise)
    }

    @Test fun senderVariants() {
        for (s in listOf("AD-AXISBK", "VM-AXISBK-S", "jd-axisbk-t")) {
            assertTrue(s, BankSmsParser.parse(s, axisDebit("10.00", "X"), received) is Outcome.Parsed)
        }
    }

    @Test fun otherSendersAreDroppedUnread() {
        for (s in listOf("AD-HDFCBK", "+919999999999", "AXISBK", "AD-AXISBANK", "Mom")) {
            assertEquals(Outcome.Dropped(DropReason.SENDER_NOT_ALLOWED), BankSmsParser.parse(s, axisDebit("10.00", "X"), received))
        }
    }

    @Test fun otpsAreDroppedEvenFromTheBank() {
        val otp = "123456 is your OTP for txn of INR 500.00 on Axis Bank card XX0000. Do not share."
        assertEquals(Outcome.Dropped(DropReason.LOOKS_LIKE_OTP), BankSmsParser.parse(sender, otp, received))
    }

    @Test fun unknownMoneyFormatIsUnrecognisedNotGuessed() {
        val credit = "INR 500.00 credited to A/c no. XX0000 on 29-11-26 by UPI ref 900000000002. Axis Bank"
        assertEquals(Outcome.Unrecognised(BankSmsParser.Bank.AXIS), BankSmsParser.parse(sender, credit, received))
    }

    @Test fun promotionalIsNotATransaction() {
        val promo = "Get a pre-approved personal loan today! Click the link. Axis Bank"
        assertEquals(Outcome.Dropped(DropReason.NOT_A_TRANSACTION), BankSmsParser.parse(sender, promo, received))
    }

    @Test fun malformedAmountIsUnrecognised() {
        assertTrue(BankSmsParser.parse(sender, axisDebit("0.00", "X"), received) is Outcome.Unrecognised)
    }

    @Test fun delayedSmsFallsBackToReceiveTimeWithLowerConfidence() {
        val late = printed + 2 * 24 * 60 * 60_000L
        val d = parsed(axisDebit("80.00", "Canteen"), late)
        assertEquals(late, d.occurredAt)
        assertTrue(d.confidence < 90)
    }
}
