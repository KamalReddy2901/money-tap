package app.moneytap.phone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneytap.brand.DotBar
import app.moneytap.brand.DotRing
import app.moneytap.brand.DotSwitch
import app.moneytap.brand.Nd
import app.moneytap.brand.dotAmount
import app.moneytap.brand.Haptic
import app.moneytap.brand.StatusDot
import app.moneytap.core.budget.BudgetMath
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import app.moneytap.core.model.Direction
import app.moneytap.core.model.Transaction
import app.moneytap.core.money.RupeeFormat
import app.moneytap.core.time.IndiaTime
import java.time.Instant
import java.time.format.DateTimeFormatter

fun rupees(p: Long) = RupeeFormat.format(p)

/** For derived figures like averages, where paise are noise. */
fun wholeRupees(p: Long) = RupeeFormat.format(p, RupeeFormat.Paise.NEVER)

private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
private val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM")

fun istTime(ms: Long): String = timeFmt.format(Instant.ofEpochMilli(ms).atZone(IndiaTime.ZONE)).lowercase()
fun istDay(ms: Long): String = dayFmt.format(Instant.ofEpochMilli(ms).atZone(IndiaTime.ZONE))

/** #1B1B1B card, 24dp radius, 12% hairline, no shadow. Taps on navigation surfaces don't buzz. */
@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(18.dp), content: @Composable ColumnScope.() -> Unit) {
    val c = Mt.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(c.surface)
            .border(1.dp, c.outline, RoundedCornerShape(24.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(padding),
        content = content,
    )
}

/** Uppercase kicker: small, +0.10em, 50% white. The only uppercase text in the app. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = Mt.colors.textSecondary) {
    Text(text.uppercase(), style = Eyebrow, color = color, modifier = modifier)
}

/** Screen title: Geist semibold, sentence case. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Nd.title(28.sp), color = Mt.colors.text, modifier = modifier)
}

/** Status tag. Attention tags carry a red dot; the text stays white for legibility. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    val attention = color == Nd.Red
    Row(
        modifier.clip(RoundedCornerShape(50)).border(1.dp, Mt.colors.outline, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (attention) { StatusDot(size = 5.dp); Spacer(Modifier.width(5.dp)) }
        Text(text, style = Nd.body(11.sp, androidx.compose.ui.text.font.FontWeight.Medium), color = if (attention) Mt.colors.text else Mt.colors.textSecondary)
    }
}

@Composable
fun DemoBanner() {
    val c = Mt.colors
    Row(
        Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("DEMO", style = Eyebrow, color = c.text)
        Spacer(Modifier.width(10.dp))
        Text("Sample data, not your ledger", style = Nd.body(12.sp), color = c.textSecondary, maxLines = 1)
    }
}

/** Glyph-style dot ring for a budget. The leading dot turns red near the limit; all lit dots past it. */
@Composable
fun BudgetRing(status: BudgetMath.Status, size: Dp = 76.dp, dots: Int = 40) {
    val used = status.usedPermille ?: 0
    DotRing(
        // Past the limit every lit dot turns red, even if the permille is capped.
        fraction = if (status.level == BudgetMath.Level.OVER) maxOf(used / 1000f, 1.01f) else used / 1000f, size = size, dots = dots,
        dotRadius = if (size >= 72.dp) 2.2.dp else 1.9.dp,
        alert = status.level == BudgetMath.Level.WARNING,
        description = "${used / 10} percent of budget used",
    )
}

@Composable
fun HBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 5.dp) {
    DotBar(fraction, modifier, height = height, lit = color)
}

/** Category initial, Geist, on a #2A2A2A disc. Replaces colour emoji. */
@Composable
fun GlyphBadge(name: String?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val c = Mt.colors
    Box(modifier.size(size).clip(CircleShape).background(c.surfaceHigh), contentAlignment = Alignment.Center) {
        Text((name?.trim()?.firstOrNull()?.uppercaseChar() ?: '·').toString(), style = Nd.title((size.value * 0.4f).sp), color = c.text)
    }
}

@Composable
fun TransactionRow(t: Transaction, categoryName: String?, @Suppress("UNUSED_PARAMETER") glyph: String? = null, hideTime: Boolean = false, onClick: () -> Unit) {
    val c = Mt.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphBadge(categoryName)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.merchant ?: t.note ?: categoryName ?: "Expense", style = Nd.body(15.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val meta = listOfNotNull(categoryName ?: "Uncategorised", if (hideTime) null else istTime(t.occurredAt)).joinToString(" · ")
                Text(meta, style = Nd.body(12.sp), color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                when {
                    t.needsReview -> Pill("Review", c.red)
                    t.paymentStatus.name != "SUCCESS" -> Pill(t.paymentStatus.name.lowercase().replaceFirstChar { it.uppercase() }, c.textSecondary)
                    t.direction == Direction.REFUND -> Pill("Refund", c.textSecondary)
                    t.direction == Direction.INCOME -> Pill("In", c.textSecondary)
                    t.direction == Direction.OWN_TRANSFER -> Pill("Transfer", c.textSecondary)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        val sign = when (t.direction) { Direction.REFUND, Direction.INCOME -> "+"; else -> "" }
        val color = when {
            t.needsReview || !t.isSettled -> c.textSecondary
            t.direction == Direction.REFUND || t.direction == Direction.INCOME -> c.textSecondary
            else -> c.text
        }
        Text(sign + rupees(t.amountPaise), style = AmountRow, color = color)
    }
}

@Composable
fun SettingRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    val c = Mt.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Nd.body(15.sp), color = c.text)
            if (subtitle != null) Text(subtitle, style = Nd.body(12.sp), color = c.textSecondary)
        }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
    }
}

/** The whole row toggles, so the touch target is the row, not just the switch. */
@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Mt.colors
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = androidx.compose.ui.semantics.Role.Switch) { Haptic.tick(haptics); onChange(it) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Nd.body(15.sp), color = c.text)
            if (subtitle != null) Text(subtitle, style = Nd.body(12.sp), color = c.textSecondary)
        }
        Spacer(Modifier.width(12.dp))
        DotSwitch(checked, onChange, enabled = false)
    }
}

/**
 * Pill button. Primary is inverted (white, black text) and never red. Secondary is #1B1B1B with a hairline.
 * Destructive keeps a dark fill with a red dot, and gives a heavy haptic.
 */
@Composable
fun PillButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true,
    enabled: Boolean = true, danger: Boolean = false, leading: String? = null,
) {
    val c = Mt.colors
    val haptics = LocalHapticFeedback.current
    val inverted = primary && !danger
    val bg = when { !enabled -> c.surface; inverted -> Nd.White; else -> c.surface }
    val fg = when { !enabled -> Nd.Disabled; inverted -> Nd.Black; else -> c.text }
    Row(
        modifier.height(52.dp).clip(RoundedCornerShape(50)).background(bg)
            .let { if (!inverted) it.border(1.dp, c.outline, RoundedCornerShape(50)) else it }
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button) {
                if (danger) Haptic.heavy(haptics) else if (primary) Haptic.click(haptics)
                onClick()
            }
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (danger) { StatusDot(); Spacer(Modifier.width(8.dp)) }
        if (leading != null) { Text(leading, style = Nd.title(18.sp), color = fg); Spacer(Modifier.width(8.dp)) }
        Text(text, style = Nd.title(15.sp), color = fg, maxLines = 1)
    }
}

/** Text-only action, sentence case. Destructive ones are red and buzz heavy. */
@Composable
fun TextAction(text: String, onClick: () -> Unit, color: Color = Mt.colors.text, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Text(
        text, style = Nd.body(14.sp, androidx.compose.ui.text.font.FontWeight.Medium), color = if (enabled) color else Nd.Disabled,
        modifier = modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button) { if (color == Nd.Red) Haptic.heavy(haptics); onClick() }
            .padding(horizontal = 12.dp, vertical = 14.dp),
    )
}

/** Big figure. Doto styles get dot-matrix digits with a Geist ₹; Mono styles render as-is. Shrinks to fit. */
@Composable
fun BigAmount(paise: Long, style: androidx.compose.ui.text.TextStyle = AmountHero, color: Color = Mt.colors.text, modifier: Modifier = Modifier) {
    val text = if (style.fontFamily == Nd.Doto) dotAmount(rupees(paise)) else androidx.compose.ui.text.AnnotatedString(rupees(paise))
    androidx.compose.foundation.text.BasicText(
        text, modifier = modifier, style = style.copy(color = color), maxLines = 1,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = style.fontSize),
    )
}

@Composable
fun EmptyState(title: String, body: String) {
    val c = Mt.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = Nd.title(16.sp), color = c.text)
        Spacer(Modifier.height(6.dp))
        Text(body, style = Nd.body(13.sp), color = c.textSecondary, textAlign = TextAlign.Center)
    }
}
