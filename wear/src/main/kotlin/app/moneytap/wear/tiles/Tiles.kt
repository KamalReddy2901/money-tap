package app.moneytap.wear.tiles

import android.content.Context
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.degrees
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.Arc
import androidx.wear.protolayout.LayoutElementBuilders.ArcLine
import androidx.wear.protolayout.LayoutElementBuilders.Box
import androidx.wear.protolayout.LayoutElementBuilders.Column
import androidx.wear.protolayout.LayoutElementBuilders.FontStyle
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.LayoutElementBuilders.Row
import androidx.wear.protolayout.LayoutElementBuilders.Spacer
import androidx.wear.protolayout.LayoutElementBuilders.Text
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import app.moneytap.core.budget.BudgetMath
import app.moneytap.core.money.RupeeFormat
import app.moneytap.wear.data.WatchSnapshot
import app.moneytap.wear.ui.WearMainActivity
import app.moneytap.wear.wearApp
import com.google.common.util.concurrent.ListenableFuture

// Nothing-style palette (matches app.moneytap.brand.Nd). Tiles can't load custom fonts, so labels use letter spacing instead.
private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()
private const val SECONDARY = 0xFFA8A8A8.toInt()
private const val RED = 0xFFE8222C.toInt()
private const val DIM_DOT = 0xFF333333.toInt()
private const val CHIP = 0xFF1A1A1A.toInt()

/** Shared plumbing for the three tiles. Data comes from the watch's cached snapshot (no network, no DB on this path). */
abstract class MoneyTileService : TileService() {
    abstract fun layout(context: Context, s: WatchSnapshot): LayoutElement

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        CallbackToFutureAdapter.getFuture { c ->
            val s = applicationContext.wearApp.repo.computeCached()
            c.set(
                TileBuilders.Tile.Builder()
                    .setResourcesVersion("1")
                    .setFreshnessIntervalMillis(30 * 60 * 1000L)
                    .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout(this, s)))
                    .build(),
            )
            "tile"
        }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        CallbackToFutureAdapter.getFuture { c -> c.set(ResourceBuilders.Resources.Builder().setVersion("1").build()); "res" }
}

internal fun amount(p: Long, hide: Boolean) = if (hide) "₹•••" else RupeeFormat.format(p)

internal fun text(t: String, size: Float, color: Int, bold: Boolean = false, label: Boolean = false): LayoutElement =
    Text.Builder().setText(if (label) t.uppercase() else t).setMaxLines(1).setFontStyle(
        FontStyle.Builder().setSize(sp(size)).setColor(argb(color))
            .let { if (label) it.setLetterSpacing(androidx.wear.protolayout.DimensionBuilders.em(0.12f)) else it }
            .setWeight(if (bold) LayoutElementBuilders.FONT_WEIGHT_BOLD else LayoutElementBuilders.FONT_WEIGHT_NORMAL).build(),
    ).build()

internal fun open(context: Context, id: String, route: String?): ModifiersBuilders.Clickable {
    val activity = ActionBuilders.AndroidActivity.Builder()
        .setPackageName(context.packageName)
        .setClassName(WearMainActivity::class.java.name)
    if (route != null) activity.addKeyToExtraMapping(WearMainActivity.EXTRA_ROUTE, ActionBuilders.AndroidStringExtra.Builder().setValue(route).build())
    return ModifiersBuilders.Clickable.Builder().setId(id)
        .setOnClick(ActionBuilders.LaunchAction.Builder().setAndroidActivity(activity.build()).build()).build()
}

internal fun chip(context: Context, id: String, label: String, route: String?, primary: Boolean = false, width: Float = 120f): LayoutElement =
    Box.Builder()
        .setWidth(dp(width)).setHeight(dp(40f))
        .setModifiers(
            ModifiersBuilders.Modifiers.Builder()
                .setClickable(open(context, id, route))
                .setBackground(ModifiersBuilders.Background.Builder().setColor(argb(if (primary) WHITE else CHIP))
                    .setCorner(ModifiersBuilders.Corner.Builder().setRadius(dp(20f)).build()).build())
                .build(),
        )
        .addContent(text(label, 13f, if (primary) BLACK else WHITE, bold = true, label = true))
        .build()

internal fun spacer(h: Float): LayoutElement = Spacer.Builder().setHeight(dp(h)).build()

/**
 * Glyph-style ring of dots around the bezel. Lit dots are white; at warning the leading dot is red,
 * and past the budget every lit dot is red.
 */
internal fun ring(fraction: Float, level: BudgetMath.Level, dots: Int = 40): LayoutElement {
    val f = fraction.coerceIn(0f, 1f)
    val lit = if (f <= 0f) 0 else Math.round(f * dots).coerceIn(1, dots)
    val step = 360f / dots
    val dot = 1.2f
    val arc = Arc.Builder().setAnchorAngle(degrees(-dot / 2)).setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
    for (i in 0 until dots) {
        val color = when {
            i >= lit -> DIM_DOT
            level == BudgetMath.Level.OVER -> RED
            level == BudgetMath.Level.WARNING && i == lit - 1 -> RED
            else -> WHITE
        }
        arc.addContent(
            ArcLine.Builder().setLength(degrees(dot)).setThickness(dp(if (i < lit) 5f else 3.5f)).setColor(argb(color))
                .setStrokeCap(LayoutElementBuilders.StrokeCapProp.Builder().setValue(LayoutElementBuilders.STROKE_CAP_ROUND).build())
                .build(),
        )
        arc.addContent(LayoutElementBuilders.ArcSpacer.Builder().setLength(degrees(step - dot)).setThickness(dp(5f)).build())
    }
    return Box.Builder().setWidth(expand()).setHeight(expand())
        .setModifiers(ModifiersBuilders.Modifiers.Builder().setPadding(ModifiersBuilders.Padding.Builder().setAll(dp(4f)).build()).build())
        .addContent(arc.build()).build()
}

internal fun levelColor(level: BudgetMath.Level) = when (level) {
    BudgetMath.Level.OVER, BudgetMath.Level.WARNING -> RED
    else -> SECONDARY
}

/** Tile 1: today's spending, daily target ring, quick add. */
class DailyTileService : MoneyTileService() {
    override fun layout(context: Context, s: WatchSnapshot): LayoutElement {
        val status = BudgetMath.status(s.todayPaise, s.dailyBudget)
        val col = Column.Builder().setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(text("Today", 11f, SECONDARY, label = true))
            .addContent(text(amount(s.todayPaise, s.hideAmounts), 30f, WHITE, bold = true))
        when {
            status.level == BudgetMath.Level.NONE -> col.addContent(text(if (s.waitingCount > 0) "${s.waitingCount} waiting for phone" else "Money Tap", 11f, SECONDARY, label = true))
            s.hideAmounts -> col.addContent(text("${status.usedPermille!! / 10}% of target", 12f, levelColor(status.level)))
            status.level == BudgetMath.Level.OVER -> col.addContent(text("${RupeeFormat.format(-status.remainingPaise!!)} over", 12f, RED))
            else -> col.addContent(text("${RupeeFormat.format(status.remainingPaise!!)} left", 12f, levelColor(status.level)))
        }
        col.addContent(spacer(10f)).addContent(chip(context, "add", "+ Add", "keypad", primary = true, width = 104f))
        val root = Box.Builder().setWidth(expand()).setHeight(expand())
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(open(context, "open", null)).build())
        root.addContent(ring((status.usedPermille ?: 0) / 1000f, status.level))
        return root.addContent(col.build()).build()
    }
}

/** Tile 2: keypad, voice and the first two presets. */
class QuickTileService : MoneyTileService() {
    override fun layout(context: Context, s: WatchSnapshot): LayoutElement {
        val presets = s.summary?.presets.orEmpty().take(2)
        val col = Column.Builder().setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(text("Quick expense", 11f, SECONDARY, label = true))
            .addContent(spacer(6f))
            .addContent(
                Row.Builder()
                    .addContent(chip(context, "keypad", "123", "keypad", primary = true, width = 64f))
                    .addContent(Spacer.Builder().setWidth(dp(6f)).build())
                    .addContent(chip(context, "voice", "Say", "voice", width = 72f))
                    .build(),
            )
        presets.forEach { p ->
            col.addContent(spacer(6f)).addContent(chip(context, "p-${p.id}", "${p.label} ${RupeeFormat.format(p.amountPaise)}", "preset:${p.id}", width = 142f))
        }
        if (presets.isEmpty()) col.addContent(spacer(6f)).addContent(text("Add presets in the phone app", 11f, SECONDARY))
        return Box.Builder().setWidth(expand()).setHeight(expand()).addContent(col.build()).build()
    }
}

/** Tile 3: this month, budget left, items to review. */
class MonthTileService : MoneyTileService() {
    override fun layout(context: Context, s: WatchSnapshot): LayoutElement {
        val status = BudgetMath.status(s.monthPaise, s.monthlyBudget)
        val col = Column.Builder().setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(text("This month", 11f, SECONDARY, label = true))
            .addContent(text(amount(s.monthPaise, s.hideAmounts), 26f, WHITE, bold = true))
        when (status.level) {
            BudgetMath.Level.NONE -> col.addContent(text("No monthly budget", 12f, SECONDARY))
            BudgetMath.Level.OVER -> col.addContent(text(if (s.hideAmounts) "Over budget" else "${RupeeFormat.format(-status.remainingPaise!!)} over budget", 12f, RED))
            else -> col.addContent(text(if (s.hideAmounts) "${status.usedPermille!! / 10}% used" else "${RupeeFormat.format(status.remainingPaise!!)} left", 12f, levelColor(status.level)))
        }
        if (s.needsReview > 0) col.addContent(spacer(6f)).addContent(text("• ${s.needsReview} to review", 11f, RED, label = true))
        val root = Box.Builder().setWidth(expand()).setHeight(expand())
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(open(context, "open", null)).build())
        root.addContent(ring((status.usedPermille ?: 0) / 1000f, status.level))
        return root.addContent(col.build()).build()
    }
}
