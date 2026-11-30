package app.moneytap.phone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneytap.core.budget.BudgetMath
import app.moneytap.core.time.IndiaTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(vm: AppViewModel, onAdd: () -> Unit, onOpen: (String) -> Unit, onReview: () -> Unit, onBudgets: () -> Unit, onHistory: () -> Unit) {
    val c = Mt.colors
    val d by vm.dashboard.collectAsState()
    val cats by vm.categories.collectAsState()
    val now by vm.nowMs.collectAsState()
    val byId = cats.associateBy { it.id }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text("Money Tap", color = c.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(DateTimeFormatter.ofPattern("EEEE, d MMMM").format(IndiaTime.dateOf(now)), color = c.textTertiary, fontSize = 13.sp)
            }
            val ui = d ?: return@LazyColumn
            item {
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SectionLabel("Spent today")
                            Spacer(Modifier.height(4.dp))
                            Text(rupees(ui.today.netSpentPaise), style = AmountHero, color = c.text)
                            val sub = when (ui.dailyTarget.level) {
                                BudgetMath.Level.NONE -> "${ui.today.expenseCount} expense${if (ui.today.expenseCount == 1) "" else "s"}"
                                BudgetMath.Level.OVER -> "${rupees(-ui.dailyTarget.remainingPaise!!)} over your daily target"
                                else -> "${rupees(ui.dailyTarget.remainingPaise!!)} left of your ${rupees(ui.dailyTarget.limitPaise!!)} daily target"
                            }
                            Text(sub, color = if (ui.dailyTarget.level == BudgetMath.Level.OVER) c.red else c.textSecondary, fontSize = 13.sp)
                        }
                        if (ui.dailyTarget.level != BudgetMath.Level.NONE) BudgetRing(ui.dailyTarget)
                    }
                }
            }
            if (ui.needsReview > 0) item {
                Card(onClick = onReview) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill("REVIEW", c.amber)
                        Spacer(Modifier.width(10.dp))
                        Text("${ui.needsReview} detected payment${if (ui.needsReview == 1) "" else "s"} to check", color = c.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text("›", color = c.textSecondary, fontSize = 22.sp)
                    }
                    Text("Not counted in totals until you confirm.", color = c.textSecondary, fontSize = 12.sp)
                }
            }
            item {
                Card(onClick = onBudgets) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SectionLabel("This month")
                            Spacer(Modifier.height(4.dp))
                            Text(rupees(ui.month.netSpentPaise), style = AmountLarge, color = c.text)
                            if (ui.month.refundedPaise > 0) Text("after ${rupees(ui.month.refundedPaise)} in refunds", color = c.textSecondary, fontSize = 12.sp)
                        }
                        if (ui.monthBudget.level != BudgetMath.Level.NONE) BudgetRing(ui.monthBudget, size = 64.dp, stroke = 8.dp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Stat("Average / day", wholeRupees(ui.averagePerDay))
                        when (ui.monthBudget.level) {
                            BudgetMath.Level.NONE -> Stat("Budget", "Not set")
                            BudgetMath.Level.OVER -> Stat("Over budget", rupees(-ui.monthBudget.remainingPaise!!), c.red)
                            else -> {
                                Stat("Left", rupees(ui.monthBudget.remainingPaise!!), if (ui.monthBudget.level == BudgetMath.Level.WARNING) c.amber else c.text)
                                ui.paceRemainingPerDay?.let { Stat("Pace / day", rupees(it)) }
                            }
                        }
                    }
                }
            }
            if (ui.breakdown.isNotEmpty()) item {
                Card {
                    SectionLabel("Where it went")
                    Spacer(Modifier.height(8.dp))
                    val max = ui.breakdown.maxOf { it.second.netPaise }.toFloat()
                    ui.breakdown.take(6).forEach { (cat, share) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(cat?.glyph ?: "•", fontSize = 15.sp, modifier = Modifier.width(26.dp))
                            Column(Modifier.weight(1f)) {
                                Row {
                                    Text(cat?.name ?: "Uncategorised", color = c.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Text(rupees(share.netPaise), style = AmountRow.copy(fontSize = 14.sp), color = c.text)
                                }
                                Spacer(Modifier.height(5.dp))
                                HBar(share.netPaise / max, c.mint)
                            }
                        }
                    }
                }
            }
            item {
                Card(padding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
                    SectionLabel("Recent")
                    if (ui.recent.isEmpty()) {
                        EmptyState("Nothing yet", "Tap Add expense, log from your watch, or turn on bank SMS detection in Settings.")
                    } else ui.recent.forEach { t ->
                        TransactionRow(t, byId[t.categoryId]?.name, byId[t.categoryId]?.glyph) { onOpen(t.id) }
                    }
                    androidx.compose.material3.TextButton(onClick = onHistory) { Text("Open history", color = c.mint) }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onAdd, containerColor = c.mint, contentColor = c.onMint,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            text = { Text("Add expense", fontWeight = FontWeight.SemiBold) }, icon = { Text("+", fontSize = 22.sp, color = c.onMint) },
        )
    }
}

@Composable
private fun Stat(label: String, value: String, color: androidx.compose.ui.graphics.Color = Mt.colors.text) {
    Column {
        Text(label, color = Mt.colors.textTertiary, fontSize = 11.sp)
        Text(value, style = AmountRow.copy(fontSize = 15.sp), color = color)
    }
}
