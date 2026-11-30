package app.moneytap.wear

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.moneytap.sync.PhoneSummary
import app.moneytap.sync.WatchExpense
import app.moneytap.wear.complications.short
import app.moneytap.wear.data.WatchDatabase
import app.moneytap.wear.data.WatchRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class WatchSyncTest {
    private val ctx: Application = ApplicationProvider.getApplicationContext()
    private lateinit var db: WatchDatabase
    private var clock = Instant.parse("2026-11-30T06:30:00Z").toEpochMilli() // 12:00 IST
    private var phoneReachable = false
    private val sent = mutableListOf<WatchExpense>()
    private val deleted = mutableListOf<String>()
    private lateinit var repo: WatchRepository

    @Before fun setUp() {
        ctx.getSharedPreferences("money_tap_watch", 0).edit().clear().commit()
        db = WatchDatabase.inMemory(ctx)
        repo = WatchRepository(ctx, db, { clock },
            sender = { e -> if (!phoneReachable) error("offline"); sent += e },
            deleter = { deleted += it })
    }

    @After fun tearDown() = db.close()

    private fun summary(today: Long, acked: List<String>, at: Long = clock) =
        PhoneSummary(at, today, today * 3, 30000, null, 1, false, false, emptyList(), emptyList(), emptyList(), acked)

    @Test fun offlineExpenseIsQueuedAndCountsTowardToday() = runBlocking<Unit> {
        repo.addExpense(4000, "transport", "Auto")
        val s = repo.snapshot.value
        assertEquals(4000, s.todayPaise)
        assertEquals(1, s.waitingCount)
        assertTrue(sent.isEmpty())
        assertEquals("QUEUED", repo.observeRecent().first().single().state)
    }

    @Test fun retryAfterReconnectSendsOnceAndAckClearsIt() = runBlocking<Unit> {
        val id = repo.addExpense(4000, "transport", "Auto")
        phoneReachable = true
        repo.retryPending()
        repo.retryPending() // a duplicate retry is harmless: same id
        assertEquals(listOf(id, id), sent.map { it.id })
        assertEquals("SENT", repo.observeRecent().first().single().state)
        // Phone stored it (its total now includes it) and acks the id.
        repo.onSummary(summary(today = 4000, acked = listOf(id)))
        val s = repo.snapshot.value
        assertEquals(4000, s.todayPaise) // not double counted
        assertEquals(0, s.waitingCount)
        assertEquals(listOf(id), deleted)
        assertEquals("SYNCED", repo.observeRecent().first().single().state)
    }

    @Test fun duplicateSummaryEventsAreHarmless() = runBlocking<Unit> {
        phoneReachable = true
        val id = repo.addExpense(2000, "food", "Tea")
        repo.onSummary(summary(2000, listOf(id)))
        repo.onSummary(summary(2000, listOf(id)))
        assertEquals(2000, repo.snapshot.value.todayPaise)
        assertEquals(1, deleted.size)
    }

    @Test fun yesterdaysSummaryDoesNotCountAsToday() = runBlocking<Unit> {
        repo.onSummary(summary(9000, emptyList(), at = clock - 24 * 60 * 60 * 1000L))
        assertEquals(0, repo.snapshot.value.todayPaise)
        assertTrue(!repo.snapshot.value.summaryIsToday)
    }

    @Test fun survivesRestart() = runBlocking<Unit> {
        repo.addExpense(8000, "food", "Lunch")
        val again = WatchRepository(ctx, db, { clock }, sender = { error("offline") }, deleter = {})
        again.refresh()
        assertEquals(8000, again.snapshot.value.todayPaise)
        assertEquals(1, again.snapshot.value.waitingCount)
    }

    @Test fun compactAmounts() {
        assertEquals("₹840", short(84000, false))
        assertEquals("₹1.2k", short(123400, false))
        assertEquals("₹12k", short(1234500, false))
        assertEquals("₹1.2L", short(12345600, false))
        assertEquals("•••", short(84000, true))
    }
}
