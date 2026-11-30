package app.moneytap.phone

import android.content.Context
import app.moneytap.phone.data.LedgerDatabase
import app.moneytap.phone.data.LedgerRepository
import app.moneytap.phone.data.SettingsStore
import app.moneytap.phone.detect.DetectionProcessor
import app.moneytap.phone.detect.Notifier
import app.moneytap.phone.sync.SummaryPublisher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Hand-written dependency container. Small app, no DI framework needed. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings = SettingsStore(appContext)

    private val realDb by lazy { LedgerDatabase.open(appContext, LedgerDatabase.Kind.REAL) }
    private val demoDb by lazy { LedgerDatabase.open(appContext, LedgerDatabase.Kind.DEMO) }

    /** The owner's real ledger. Detection and watch sync always write here, even in demo mode. */
    val real by lazy { LedgerRepository(realDb, LedgerDatabase.Kind.REAL) }
    val demo by lazy { LedgerRepository(demoDb, LedgerDatabase.Kind.DEMO) }

    fun ledger(demoMode: Boolean) = if (demoMode) demo else real
    val active: LedgerRepository get() = ledger(settings.current.demoMode)

    val activeFlow: Flow<LedgerRepository> =
        settings.state.map { it.demoMode }.distinctUntilChanged().map { ledger(it) }

    val notifier by lazy { Notifier(appContext, settings) }
    val publisher by lazy { SummaryPublisher(appContext, this) }
    val detection by lazy { DetectionProcessor(real, settings, notifier) { publisher.requestPublish() } }

    @OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun start() {
        scope.launch { real.ensureSeeded() }
        // Keep the watch summary and budget alerts current whenever the visible ledger changes.
        combine(activeFlow.flatMapLatest { it.observeAll() }, settings.state) { _, _ -> Unit }
            .debounce(800)
            .onEach {
                publisher.publish()
                notifier.checkBudget(this)
            }
            .launchIn(scope)
    }
}
