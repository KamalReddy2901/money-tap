package app.moneytap.core

import app.moneytap.core.budget.BudgetMath
import app.moneytap.core.budget.BudgetMath.Level
import app.moneytap.core.export.BackupCrypto
import app.moneytap.core.export.CsvExport
import app.moneytap.core.insights.Insights
import app.moneytap.core.merchant.MerchantKey
import app.moneytap.core.merchant.MerchantMemory
import app.moneytap.core.merchant.MerchantRule
import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.Transaction
import app.moneytap.core.time.IndiaTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class BudgetInsightsExportTest {
    @Test fun noBudgetByDefault() {
        val s = BudgetMath.status(50000, null)
        assertEquals(Level.NONE, s.level)
        assertNull(s.remainingPaise)
    }

    @Test fun budgetLevels() {
        assertEquals(Level.OK, BudgetMath.status(7999, 10000).level)
        assertEquals(Level.WARNING, BudgetMath.status(8000, 10000).level)
        assertEquals(Level.WARNING, BudgetMath.status(10000, 10000).level)
        val over = BudgetMath.status(12000, 10000)
        assertEquals(Level.OVER, over.level)
        assertEquals(-2000L, over.remainingPaise)
        assertEquals(1000, over.usedPermille)
        assertEquals(0, BudgetMath.status(-500, 10000).usedPermille)
    }

    @Test fun pace() {
        assertEquals(1000, BudgetMath.pacePerDay(31000, 21000, 10))
        assertEquals(0, BudgetMath.pacePerDay(10000, 20000, 5))
    }

    @Test fun merchantKeysAndLearning() {
        assertEquals("campus canteen", MerchantKey.of("  CAMPUS  Canteen. "))
        assertNull(MerchantKey.of(" .. "))
        assertEquals("Test Payee Name", MerchantKey.display("TEST PAYEE NAME"))
        assertEquals("KFC", MerchantKey.display("KFC"))
        var r = MerchantMemory.learn(null, "canteen", "food")
        assertEquals("food", MerchantMemory.suggest(r))
        assertFalse(MerchantMemory.shouldAutoConfirm(r.copy(autoConfirm = true), true, 95))
        r = MerchantMemory.learn(r, "canteen", "food").copy(autoConfirm = true)
        assertTrue(MerchantMemory.shouldAutoConfirm(r, true, 95))
        assertFalse(MerchantMemory.shouldAutoConfirm(r, false, 95))
        assertFalse(MerchantMemory.shouldAutoConfirm(r, true, 70))
        val changed = MerchantMemory.learn(r, "canteen", "shopping")
        assertEquals(MerchantRule("canteen", "shopping", 1, false), changed)
    }

    private fun tx(id: String, paise: Long, at: Long, merchant: String?, dir: Direction = Direction.EXPENSE, note: String? = null) = Transaction(
        id = id, amountPaise = paise, occurredAt = at, direction = dir, paymentStatus = PaymentStatus.SUCCESS,
        reviewState = ReviewState.CONFIRMED, merchant = merchant, source = EntrySource.MANUAL_PHONE,
        createdAt = at, updatedAt = at, note = note, categoryId = "food",
    )

    @Test fun insights() {
        val now = Instant.parse("2026-11-15T06:30:00Z").toEpochMilli()
        val day = 24 * 60 * 60_000L
        val list = listOf(
            tx("a", 8000, now, "Canteen"), tx("b", 2000, now - day, "CANTEEN"),
            tx("c", 50000, now - 2 * day, "Bookstore"), tx("d", 10000, now - 2 * day, "Bookstore", Direction.REFUND),
            tx("e", 30000, now - 31 * day, "Canteen"),
        )
        val top = Insights.topMerchants(list, IndiaTime.monthContaining(now))
        assertEquals(listOf(40000L, 10000L), top.map { it.netPaise })
        assertEquals(2, top[1].count)
        val months = Insights.lastMonths(list, now, 3)
        assertEquals(listOf("Sep", "Oct", "Nov"), months.map { it.label })
        assertEquals(listOf(0L, 30000L, 50000L), months.map { it.netPaise })
        val cmp = Insights.monthToDate(list, now)
        assertEquals(50000, cmp.currentPaise)
        assertEquals(30000, cmp.previousPaise)
        assertEquals(66, cmp.changePercent)
        val week = Insights.weekOf(LocalDate.of(2026, 11, 15)) // a Sunday
        assertEquals(IndiaTime.day(LocalDate.of(2026, 11, 9)).startMs, week.startMs)
    }

    @Test fun csv() {
        val at = Instant.parse("2026-11-29T12:50:05Z").toEpochMilli()
        val csv = CsvExport.write(listOf(tx("x", 5550, at, "Tea, \"special\"", note = "=SUM(A1)")), mapOf("food" to "Food & drinks"))
        val line = csv.split("\r\n")[1]
        assertEquals("x,2026-11-29,18:20:05,EXPENSE,SUCCESS,CONFIRMED,55.50,\"Tea, \"\"special\"\"\",Food & drinks,OTHER,MANUAL_PHONE,,'=SUM(A1)", line)
        assertEquals("0.05", CsvExport.rupees(5))
    }

    @Test fun backupCryptoRoundTrip() {
        val plain = """{"hello":"₹80"}"""
        val enc = BackupCrypto.encrypt(plain, "correct horse".toCharArray(), iterations = 10_000)
        assertTrue(BackupCrypto.isEncrypted(enc))
        assertFalse(enc.contains("hello"))
        assertEquals(plain, BackupCrypto.decrypt(enc, "correct horse".toCharArray()))
        assertThrows(BackupCrypto.WrongPassphraseOrCorrupt::class.java) { BackupCrypto.decrypt(enc, "wrong horse!".toCharArray()) }
        val tampered = enc.dropLast(4) + "AAAA"
        assertThrows(BackupCrypto.WrongPassphraseOrCorrupt::class.java) { BackupCrypto.decrypt(tampered, "correct horse".toCharArray()) }
        assertThrows(IllegalArgumentException::class.java) { BackupCrypto.encrypt(plain, "short".toCharArray()) }
    }
}
