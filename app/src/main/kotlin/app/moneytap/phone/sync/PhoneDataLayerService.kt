package app.moneytap.phone.sync

import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentMethod
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.model.SyncState
import app.moneytap.core.model.Transaction
import app.moneytap.phone.container
import app.moneytap.sync.SyncContract
import app.moneytap.sync.WatchExpense
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.runBlocking

/**
 * Receives expenses queued on the watch. Processing is idempotent: the watch's UUID becomes the
 * transaction id, so a retried or replayed DataItem can never create a second record.
 */
class PhoneDataLayerService : WearableListenerService() {

    override fun onDataChanged(events: DataEventBuffer) {
        val expenses = events.filter { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path.orEmpty().startsWith(SyncContract.EXPENSE_PREFIX) }
            .mapNotNull { WatchExpense.fromDataMap(DataMapItem.fromDataItem(it.dataItem).dataMap) }
        if (expenses.isEmpty()) return
        val c = applicationContext.container
        // onDataChanged runs on a background thread; block so the work finishes before the service may stop.
        runBlocking {
            for (e in expenses) ingest(c.real, e)
            c.publisher.publish()
        }
    }

    companion object {
        suspend fun ingest(ledger: app.moneytap.phone.data.LedgerRepository, e: WatchExpense, now: Long = System.currentTimeMillis()): Boolean =
            ledger.insertIfAbsent(
                Transaction(
                    id = e.id,
                    amountPaise = e.amountPaise,
                    occurredAt = e.occurredAt,
                    direction = Direction.EXPENSE,
                    paymentStatus = PaymentStatus.SUCCESS,
                    reviewState = ReviewState.CONFIRMED,
                    categoryId = e.categoryId,
                    note = e.note,
                    paymentMethod = runCatching { PaymentMethod.valueOf(e.method) }.getOrDefault(PaymentMethod.CASH),
                    source = EntrySource.MANUAL_WATCH,
                    createdAt = e.createdAt,
                    updatedAt = now,
                    syncState = SyncState.SYNCED,
                    originDevice = "watch",
                ),
            )
    }
}
