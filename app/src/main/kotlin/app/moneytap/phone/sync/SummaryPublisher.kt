package app.moneytap.phone.sync

import android.content.Context
import android.util.Log
import app.moneytap.core.ledger.LedgerMath
import app.moneytap.core.time.IndiaTime
import app.moneytap.phone.AppContainer
import app.moneytap.sync.PhoneSummary
import app.moneytap.sync.SyncCategory
import app.moneytap.sync.SyncContract
import app.moneytap.sync.SyncPreset
import app.moneytap.sync.SyncRecent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/** Publishes the watch summary as one durable DataItem. Safe to call often; the Data Layer dedups identical data. */
class SummaryPublisher(private val context: Context, private val c: AppContainer) {
    private val lock = Mutex()

    fun requestPublish() { c.scope.launch { publish() } }

    suspend fun build(now: Long = System.currentTimeMillis()): PhoneSummary {
        val s = c.settings.current
        val ledger = c.active
        val month = ledger.between(IndiaTime.monthContaining(now))
        val todayRange = IndiaTime.dayContaining(now)
        val cats = ledger.categories().filter { !it.archived }
        val catNames = cats.associateBy { it.id }
        return PhoneSummary(
            generatedAt = now,
            todayNetPaise = LedgerMath.summarize(month, todayRange).netSpentPaise,
            monthNetPaise = LedgerMath.summarize(month).netSpentPaise,
            dailyBudgetPaise = s.dailyTargetPaise,
            monthlyBudgetPaise = s.monthlyBudgetPaise,
            needsReviewCount = ledger.needsReviewCount(),
            hideAmounts = s.hideAmountsOnWatch,
            demoMode = s.demoMode,
            categories = cats.map { SyncCategory(it.id, it.name, it.glyph) },
            presets = ledger.presets().map { SyncPreset(it.id, it.label, it.amountPaise, it.categoryId) },
            recent = month.filter { it.deletedAt == null }.take(5).map {
                SyncRecent(it.merchant ?: it.note ?: catNames[it.categoryId]?.name ?: "Expense", it.amountPaise, it.occurredAt, it.needsReview)
            },
            // Acks always come from the real ledger: that is where watch expenses are stored.
            ackedIds = c.real.recentWatchIds(SyncContract.MAX_ACKS),
        )
    }

    suspend fun publish() = lock.withLock {
        try {
            val summary = build()
            val req = PutDataMapRequest.create(SyncContract.SUMMARY_PATH)
            req.dataMap.putAll(summary.toDataMap())
            Wearable.getDataClient(context).putDataItem(req.asPutDataRequest().setUrgent()).await()
        } catch (e: Exception) {
            // No watch paired or Play services unavailable: the phone works fine on its own.
            Log.i("MoneyTap", "Watch summary not published: ${e.javaClass.simpleName}")
        }
    }
}
