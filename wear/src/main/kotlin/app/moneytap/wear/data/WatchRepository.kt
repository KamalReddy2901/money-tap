package app.moneytap.wear.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import app.moneytap.core.model.DefaultCategories
import app.moneytap.core.time.IndiaTime
import app.moneytap.sync.PhoneSummary
import app.moneytap.sync.SyncCategory
import app.moneytap.sync.SyncContract
import app.moneytap.sync.WatchExpense
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/** What every watch surface (app, tiles, complications) shows. Computed from cache + outbox. */
data class WatchSnapshot(
    val summary: PhoneSummary?,
    /** Today's total: the phone's figure plus watch expenses it hasn't confirmed yet. */
    val todayPaise: Long,
    val monthPaise: Long,
    val waitingCount: Int,
    val summaryIsToday: Boolean,
    val hideAmounts: Boolean,
) {
    val dailyBudget: Long? get() = summary?.dailyBudgetPaise
    val monthlyBudget: Long? get() = summary?.monthlyBudgetPaise
    val needsReview: Int get() = summary?.needsReviewCount ?: 0
    val categories: List<SyncCategory>
        get() = summary?.categories?.takeIf { it.isNotEmpty() } ?: DefaultCategories.all.map { SyncCategory(it.id, it.name, it.glyph) }
}

/**
 * Watch-side state. The phone is the source of truth; the watch keeps a cached summary
 * (in private SharedPreferences) and an outbox of its own unsynced expenses (Room).
 */
class WatchRepository(
    private val context: Context,
    private val db: WatchDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
    private val sender: suspend (WatchExpense) -> Unit = { e -> defaultSend(context, e) },
    private val deleter: suspend (String) -> Unit = { id -> defaultDelete(context, id) },
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("money_tap_watch", Context.MODE_PRIVATE)
    private val dao = db.outbox()
    private val _snapshot = MutableStateFlow(computeCached())
    val snapshot: StateFlow<WatchSnapshot> = _snapshot.asStateFlow()

    fun observeRecent(): Flow<List<OutboxEntity>> = dao.observeRecent()

    /** Saves locally first (works with no phone in range), then hands it to the Data Layer. */
    suspend fun addExpense(amountPaise: Long, categoryId: String?, note: String?, method: String = "CASH"): String {
        require(amountPaise > 0)
        val now = clock()
        val e = OutboxEntity(UUID.randomUUID().toString(), amountPaise, now, categoryId, note?.take(80), method, now, "QUEUED", now)
        dao.insert(e)
        refresh()
        trySend(e)
        return e.id
    }

    /** Re-sends anything not yet confirmed. Safe to repeat: the phone ignores ids it already has. */
    suspend fun retryPending() {
        dao.unsynced().forEach { trySend(it) }
    }

    private suspend fun trySend(e: OutboxEntity) {
        try {
            sender(WatchExpense(e.id, e.amountPaise, e.occurredAt, e.categoryId, e.note, e.method, e.createdAt))
            dao.setState(e.id, "SENT", clock())
        } catch (_: Exception) {
            // Stays QUEUED; retried on next launch or next summary from the phone.
        }
        refresh()
    }

    /** Called when the phone publishes a new summary. */
    suspend fun onSummary(summary: PhoneSummary) {
        prefs.edit().putString("summary", Base64.encodeToString(summary.toDataMap().toByteArray(), Base64.NO_WRAP)).apply()
        val acked = summary.ackedIds
        if (acked.isNotEmpty()) {
            val pending = dao.unsynced().map { it.id }.toSet()
            val done = acked.filter { it in pending }
            if (done.isNotEmpty()) {
                dao.markSynced(done, clock())
                done.forEach { runCatching { deleter(it) } }
            }
        }
        dao.prune(clock() - 7L * 24 * 60 * 60 * 1000)
        refresh()
        retryPending()
    }

    suspend fun refresh() {
        val unsynced = dao.unsynced()
        val today = IndiaTime.dayContaining(clock())
        val month = IndiaTime.monthContaining(clock())
        prefs.edit()
            .putLong("pendingToday", unsynced.filter { it.occurredAt in today }.sumOf { it.amountPaise })
            .putLong("pendingMonth", unsynced.filter { it.occurredAt in month }.sumOf { it.amountPaise })
            .putInt("waiting", unsynced.size)
            .apply()
        _snapshot.value = computeCached()
    }

    /** Cheap, synchronous read for tiles and complications. */
    fun computeCached(): WatchSnapshot {
        val summary = prefs.getString("summary", null)?.let {
            runCatching { PhoneSummary.fromDataMap(DataMap.fromByteArray(Base64.decode(it, Base64.NO_WRAP))) }.getOrNull()
        }
        val now = clock()
        val isToday = summary != null && IndiaTime.dateOf(summary.generatedAt) == IndiaTime.dateOf(now)
        val isThisMonth = summary != null && IndiaTime.monthOf(summary.generatedAt) == IndiaTime.monthOf(now)
        return WatchSnapshot(
            summary = summary,
            todayPaise = (if (isToday) summary.todayNetPaise else 0L) + prefs.getLong("pendingToday", 0),
            monthPaise = (if (isThisMonth) summary.monthNetPaise else 0L) + prefs.getLong("pendingMonth", 0),
            waitingCount = prefs.getInt("waiting", 0),
            summaryIsToday = isToday,
            hideAmounts = summary?.hideAmounts ?: false,
        )
    }

    companion object {
        suspend fun defaultSend(context: Context, e: WatchExpense) {
            val req = PutDataMapRequest.create(SyncContract.expensePath(e.id))
            req.dataMap.putAll(e.toDataMap())
            Wearable.getDataClient(context).putDataItem(req.asPutDataRequest().setUrgent()).await()
        }

        suspend fun defaultDelete(context: Context, id: String) {
            val uri = android.net.Uri.Builder().scheme("wear").path(SyncContract.expensePath(id)).build()
            Wearable.getDataClient(context).deleteDataItems(uri).await()
        }
    }
}
