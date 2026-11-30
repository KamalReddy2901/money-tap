package app.moneytap.phone

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.moneytap.core.demo.DemoLedger
import app.moneytap.core.ledger.LedgerMath
import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.Transaction
import app.moneytap.phone.backup.Backup
import app.moneytap.phone.data.LedgerDatabase
import app.moneytap.phone.data.LedgerRepository
import app.moneytap.phone.data.SettingsStore
import app.moneytap.phone.detect.DetectionProcessor
import app.moneytap.phone.detect.DetectionProcessor.Channel
import app.moneytap.phone.detect.DetectionProcessor.Result
import app.moneytap.phone.sync.PhoneDataLayerService
import app.moneytap.sync.PhoneSummary
import app.moneytap.sync.SyncCategory
import app.moneytap.sync.SyncPreset
import app.moneytap.sync.SyncRecent
import app.moneytap.sync.WatchExpense
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PhoneLedgerTest {
    private val ctx: Application = ApplicationProvider.getApplicationContext()
    private lateinit var realDb: LedgerDatabase
    private lateinit var demoDb: LedgerDatabase
    private lateinit var real: LedgerRepository
    private lateinit var demo: LedgerRepository
    private lateinit var settings: SettingsStore
    private lateinit var detection: DetectionProcessor

    // 29-11-26 18:20:05 IST
    private val printed = Instant.parse("2026-11-29T12:50:05Z").toEpochMilli()
    private var clock = printed + 5_000

    @Before fun setUp() = runBlocking<Unit> {
        realDb = LedgerDatabase.inMemory(ctx)
        demoDb = LedgerDatabase.inMemory(ctx)
        real = LedgerRepository(realDb, LedgerDatabase.Kind.REAL) { clock }
        demo = LedgerRepository(demoDb, LedgerDatabase.Kind.DEMO) { clock }
        real.ensureSeeded(); demo.ensureSeeded()
        settings = SettingsStore(ctx).also { it.clear(); it.update { s -> s.copy(smsDetection = true) } }
        detection = DetectionProcessor(real, settings, null, { clock }) {}
    }

    @After fun tearDown() { realDb.close(); demoDb.close() }

    private fun sms(amount: String, payee: String, ref: String) =
        "INR $amount debited\nA/c no. XX0000\n29-11-26, 18:20:05\nUPI/P2M/$ref/$payee\nNot you? SMS BLOCKUPI Cust ID to 910000000000\nAxis Bank"

    private fun manual(id: String, paise: Long, at: Long = printed, merchant: String? = null) = Transaction(
        id = id, amountPaise = paise, occurredAt = at, direction = Direction.EXPENSE, paymentStatus = PaymentStatus.SUCCESS,
        reviewState = ReviewState.CONFIRMED, merchant = merchant, categoryId = "food", source = EntrySource.MANUAL_PHONE,
        createdAt = at, updatedAt = at,
    )

    @Test fun seedsDefaultCategoriesAndDemoStaysSeparate() = runBlocking<Unit> {
        assertEquals(10, real.categories().size)
        assertTrue(real.everything().isEmpty())
        assertTrue(demo.everything().size > 30)
        assertTrue(demo.everything().all { DemoLedger.isDemo(it) })
    }

    @Test fun realLedgerRefusesDemoRecords() = runBlocking<Unit> {
        val d = demo.everything().first()
        assertThrows(IllegalArgumentException::class.java) { runBlocking { real.save(d) } }
        assertTrue(real.everything().isEmpty())
    }

    @Test fun softDeleteAndUndo() = runBlocking<Unit> {
        real.save(manual("a", 8000))
        real.delete("a")
        assertEquals(0, LedgerMath.summarize(real.everything()).spentPaise)
        real.undoDelete("a")
        assertEquals(8000, LedgerMath.summarize(real.everything()).spentPaise)
    }

    @Test fun detectedSmsWaitsForReviewAndIsNotCounted() = runBlocking<Unit> {
        val r = detection.process("AD-AXISBK-S", sms("176.00", "Blinkit", "900000000001"), clock, Channel.SMS)
        assertTrue(r is Result.Added && r.needsReview)
        val t = real.everything().single()
        assertEquals(17600, t.amountPaise)
        assertEquals("Blinkit", t.merchant)
        assertEquals(printed, t.occurredAt)
        assertEquals(EntrySource.BANK_SMS, t.source)
        assertEquals(0, LedgerMath.summarize(real.everything()).spentPaise)
        assertEquals(1, real.needsReviewCount())
    }

    @Test fun sameSmsTwiceIsRecordedOnce() = runBlocking<Unit> {
        settings.update { it.copy(notificationDetection = true) }
        detection.process("AD-AXISBK-S", sms("55.00", "TEST PAYEE", "900000000002"), clock, Channel.SMS)
        val again = detection.process("AD-AXISBK-S", sms("55.00", "TEST PAYEE", "900000000002"), clock + 1000, Channel.NOTIFICATION)
        assertTrue(again is Result.AlreadyRecorded)
        assertEquals(1, real.everything().size)
        assertEquals("Test Payee", real.everything().single().merchant)
    }

    @Test fun twoRealPaymentsOfSameAmountAreBothKept() = runBlocking<Unit> {
        detection.process("AD-AXISBK-S", sms("80.00", "Canteen", "900000000003"), clock, Channel.SMS)
        detection.process("AD-AXISBK-S", sms("80.00", "Canteen", "900000000004"), clock, Channel.SMS)
        assertEquals(2, real.everything().size)
        assertTrue(real.everything().all { it.possibleDuplicateOf == null })
    }

    @Test fun deletedDetectionIsNotResurrectedByReplay() = runBlocking<Unit> {
        val r = detection.process("AD-AXISBK-S", sms("80.00", "Canteen", "900000000005"), clock, Channel.SMS) as Result.Added
        real.delete(r.id)
        val again = detection.process("AD-AXISBK-S", sms("80.00", "Canteen", "900000000005"), clock, Channel.BACKFILL)
        assertTrue(again is Result.AlreadyRecorded)
        assertNotNull(real.byId(r.id)!!.deletedAt)
    }

    @Test fun cashLoggedOnWatchThenSmsIsFlaggedAsPossibleDuplicate() = runBlocking<Unit> {
        real.save(manual("w1", 8000, at = printed - 60_000))
        val r = detection.process("AD-AXISBK-S", sms("80.00", "Canteen", "900000000006"), clock, Channel.SMS) as Result.Added
        assertEquals("w1", real.byId(r.id)!!.possibleDuplicateOf)
        real.mergeInto(r.id, "w1")
        val kept = real.byId("w1")!!
        assertEquals("900000000006", kept.externalRef)
        assertEquals(8000, LedgerMath.summarize(real.everything()).spentPaise)
    }

    @Test fun disabledOrUnrelatedMessagesAreIgnored() = runBlocking<Unit> {
        assertEquals(Result.Ignored, detection.process("AD-HDFCBK", sms("10.00", "X", "1"), clock, Channel.SMS))
        assertEquals(Result.Ignored, detection.process("AD-AXISBK-S", "123456 is your OTP. Axis Bank", clock, Channel.SMS))
        settings.update { it.copy(smsDetection = false) }
        assertEquals(Result.Disabled, detection.process("AD-AXISBK-S", sms("10.00", "X", "2"), clock, Channel.SMS))
        assertTrue(real.everything().isEmpty())
    }

    @Test fun confirmLearnsMerchantAndTrustedMerchantAutoConfirms() = runBlocking<Unit> {
        settings.update { it.copy(autoConfirmTrusted = true) }
        val a = detection.process("AD-AXISBK-S", sms("80.00", "Campus Canteen", "900000000007"), clock, Channel.SMS) as Result.Added
        real.confirm(a.id, "food")
        val b = detection.process("AD-AXISBK-S", sms("60.00", "CAMPUS CANTEEN", "900000000008"), clock + 600_000, Channel.SMS) as Result.Added
        assertEquals("food", real.byId(b.id)!!.categoryId) // suggested
        assertTrue(b.needsReview) // not trusted yet
        real.confirm(b.id, "food")
        real.setAutoConfirm("campus canteen", true)
        val c = detection.process("AD-AXISBK-S", sms("40.00", "Campus Canteen", "900000000009"), clock + 1_200_000, Channel.SMS) as Result.Added
        assertFalse(c.needsReview)
        assertEquals(18000, LedgerMath.summarize(real.everything()).spentPaise)
    }

    @Test fun watchExpenseIngestIsIdempotent() = runBlocking<Unit> {
        val e = WatchExpense("8b1c2f9e-0000-4000-8000-000000000001", 4000, printed, "transport", "Auto", "CASH", printed)
        val roundTripped = WatchExpense.fromDataMap(e.toDataMap())
        assertEquals(e, roundTripped)
        assertTrue(PhoneDataLayerService.ingest(real, roundTripped!!))
        assertFalse(PhoneDataLayerService.ingest(real, roundTripped))
        assertEquals(1, real.everything().size)
        assertEquals(listOf(e.id), real.recentWatchIds(10))
        assertEquals(EntrySource.MANUAL_WATCH, real.everything().single().source)
    }

    @Test fun summaryPayloadRoundTrips() {
        val s = PhoneSummary(1, 8000, 120000, 30000, null, 2, true, false,
            listOf(SyncCategory("food", "Food & drinks", "🍽")), listOf(SyncPreset("p", "Tea", 2000, "food")),
            listOf(SyncRecent("Canteen", 8000, 5, false)), listOf("a", "b"))
        assertEquals(s, PhoneSummary.fromDataMap(s.toDataMap()))
    }

    @Test fun backupRestoreNeverDuplicates() = runBlocking<Unit> {
        real.save(manual("a", 8000, merchant = "Canteen"))
        real.save(manual("b", 4000))
        real.learn("Canteen", "food")
        val json = Backup.export(real)
        // Restoring onto the same ledger adds nothing.
        val same = Backup.restore(real, json)
        assertEquals(0, same.added); assertEquals(2, same.skipped)
        // Restoring onto an empty phone brings everything back.
        real.wipe(); real.ensureSeeded()
        val fresh = Backup.restore(real, json)
        assertEquals(2, fresh.added)
        assertEquals(12000, LedgerMath.summarize(real.everything()).spentPaise)
        assertEquals("food", real.ruleFor("CANTEEN")!!.categoryId)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { Backup.restore(real, """{"hello":1}""") } }
    }
}
