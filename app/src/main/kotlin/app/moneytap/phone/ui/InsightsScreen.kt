package app.moneytap.phone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneytap.brand.Nd
import kotlin.math.roundToInt
import app.moneytap.core.insights.Insights
import app.moneytap.core.ledger.LedgerMath
import app.moneytap.core.money.RupeeFormat
import app.moneytap.core.time.IndiaTime

@Composable
fun InsightsScreen(vm: AppViewModel) {
    val c = Mt.colors
    val all by vm.transactions.collectAsState()
    val cats by vm.categories.collectAsState()
    val now by vm.nowMs.collectAsState()
    val byId = cats.associateBy { it.id }
    val months = remember(all, now) { Insights.lastMonths(all, now, 6) }
    val days = remember(all, now) { Insights.lastDays(all, now, 7) }
    val week = remember(all, now) { LedgerMath.summarize(all, Insights.weekOf(IndiaTime.dateOf(now))) }
    val month = remember(all, now) { LedgerMath.summarize(all, IndiaTime.monthContaining(now)) }
    val cmp = remember(all, now) { Insights.monthToDate(all, now) }
    val top = remember(all, now) { Insights.topMerchants(all, IndiaTime.monthContaining(now)) }
    val shares = remember(all, now) { LedgerMath.byCategory(all, IndiaTime.monthContaining(now)) }
    val incomplete = all.count { it.needsReview }

    LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("INSIGHTS", style = Nd.dot(30.sp), color = c.text) }
        if (incomplete > 0) item {
            Text("$incomplete detected payment${if (incomplete == 1) " is" else "s are"} still unconfirmed and not included below.", color = c.red, fontSize = 13.sp)
        }
        item {
            Card {
                SectionLabel("This month so far")
                BigAmount(cmp.currentPaise, AmountLarge)
                val ch = cmp.changePercent
                Text(
                    when {
                        ch == null -> "No spending in the same days of last month to compare with."
                        ch > 0 -> "$ch% more than the same ${IndiaTime.dateOf(now).dayOfMonth} days of last month (${rupees(cmp.previousPaise)})"
                        ch < 0 -> "${-ch}% less than the same ${IndiaTime.dateOf(now).dayOfMonth} days of last month (${rupees(cmp.previousPaise)})"
                        else -> "Same as the same days of last month"
                    },
                    color = c.textSecondary, fontSize = 13.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    MiniStat("This week", rupees(week.netSpentPaise))
                    MiniStat("Average / day", wholeRupees(LedgerMath.averagePerDay(month.netSpentPaise, IndiaTime.daysElapsedInMonth(now))))
                    if (month.incomePaise > 0) MiniStat("Money in", rupees(month.incomePaise))
                }
            }
        }
        item { Card { SectionLabel("Last 7 days"); Spacer(Modifier.height(10.dp)); Bars(days.map { it.label to it.netPaise }, highlightLast = true) } }
        item { Card { SectionLabel("Last 6 months"); Spacer(Modifier.height(10.dp)); Bars(months.map { it.label to it.netPaise }, highlightLast = true) } }
        if (shares.isNotEmpty()) item {
            Card {
                SectionLabel("Categories this month")
                val total = shares.sumOf { it.netPaise }.coerceAtLeast(1)
                shares.forEach { s ->
                    val cat = byId[s.categoryId]
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlyphBadge(cat?.name, size = 28.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(cat?.name ?: "Uncategorised", color = c.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                Text("${s.netPaise * 100 / total}% · ${rupees(s.netPaise)}", style = AmountRow.copy(fontSize = 13.sp), color = c.textSecondary)
                            }
                            Spacer(Modifier.height(5.dp))
                            HBar(s.netPaise.toFloat() / total, c.text)
                            if (cat?.monthlyBudgetPaise != null) {
                                Text("Budget ${rupees(cat.monthlyBudgetPaise)} · ${if (s.netPaise > cat.monthlyBudgetPaise) "over" else "${rupees(cat.monthlyBudgetPaise - s.netPaise)} left"}",
                                    style = Nd.label(10.sp), color = if (s.netPaise > cat.monthlyBudgetPaise) c.red else c.textTertiary)
                            }
                        }
                    }
                }
            }
        }
        if (top.isNotEmpty()) item {
            Card {
                SectionLabel("Top merchants this month")
                top.forEachIndexed { i, m ->
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        Text("%02d".format(i + 1), style = Nd.label(12.sp), color = c.textTertiary, modifier = Modifier.width(30.dp))
                        Text(m.name, color = c.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("${m.count}× · ${rupees(m.netPaise)}", style = AmountRow.copy(fontSize = 13.sp), color = c.textSecondary)
                    }
                }
            }
        }
        item {
            Text("Totals include only confirmed, successful payments. Refunds reduce spending in the month they arrive. Transfers between your own accounts and money received are never counted as spending. These are descriptions of your records, not financial advice.",
                color = c.textTertiary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = Nd.label(10.sp), color = Mt.colors.textTertiary)
        Text(value, style = AmountRow.copy(fontSize = 15.sp), color = Mt.colors.text)
    }
}

/** Simple labelled bar chart. Each bar carries its value as text, so colour is never the only cue. */
@Composable
private fun Bars(data: List<Pair<String, Long>>, highlightLast: Boolean) {
    val c = Mt.colors
    val max = data.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        data.forEachIndexed { i, (label, v) ->
            val last = highlightLast && i == data.lastIndex
            Column(Modifier.weight(1f).semantics { contentDescription = "$label ${RupeeFormat.format(v)}" }, horizontalAlignment = Alignment.CenterHorizontally) {
                val frac = (v.coerceAtLeast(0).toFloat() / max).coerceIn(0.02f, 1f)
                Box(Modifier.fillMaxWidth().height(124.dp), contentAlignment = Alignment.BottomCenter) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (v > 0) compact(v) else "", style = Nd.label(9.sp), color = if (last) c.text else c.textTertiary, textAlign = TextAlign.Center, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                        DotColumn(if (v > 0) frac else 0f, lit = if (last) c.text else c.textSecondary)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(label.uppercase(), style = Nd.label(10.sp), color = if (last) c.text else c.textTertiary)
            }
        }
    }
}

/** ₹1.2k / ₹3.4L style labels for small chart captions. */
fun compact(paise: Long): String {
    val r = paise / 100
    return when {
        r >= 1_00_000 -> "₹${r / 1_00_000}.${(r % 1_00_000) / 10_000}L"
        r >= 1_000 -> "₹${r / 1_000}.${(r % 1_000) / 100}k"
        else -> "₹$r"
    }
}

/** A bar drawn as a stack of dots, two wide, filling from the bottom. */
@Composable
private fun DotColumn(fraction: Float, lit: androidx.compose.ui.graphics.Color) {
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(100.dp)) {
        val d = 6.dp.toPx()
        val step = d + 3.dp.toPx()
        val rows = (size.height / step).toInt()
        val litRows = if (fraction <= 0f) 0 else (fraction * rows).roundToInt().coerceIn(1, rows)
        val cols = 2
        val x0 = size.width / 2 - (cols * step - 3.dp.toPx()) / 2 + d / 2
        for (r in 0 until rows) for (k in 0 until cols) {
            val on = r < litRows
            val y = size.height - d / 2 - r * step
            drawCircle(if (on) lit else Nd.DimDot, if (on) d / 2 else d / 2 * 0.6f, androidx.compose.ui.geometry.Offset(x0 + k * step, y))
        }
    }
}
