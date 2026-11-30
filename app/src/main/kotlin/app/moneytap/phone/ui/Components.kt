package app.moneytap.phone.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneytap.core.budget.BudgetMath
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
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(c.surface)
            .border(1.dp, c.outline, RoundedCornerShape(22.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = Eyebrow, color = Mt.colors.textTertiary, modifier = modifier)
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
fun DemoBanner() {
    val c = Mt.colors
    Row(
        Modifier.fillMaxWidth().background(c.amber.copy(alpha = 0.16f)).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("DEMO DATA", color = c.amber, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.2.sp)
        Spacer(Modifier.width(10.dp))
        Text("Sample data, not your ledger", color = c.amber, fontSize = 12.sp, maxLines = 1)
    }
}

/** Activity-style ring. Colour changes with the budget level, and the label says it too (never colour alone). */
@Composable
fun BudgetRing(status: BudgetMath.Status, size: Dp = 76.dp, stroke: Dp = 9.dp) {
    val c = Mt.colors
    val color = when (status.level) {
        BudgetMath.Level.OVER -> c.red
        BudgetMath.Level.WARNING -> c.amber
        else -> c.mint
    }
    val frac = (status.usedPermille ?: 0) / 1000f
    Canvas(Modifier.size(size).semantics { contentDescription = "${(status.usedPermille ?: 0) / 10} percent of budget used" }) {
        val sw = stroke.toPx()
        val arcSize = Size(this.size.width - sw, this.size.height - sw)
        val tl = Offset(sw / 2, sw / 2)
        drawArc(color.copy(alpha = 0.18f), -90f, 360f, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
        if (frac > 0f) drawArc(color, -90f, 360f * frac, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
fun HBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val c = Mt.colors
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(c.surfaceHigh)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).clip(RoundedCornerShape(50)).background(color))
    }
}

@Composable
fun GlyphBadge(glyph: String, modifier: Modifier = Modifier) {
    Box(modifier.size(40.dp).clip(CircleShape).background(Mt.colors.surfaceHigh), contentAlignment = Alignment.Center) {
        Text(glyph, fontSize = 18.sp)
    }
}

@Composable
fun TransactionRow(t: Transaction, categoryName: String?, glyph: String?, hideTime: Boolean = false, onClick: () -> Unit) {
    val c = Mt.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphBadge(glyph ?: "•")
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.merchant ?: t.note ?: categoryName ?: "Expense", color = c.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val meta = listOfNotNull(categoryName ?: "Uncategorised", if (hideTime) null else istTime(t.occurredAt)).joinToString(" · ")
                Text(meta, color = c.textSecondary, fontSize = 12.sp, maxLines = 1)
                when {
                    t.needsReview -> Pill("REVIEW", c.amber)
                    t.paymentStatus.name != "SUCCESS" -> Pill(t.paymentStatus.name, c.red)
                    t.direction == Direction.REFUND -> Pill("REFUND", c.mint)
                    t.direction == Direction.INCOME -> Pill("IN", c.mint)
                    t.direction == Direction.OWN_TRANSFER -> Pill("TRANSFER", c.textSecondary)
                }
            }
        }
        val sign = when (t.direction) { Direction.REFUND, Direction.INCOME -> "+"; else -> "" }
        val color = when {
            t.needsReview || !t.isSettled -> c.textTertiary
            t.direction == Direction.REFUND || t.direction == Direction.INCOME -> c.mint
            else -> c.text
        }
        Text(sign + rupees(t.amountPaise), style = AmountRow, color = color)
    }
}

@Composable
fun SettingRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    val c = Mt.colors
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 12.dp),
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
    SettingRow(title, subtitle, onClick = { onChange(!checked) }) {
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = c.mint, checkedThumbColor = c.onMint))
    }
}

@Composable
fun EmptyState(title: String, body: String) {
    val c = Mt.colors
    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Text(body, color = c.textSecondary, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
