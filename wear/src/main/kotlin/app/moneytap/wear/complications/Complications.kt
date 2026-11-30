package app.moneytap.wear.complications

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import app.moneytap.core.money.RupeeFormat
import app.moneytap.wear.data.WatchSnapshot
import app.moneytap.wear.ui.WearMainActivity
import app.moneytap.wear.wearApp

private fun t(s: String) = PlainComplicationText.Builder(s).build()

/** Compact amount for small slots: ₹840, ₹1.2k, ₹12k. Respects "hide amounts". */
fun short(paise: Long, hide: Boolean): String {
    if (hide) return "•••"
    val r = paise / 100
    return when {
        r < 0 -> "−" + short(-paise, false)
        r < 1000 -> "₹$r"
        r < 10_000 -> "₹${r / 1000}.${(r % 1000) / 100}k"
        r < 1_00_000 -> "₹${r / 1000}k"
        else -> "₹${r / 1_00_000}.${(r % 1_00_000) / 10_000}L"
    }
}

/**
 * Base for the four complications. Each supports SHORT_TEXT; budget-based ones also RANGED_VALUE.
 * A slot only gets a type it declared support for, so we never show data the slot can't fit.
 */
abstract class MoneyComplication : SuspendingComplicationDataSourceService() {
    abstract fun build(s: WatchSnapshot, type: ComplicationType, tap: PendingIntent): ComplicationData?

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? =
        build(applicationContext.wearApp.repo.computeCached(), request.complicationType, tap(this))

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        build(WatchSnapshot(null, 24000, 812000, 0, true, false), type, tap(this))

    private fun tap(context: Context) = PendingIntent.getActivity(context, 0, Intent(context, WearMainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    protected fun shortText(text: String, title: String, desc: String, tap: PendingIntent) =
        ShortTextComplicationData.Builder(t(text), t(desc)).setTitle(t(title)).setTapAction(tap).build()

    protected fun ranged(value: Float, max: Float, text: String, title: String, desc: String, tap: PendingIntent) =
        RangedValueComplicationData.Builder(value.coerceIn(0f, max), 0f, max, t(desc)).setText(t(text)).setTitle(t(title)).setTapAction(tap).build()
}

class TodayComplication : MoneyComplication() {
    override fun build(s: WatchSnapshot, type: ComplicationType, tap: PendingIntent): ComplicationData? {
        val text = short(s.todayPaise, s.hideAmounts)
        val desc = if (s.hideAmounts) "Today's spending hidden" else "Spent today ${RupeeFormat.format(s.todayPaise)}"
        return when (type) {
            ComplicationType.SHORT_TEXT -> shortText(text, "Today", desc, tap)
            ComplicationType.RANGED_VALUE -> s.dailyBudget?.let { ranged(s.todayPaise.toFloat(), it.toFloat(), text, "Today", desc, tap) }
                ?: ranged(0f, 1f, text, "Today", desc, tap)
            else -> null
        }
    }
}

class RemainingComplication : MoneyComplication() {
    override fun build(s: WatchSnapshot, type: ComplicationType, tap: PendingIntent): ComplicationData? {
        val (limit, spent, title) = when {
            s.dailyBudget != null -> Triple(s.dailyBudget!!, s.todayPaise, "Left")
            s.monthlyBudget != null -> Triple(s.monthlyBudget!!, s.monthPaise, "Month")
            else -> return shortText("—", "Budget", "No budget set", tap).takeIf { type == ComplicationType.SHORT_TEXT }
        }
        val left = limit - spent
        val text = if (left < 0) "Over" else short(left, s.hideAmounts)
        val desc = if (s.hideAmounts) "Budget remaining hidden" else if (left < 0) "Over budget" else "${RupeeFormat.format(left)} left"
        return when (type) {
            ComplicationType.SHORT_TEXT -> shortText(text, title, desc, tap)
            ComplicationType.RANGED_VALUE -> ranged(left.coerceAtLeast(0).toFloat(), limit.toFloat(), text, title, desc, tap)
            else -> null
        }
    }
}

class MonthComplication : MoneyComplication() {
    override fun build(s: WatchSnapshot, type: ComplicationType, tap: PendingIntent): ComplicationData? {
        val text = short(s.monthPaise, s.hideAmounts)
        val desc = if (s.hideAmounts) "Monthly spending hidden" else "Spent this month ${RupeeFormat.format(s.monthPaise)}"
        return when (type) {
            ComplicationType.SHORT_TEXT -> shortText(text, "Month", desc, tap)
            ComplicationType.RANGED_VALUE -> s.monthlyBudget?.let { ranged(s.monthPaise.toFloat(), it.toFloat(), text, "Month", desc, tap) }
            else -> null
        }
    }
}

class ReviewComplication : MoneyComplication() {
    override fun build(s: WatchSnapshot, type: ComplicationType, tap: PendingIntent): ComplicationData? {
        if (type != ComplicationType.SHORT_TEXT) return null
        val n = s.needsReview + s.waitingCount
        return shortText(if (n == 0) "✓" else n.toString(), "Review",
            "${s.needsReview} to review, ${s.waitingCount} waiting to sync", tap)
    }
}
