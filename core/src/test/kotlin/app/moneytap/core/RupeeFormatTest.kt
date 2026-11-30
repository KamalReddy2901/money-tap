package app.moneytap.core

import app.moneytap.core.money.AmountInput
import app.moneytap.core.money.AmountInput.Reason
import app.moneytap.core.money.RupeeFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class RupeeFormatTest {
    @Test fun indianGrouping() {
        assertEquals("0", RupeeFormat.groupIndian(0))
        assertEquals("999", RupeeFormat.groupIndian(999))
        assertEquals("1,000", RupeeFormat.groupIndian(1000))
        assertEquals("12,345", RupeeFormat.groupIndian(12345))
        assertEquals("1,23,456", RupeeFormat.groupIndian(123456))
        assertEquals("12,34,567", RupeeFormat.groupIndian(1234567))
        assertEquals("1,00,00,000", RupeeFormat.groupIndian(10000000))
    }

    @Test fun formatsPaise() {
        assertEquals("₹80", RupeeFormat.format(8000))
        assertEquals("₹80.50", RupeeFormat.format(8050))
        assertEquals("₹0.05", RupeeFormat.format(5))
        assertEquals("₹1,23,456.78", RupeeFormat.format(12345678))
        assertEquals("₹80.00", RupeeFormat.format(8000, RupeeFormat.Paise.ALWAYS))
        assertEquals("₹80", RupeeFormat.format(8099, RupeeFormat.Paise.NEVER))
        assertEquals("−₹120", RupeeFormat.format(-12000))
        assertEquals("1,200", RupeeFormat.format(120000, symbol = false))
    }

    private fun ok(s: String) = (AmountInput.parse(s) as AmountInput.Result.Ok).paise
    private fun bad(s: String) = (AmountInput.parse(s) as AmountInput.Result.Invalid).reason

    @Test fun parsesAmounts() {
        assertEquals(8000, ok("80"))
        assertEquals(8050, ok("80.5"))
        assertEquals(8050, ok("80.50"))
        assertEquals(8000, ok("80."))
        assertEquals(120000, ok("1,200"))
        assertEquals(12345678, ok("₹ 1,23,456.78"))
        assertEquals(12345678, ok("123,456.78"))
        assertEquals(4000, ok("Rs. 40"))
        assertEquals(4000, ok("INR 40"))
        assertEquals(1, ok("0.01"))
    }

    @Test fun rejectsInsteadOfGuessing() {
        assertEquals(Reason.EMPTY, bad(""))
        assertEquals(Reason.EMPTY, bad("₹"))
        assertEquals(Reason.ZERO, bad("0"))
        assertEquals(Reason.ZERO, bad("0.00"))
        assertEquals(Reason.NEGATIVE, bad("-80"))
        assertEquals(Reason.TOO_MANY_DECIMALS, bad("80.505"))
        assertEquals(Reason.NOT_A_NUMBER, bad("eighty"))
        assertEquals(Reason.NOT_A_NUMBER, bad("1,2,3"))
        assertEquals(Reason.NOT_A_NUMBER, bad("80abc"))
        assertEquals(Reason.TOO_LARGE, bad("10,00,001"))
        assertEquals(Reason.TOO_LARGE, bad("99999999999999999999"))
    }

    @Test fun editableRoundTrip() {
        for (p in listOf(1L, 99L, 8000L, 8050L, 12345678L)) assertEquals(p, ok(AmountInput.toEditable(p)))
    }
}
