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
import app.moneytap.brand.tick
import app.moneytap.core.budget.BudgetMath
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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

@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: PaddingValues = PaddingValues(18.dp), content: @Composable ColumnScope.() -> Unit) {
    val c = Mt.colors
    val haptics = LocalHapticFeedback.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(c.surface)
            .border(1.dp, c.outline, RoundedCornerShape(24.dp))
            .let { if (onClick != null) it.clickable { haptics.tick(); onClick() } else it }
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = Mt.colors.textTertiary) {
    Text(text.uppercase(), style = Eyebrow, color = color, modifier = modifier)
}

/** Status tag: mono caps. Attention tags get a red dot. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    val attention = color == Nd.Red
    Row(
        modifier.clip(RoundedCornerShape(50)).border(1.dp, if (attention) Nd.Red.copy(alpha = 0.5f) else Mt.colors.outline, RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (attention) { Box(Modifier.size(5.dp).clip(CircleShape).background(Nd.Red)); Spacer(Modifier.width(5.dp)) }
        Text(text.uppercase(), style = Nd.label(10.sp), color = if (attention) Nd.Red else color)
    }
}

@Composable
fun DemoBanner() {
    val c = Mt.colors
    Row(
        Modifier.fillMaxWidth().background(c.surfaceHigh).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(Nd.Red))
        Spacer(Modifier.width(8.dp))
        Text("DEMO DATA", style = Nd.label(11.sp, bold = true), color = c.text)
        Spacer(Modifier.width(10.dp))
        Text("Sample data, not your ledger", color = c.textSecondary, fontSize = 12.sp, maxLines = 1)
    }
}

/** Glyph-style dot ring for a budget. Red appears only at warning or over, and the label says it too. */
@Composable
fun BudgetRing(status: BudgetMath.Status, size: Dp = 76.dp, dots: Int = 32) {
    val used = status.usedPermille ?: 0
    DotRing(
        // Past the limit every lit dot turns red, even if the permille is capped.
        fraction = if (status.level == BudgetMath.Level.OVER) maxOf(used / 1000f, 1.01f) else used / 1000f, size = size, dots = dots,
        dotRadius = if (size >= 72.dp) 2.4.dp else 2.dp,
        alert = status.level == BudgetMath.Level.WARNING,
        description = "${used / 10} percent of budget used",
    )
}

@Composable
fun HBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 5.dp) {
    DotBar(fraction, modifier, height = height, lit = color)
}

/** Category initial in dot-matrix, in place of colour emoji. */
@Composable
fun GlyphBadge(name: String?, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val c = Mt.colors
    Box(modifier.size(size).clip(CircleShape).background(c.surfaceHigh), contentAlignment = Alignment.Center) {
        Text((name?.trim()?.firstOrNull()?.uppercaseChar() ?: '•').toString(), style = Nd.dot((size.value * 0.45f).sp), color = c.text)
    }
}

@Composable
fun TransactionRow(t: Transaction, categoryName: String?, @Suppress("UNUSED_PARAMETER") glyph: String? = null, hideTime: Boolean = false, onClick: () -> Unit) {
    val c = Mt.colors
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().clickable { haptics.tick(); onClick() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphBadge(categoryName)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.merchant ?: t.note ?: categoryName ?: "Expense", color = c.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val meta = listOfNotNull(categoryName ?: "Uncategorised", if (hideTime) null else istTime(t.occurredAt)).joinToString(" · ")
                Text(meta.uppercase(), style = Nd.label(10.sp), color = c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                when {
                    t.needsReview -> Pill("Review", c.red)
                    t.paymentStatus.name != "SUCCESS" -> Pill(t.paymentStatus.name, c.red)
                    t.direction == Direction.REFUND -> Pill("Refund", c.textSecondary)
                    t.direction == Direction.INCOME -> Pill("In", c.textSecondary)
                    t.direction == Direction.OWN_TRANSFER -> Pill("Transfer", c.textSecondary)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        val sign = when (t.direction) { Direction.REFUND, Direction.INCOME -> "+"; else -> "" }
        val color = when {
            t.needsReview || !t.isSettled -> c.textTertiary
            t.direction == Direction.REFUND || t.direction == Direction.INCOME -> c.textSecondary
            else -> c.text
        }
        Text(sign + rupees(t.amountPaise), style = AmountRow, color = color)
    }
}

@Composable
fun SettingRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    val c = Mt.colors
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable { haptics.tick(); onClick() } else it }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = c.textSecondary, fontSize = 12.sp)
        }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Mt.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = c.textSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        DotSwitch(checked, onChange)
    }
}

/** White pill for the one primary action on a screen; dark pill for secondary. Labels in mono caps. */
@Composable
fun PillButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true,
    enabled: Boolean = true, danger: Boolean = false, leading: String? = null,
) {
    val c = Mt.colors
    val haptics = LocalHapticFeedback.current
    val bg = when { !enabled -> c.surfaceHigh; danger -> Nd.Red.copy(alpha = 0.16f); primary -> Nd.White; else -> c.surfaceHigh }
    val fg = when { !enabled -> c.textTertiary; danger -> Nd.Red; primary -> Nd.Black; else -> c.text }
    Row(
        modifier.height(52.dp).clip(RoundedCornerShape(50)).background(bg)
            .let { if (!primary && !danger) it.border(1.dp, c.outline, RoundedCornerShape(50)) else it }
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button) { haptics.tick(HapticFeedbackType.Confirm); onClick() }
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) { Text(leading, style = Nd.label(16.sp, bold = true), color = fg); Spacer(Modifier.width(8.dp)) }
        Text(text.uppercase(), style = Nd.label(13.sp, bold = true), color = fg, maxLines = 1)
    }
}

/** Text-only action in mono caps. Red only for destructive ones. */
@Composable
fun TextAction(text: String, onClick: () -> Unit, color: Color = Mt.colors.text, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Text(
        text.uppercase(), style = Nd.label(12.sp, bold = true), color = if (enabled) color else Mt.colors.textTertiary,
        modifier = modifier.clip(RoundedCornerShape(50)).clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button) { haptics.tick(); onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
    )
}

@Composable
fun BigAmount(paise: Long, style: androidx.compose.ui.text.TextStyle = AmountHero, color: Color = Mt.colors.text, modifier: Modifier = Modifier) {
    // Shrinks to fit rather than wrapping or clipping big numbers.
    androidx.compose.foundation.text.BasicText(
        dotAmount(rupees(paise)), modifier = modifier, style = style.copy(color = color), maxLines = 1,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = style.fontSize),
    )
}

@Composable
fun EmptyState(title: String, body: String) {
    val c = Mt.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title.uppercase(), style = Nd.label(12.sp, bold = true), color = c.text)
        Spacer(Modifier.height(6.dp))
        Text(body, color = c.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}
