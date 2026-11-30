package app.moneytap.wear

import android.app.Application
import android.content.ComponentName
import android.content.Context
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import app.moneytap.wear.complications.MonthComplication
import app.moneytap.wear.complications.RemainingComplication
import app.moneytap.wear.complications.ReviewComplication
import app.moneytap.wear.complications.TodayComplication
import app.moneytap.wear.data.WatchDatabase
import app.moneytap.wear.data.WatchRepository
import app.moneytap.wear.tiles.DailyTileService
import app.moneytap.wear.tiles.MonthTileService
import app.moneytap.wear.tiles.QuickTileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class WearApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repo by lazy { WatchRepository(this, WatchDatabase.open(this)) }

    override fun onCreate() {
        super.onCreate()
        scope.launch { repo.refresh(); repo.retryPending() }
        // Any change to what the watch shows refreshes tiles and complications.
        repo.snapshot.drop(1).onEach { refreshGlanceables(this) }.launchIn(scope)
    }

    companion object {
        fun refreshGlanceables(context: Context) {
            val updater = TileService.getUpdater(context)
            listOf(DailyTileService::class.java, QuickTileService::class.java, MonthTileService::class.java).forEach { updater.requestUpdate(it) }
            listOf(TodayComplication::class.java, RemainingComplication::class.java, MonthComplication::class.java, ReviewComplication::class.java).forEach {
                ComplicationDataSourceUpdateRequester.create(context, ComponentName(context, it)).requestUpdateAll()
            }
        }
    }
}

val Context.wearApp: WearApp get() = applicationContext as WearApp
