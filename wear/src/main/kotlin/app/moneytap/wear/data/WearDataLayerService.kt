package app.moneytap.wear.data

import app.moneytap.sync.PhoneSummary
import app.moneytap.sync.SyncContract
import app.moneytap.wear.wearApp
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.runBlocking

/** Receives the phone's summary (totals, categories, presets, acks) even when the app is closed. */
class WearDataLayerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        val latest = events.lastOrNull { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path == SyncContract.SUMMARY_PATH }
            ?.let { PhoneSummary.fromDataMap(DataMapItem.fromDataItem(it.dataItem).dataMap) } ?: return
        runBlocking { applicationContext.wearApp.repo.onSummary(latest) }
    }
}
