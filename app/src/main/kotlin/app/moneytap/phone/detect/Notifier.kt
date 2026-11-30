package app.moneytap.phone.detect

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.moneytap.core.budget.BudgetMath
import app.moneytap.core.ledger.LedgerMath
import app.moneytap.core.model.Category
import app.moneytap.core.model.Transaction
import app.moneytap.core.money.RupeeFormat
import app.moneytap.core.time.IndiaTime
import app.moneytap.phone.AppContainer
import app.moneytap.phone.R
import app.moneytap.phone.data.SettingsStore
import app.moneytap.phone.ui.MainActivity

/**
 * Review notifications carry category actions. Android bridges them to the Galaxy Watch
 * automatically, so the owner can categorise a payment from the wrist with one tap.
 */
class Notifier(private val context: Context, private val settings: SettingsStore) {

    fun createChannels() {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_REVIEW, "Payments to review", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "A detected payment needs a category or confirmation"
        })
        nm.createNotificationChannel(NotificationChannel(CH_BUDGET, "Budget alerts", NotificationManager.IMPORTANCE_LOW).apply {
            description = "When spending crosses a budget you set"
        })
    }

    private fun canPost() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notifyReview(tx: Transaction, categories: List<Category>) {
        if (!settings.current.reviewNotifications || !canPost()) return
        val hide = settings.current.hideAmountsInNotifications
        val amount = if (hide) "A payment" else RupeeFormat.format(tx.amountPaise)
        val to = tx.merchant?.let { " to $it" } ?: ""
        val suggested = categories.firstOrNull { it.id == tx.categoryId }
        val title = if (tx.possibleDuplicateOf != null) "$amount$to — possible duplicate" else "$amount$to"
        val text = when {
            tx.possibleDuplicateOf != null -> "Looks like something already recorded. Open to compare."
            suggested != null -> "Suggested: ${suggested.name}. Tap to confirm."
            else -> "Pick a category"
        }
        val nid = tx.id.hashCode()
        val b = NotificationCompat.Builder(context, CH_REVIEW)
            .setSmallIcon(R.drawable.ic_stat_moneytap)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CH_REVIEW).setSmallIcon(R.drawable.ic_stat_moneytap)
                    .setContentTitle("Money Tap").setContentText("A payment needs review").build(),
            )
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp(MainActivity.DEST_REVIEW))
        if (tx.possibleDuplicateOf == null) {
            val choices = (listOfNotNull(suggested) + categories.filter { !it.archived && it.id != suggested?.id }).take(2)
            for (c in choices) b.addAction(0, "${c.glyph} ${c.name}", action(nid, tx.id, ReviewActionReceiver.ACTION_CONFIRM, c.id))
        }
        b.addAction(0, "Not a payment", action(nid, tx.id, ReviewActionReceiver.ACTION_REJECT, null))
        post(nid, b.build())
    }

    @android.annotation.SuppressLint("MissingPermission") // checked by canPost(); revocation race handled below
    private fun post(id: Int, n: android.app.Notification) {
        if (!canPost()) return
        try { NotificationManagerCompat.from(context).notify(id, n) } catch (_: SecurityException) { }
    }

    fun cancel(txId: String) = NotificationManagerCompat.from(context).cancel(txId.hashCode())

    /** Alerts once per period when spending first crosses the warning level or the limit. */
    suspend fun checkBudget(c: AppContainer) {
        val s = settings.current
        if (s.demoMode || !canPost()) return
        val now = System.currentTimeMillis()
        val month = LedgerMath.summarize(c.real.between(IndiaTime.monthContaining(now))).netSpentPaise
        val today = LedgerMath.summarize(c.real.between(IndiaTime.dayContaining(now))).netSpentPaise
        val prefs = context.getSharedPreferences("budget_alerts", Context.MODE_PRIVATE)
        fun alert(key: String, status: BudgetMath.Status, what: String) {
            if (status.level != BudgetMath.Level.WARNING && status.level != BudgetMath.Level.OVER) return
            val k = "$key-${status.level}"
            if (prefs.getBoolean(k, false)) return
            prefs.edit().putBoolean(k, true).apply()
            val body = if (status.level == BudgetMath.Level.OVER) "You've gone over your $what." else "You've used ${status.usedPermille!! / 10}% of your $what."
            val n = NotificationCompat.Builder(context, CH_BUDGET)
                .setSmallIcon(R.drawable.ic_stat_moneytap)
                .setContentTitle(if (status.level == BudgetMath.Level.OVER) "Over budget" else "Budget heads-up")
                .setContentText(body)
                .setContentIntent(openApp(MainActivity.DEST_HOME))
                .setAutoCancel(true)
                .build()
            post(k.hashCode(), n)
        }
        alert("month-${IndiaTime.monthOf(now)}", BudgetMath.status(month, s.monthlyBudgetPaise, s.warnAtPercent), "monthly budget")
        alert("day-${IndiaTime.dateOf(now)}", BudgetMath.status(today, s.dailyTargetPaise, s.warnAtPercent), "daily target")
    }

    private fun openApp(dest: String): PendingIntent = PendingIntent.getActivity(
        context, dest.hashCode(),
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_DEST, dest).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(nid: Int, txId: String, action: String, categoryId: String?): PendingIntent {
        val i = Intent(context, ReviewActionReceiver::class.java).setAction(action)
            .putExtra(ReviewActionReceiver.EXTRA_TX, txId)
            .putExtra(ReviewActionReceiver.EXTRA_CATEGORY, categoryId)
            .putExtra(ReviewActionReceiver.EXTRA_NID, nid)
        return PendingIntent.getBroadcast(context, (txId + action + categoryId).hashCode(), i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        const val CH_REVIEW = "review"
        const val CH_BUDGET = "budget"
    }
}
