package app.moneytap.phone.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.moneytap.core.budget.BudgetMath
import app.moneytap.core.export.BackupCrypto
import app.moneytap.core.export.CsvExport
import app.moneytap.core.ledger.LedgerMath
import app.moneytap.core.model.Transaction
import app.moneytap.core.time.IndiaTime
import app.moneytap.phone.backup.Backup
import app.moneytap.phone.container
import app.moneytap.phone.data.AppSettings
import app.moneytap.phone.data.CategoryEntity
import app.moneytap.phone.data.MerchantRuleEntity
import app.moneytap.phone.data.PresetEntity
import app.moneytap.phone.detect.SmsBackfill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DashboardUi(
    val today: LedgerMath.Summary,
    val month: LedgerMath.Summary,
    val monthBudget: BudgetMath.Status,
    val dailyTarget: BudgetMath.Status,
    val averagePerDay: Long,
    val paceRemainingPerDay: Long?,
    val breakdown: List<Pair<CategoryEntity?, LedgerMath.CategoryShare>>,
    val recent: List<Transaction>,
    val needsReview: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    val settings: StateFlow<AppSettings> = c.settings.state

    /** Ticks every 30 s so "today" rolls over at IST midnight without a restart. */
    private val now = flow { while (true) { emit(System.currentTimeMillis()); delay(30_000) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, System.currentTimeMillis())

    val transactions: StateFlow<List<Transaction>> = c.activeFlow.flatMapLatest { it.observeAll() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val categories: StateFlow<List<CategoryEntity>> = c.activeFlow.flatMapLatest { it.observeCategories() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val presets: StateFlow<List<PresetEntity>> = c.activeFlow.flatMapLatest { it.observePresets() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val rules: StateFlow<List<MerchantRuleEntity>> = c.activeFlow.flatMapLatest { it.observeRules() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val nowMs: StateFlow<Long> = now

    val dashboard: StateFlow<DashboardUi?> = combine(transactions, categories, settings, now) { tx, cats, s, t ->
        val monthRange = IndiaTime.monthContaining(t)
        val month = LedgerMath.summarize(tx, monthRange)
        val today = LedgerMath.summarize(tx, IndiaTime.dayContaining(t))
        val byId = cats.associateBy { it.id }
        val date = IndiaTime.dateOf(t)
        val daysLeft = date.lengthOfMonth() - date.dayOfMonth + 1
        DashboardUi(
            today = today,
            month = month,
            monthBudget = BudgetMath.status(month.netSpentPaise, s.monthlyBudgetPaise, s.warnAtPercent),
            dailyTarget = BudgetMath.status(today.netSpentPaise, s.dailyTargetPaise, s.warnAtPercent),
            averagePerDay = LedgerMath.averagePerDay(month.netSpentPaise, IndiaTime.daysElapsedInMonth(t)),
            paceRemainingPerDay = s.monthlyBudgetPaise?.let { BudgetMath.pacePerDay(it, month.netSpentPaise, daysLeft) },
            breakdown = LedgerMath.byCategory(tx, monthRange).map { byId[it.categoryId] to it },
            recent = tx.take(8),
            needsReview = tx.count { it.needsReview },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<UiMessage> = _messages

    data class UiMessage(val text: String, val undoDeleteId: String? = null)

    private fun say(text: String, undo: String? = null) { _messages.tryEmit(UiMessage(text, undo)) }

    // ---- transactions ----
    fun save(t: Transaction, learnCategory: Boolean) = viewModelScope.launch {
        c.active.save(t)
        if (learnCategory && t.categoryId != null && t.merchant != null) c.active.learn(t.merchant, t.categoryId!!)
        say("Saved")
    }

    fun delete(id: String) = viewModelScope.launch { c.active.delete(id); say("Deleted", undo = id) }
    fun undoDelete(id: String) = viewModelScope.launch { c.active.undoDelete(id) }
    fun confirm(id: String, categoryId: String?) = viewModelScope.launch { c.active.confirm(id, categoryId); c.notifier.cancel(id) }
    fun reject(id: String) = viewModelScope.launch { c.active.reject(id); c.notifier.cancel(id) }
    fun merge(dupId: String, keepId: String) = viewModelScope.launch { c.active.mergeInto(dupId, keepId); c.notifier.cancel(dupId); say("Merged") }
    fun keepBoth(id: String, categoryId: String?) = confirm(id, categoryId)

    // ---- settings ----
    fun updateSettings(block: (AppSettings) -> AppSettings) {
        val before = c.settings.current.demoMode
        c.settings.update(block)
        if (!before && c.settings.current.demoMode) viewModelScope.launch { c.demo.ensureSeeded() }
    }

    // ---- categories, presets, merchants ----
    fun saveCategory(cat: CategoryEntity) = viewModelScope.launch { c.active.saveCategory(cat) }
    fun reorderCategories(list: List<CategoryEntity>) = viewModelScope.launch {
        c.active.saveCategories(list.mapIndexed { i, e -> e.copy(sortOrder = i) })
    }
    fun savePreset(p: PresetEntity) = viewModelScope.launch { c.active.savePreset(p) }
    fun deletePreset(id: String) = viewModelScope.launch { c.active.deletePreset(id) }
    fun setAutoConfirm(key: String, on: Boolean) = viewModelScope.launch { c.active.setAutoConfirm(key, on) }
    fun forgetMerchant(key: String) = viewModelScope.launch { c.active.forgetMerchant(key) }

    // ---- detection ----
    fun backfill(days: Int) = viewModelScope.launch {
        val r = withContext(Dispatchers.IO) { SmsBackfill.run(getApplication(), c.detection, days) }
        say("Scanned ${r.scanned} bank SMS: ${r.added} new for review, ${r.alreadyRecorded} already recorded" +
            if (r.unrecognised > 0) ", ${r.unrecognised} in a format I don't know yet" else "")
    }

    // ---- export / backup ----
    fun exportCsv(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        val names = c.active.categories().associate { it.id to it.name }
        val csv = CsvExport.write(c.active.everything(), names)
        write(uri, csv)
        say("CSV exported. It is not encrypted; keep it somewhere private.")
    }

    fun exportBackup(uri: Uri, passphrase: String?) = viewModelScope.launch(Dispatchers.IO) {
        val json = Backup.export(c.real)
        val out = if (passphrase.isNullOrEmpty()) json else BackupCrypto.encrypt(json, passphrase.toCharArray())
        write(uri, out)
        say(if (passphrase.isNullOrEmpty()) "Backup saved (not encrypted)" else "Encrypted backup saved")
    }

    /** Returns true when the file is encrypted and a passphrase is needed. */
    fun restore(uri: Uri, passphrase: String?, onNeedPassphrase: () -> Unit) = viewModelScope.launch(Dispatchers.IO) {
        try {
            val text = getApplication<Application>().contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
            val plain = if (BackupCrypto.isEncrypted(text)) {
                if (passphrase.isNullOrEmpty()) { withContext(Dispatchers.Main) { onNeedPassphrase() }; return@launch }
                BackupCrypto.decrypt(text, passphrase.toCharArray())
            } else text
            val r = Backup.restore(c.real, plain)
            say("Restored ${r.added} transactions. ${r.skipped} were already here and were skipped.")
        } catch (e: BackupCrypto.WrongPassphraseOrCorrupt) {
            say("Wrong passphrase, or the file is damaged")
        } catch (e: IllegalArgumentException) {
            say(e.message ?: "Not a Money Tap backup")
        } catch (e: Exception) {
            say("Couldn't read that file")
        }
    }

    private fun write(uri: Uri, text: String) {
        getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(text) }
    }

    /** Deletes everything in both ledgers and resets settings. Only after typed confirmation. */
    fun deleteAllData() = viewModelScope.launch {
        c.real.wipe(); c.demo.wipe(); c.settings.clear()
        c.real.ensureSeeded()
        say("All Money Tap data deleted")
    }
}
