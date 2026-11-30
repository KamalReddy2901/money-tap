package app.moneytap.phone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneytap.core.ledger.LedgerMath
import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.Transaction
import app.moneytap.core.time.IndiaTime

enum class KindFilter(val label: String) { ALL("All"), EXPENSE("Expenses"), REFUND("Refunds"), INCOME("Income"), TRANSFER("Transfers"), REVIEW("To review") }
enum class PeriodFilter(val label: String) { ALL("Any time"), TODAY("Today"), WEEK("7 days"), MONTH("This month"), LAST_MONTH("Last month") }
enum class SourceFilter(val label: String) { ALL("Any source"), MANUAL("Manual"), WATCH("Watch"), BANK("Bank SMS") }

fun matches(t: Transaction, q: String, kind: KindFilter, period: PeriodFilter, source: SourceFilter, cat: String?, now: Long): Boolean {
    if (q.isNotBlank()) {
        val hay = listOfNotNull(t.merchant, t.note, t.externalRef).joinToString(" ").lowercase()
        if (!hay.contains(q.trim().lowercase())) return false
    }
    if (cat != null && t.categoryId != cat) return false
    when (kind) {
        KindFilter.ALL -> Unit
        KindFilter.EXPENSE -> if (t.direction != Direction.EXPENSE) return false
        KindFilter.REFUND -> if (t.direction != Direction.REFUND) return false
        KindFilter.INCOME -> if (t.direction != Direction.INCOME) return false
        KindFilter.TRANSFER -> if (t.direction != Direction.OWN_TRANSFER) return false
        KindFilter.REVIEW -> if (!t.needsReview) return false
    }
    val range = when (period) {
        PeriodFilter.ALL -> null
        PeriodFilter.TODAY -> IndiaTime.dayContaining(now)
        PeriodFilter.WEEK -> IndiaTime.Range(IndiaTime.day(IndiaTime.dateOf(now).minusDays(6)).startMs, IndiaTime.dayContaining(now).endMs)
        PeriodFilter.MONTH -> IndiaTime.monthContaining(now)
        PeriodFilter.LAST_MONTH -> IndiaTime.month(IndiaTime.monthOf(now).minusMonths(1))
    }
    if (range != null && t.occurredAt !in range) return false
    when (source) {
        SourceFilter.ALL -> Unit
        SourceFilter.MANUAL -> if (t.source != EntrySource.MANUAL_PHONE) return false
        SourceFilter.WATCH -> if (t.source != EntrySource.MANUAL_WATCH) return false
        SourceFilter.BANK -> if (t.source != EntrySource.BANK_SMS && t.source != EntrySource.NOTIFICATION) return false
    }
    return t.reviewState.name != "REJECTED"
}

@Composable
fun HistoryScreen(vm: AppViewModel, onOpen: (String) -> Unit) {
    val c = Mt.colors
    val all by vm.transactions.collectAsState()
    val cats by vm.categories.collectAsState()
    val now by vm.nowMs.collectAsState()
    var q by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(KindFilter.ALL) }
    var period by rememberSaveable { mutableStateOf(PeriodFilter.ALL) }
    var source by rememberSaveable { mutableStateOf(SourceFilter.ALL) }
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    val byId = cats.associateBy { it.id }
    val filtered = remember(all, q, kind, period, source, cat, now) { all.filter { matches(it, q, kind, period, source, cat, now) } }
    val grouped = remember(filtered) { filtered.groupBy { IndiaTime.dateOf(it.occurredAt) } }
    val total = remember(filtered) { LedgerMath.summarize(filtered) }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text("History", color = c.text, fontSize = 26.sp)
                OutlinedTextField(q, { q = it }, placeholder = { Text("Search merchant, note or UPI ref") }, singleLine = true,
                    colors = mtFieldColors(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }
        item { ChipRow(KindFilter.entries, kind, { it.label }) { kind = it } }
        item { ChipRow(PeriodFilter.entries, period, { it.label }) { period = it } }
        item { ChipRow(SourceFilter.entries, source, { it.label }) { source = it } }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = cat == null, onClick = { cat = null }, label = { Text("All categories") }, colors = mtChipColors()) }
                items(cats) { ce -> FilterChip(selected = cat == ce.id, onClick = { cat = if (cat == ce.id) null else ce.id }, label = { Text("${ce.glyph} ${ce.name}") }, colors = mtChipColors()) }
            }
        }
        item {
            Text("${filtered.size} records · ${rupees(total.netSpentPaise)} net spent" + if (total.needsReviewCount > 0) " · ${total.needsReviewCount} unconfirmed (not counted)" else "",
                color = c.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }
        if (filtered.isEmpty()) item { EmptyState("No matches", "Try a different search or filter.") }
        grouped.forEach { (date, list) ->
            item(key = date.toString()) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel(istDay(list.first().occurredAt), Modifier.weight(1f))
                    Text(rupees(LedgerMath.summarize(list).netSpentPaise), style = AmountRow.copy(fontSize = 12.sp), color = c.textTertiary)
                }
            }
            items(list, key = { it.id }) { t ->
                Column(Modifier.padding(horizontal = 20.dp)) { TransactionRow(t, byId[t.categoryId]?.name, byId[t.categoryId]?.glyph) { onOpen(t.id) } }
            }
        }
    }
}

@Composable
fun <T> ChipRow(values: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(values) { v -> FilterChip(selected = v == selected, onClick = { onSelect(v) }, label = { Text(label(v)) }, colors = mtChipColors()) }
    }
}

@Composable
fun ReviewScreen(vm: AppViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val c = Mt.colors
    val all by vm.transactions.collectAsState()
    val cats by vm.categories.collectAsState()
    val pending = all.filter { it.needsReview }
    val byId = all.associateBy { it.id }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Review", onBack)
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Detected payments wait here until you confirm them. They don't count toward totals yet.", color = c.textSecondary, fontSize = 13.sp)
            }
            if (pending.isEmpty()) item { EmptyState("All caught up", "New bank alerts will show up here.") }
            items(pending, key = { it.id }) { t ->
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.merchant ?: "Unknown payee", color = c.text, fontSize = 16.sp)
                            Text("${istDay(t.occurredAt)}, ${istTime(t.occurredAt)} · ${t.sourceApp ?: t.source.name}" + (t.confidence?.let { " · $it% sure" } ?: ""),
                                color = c.textSecondary, fontSize = 12.sp)
                        }
                        Text(rupees(t.amountPaise), style = AmountLarge.copy(fontSize = 22.sp), color = c.text)
                    }
                    val dup = t.possibleDuplicateOf?.let { byId[it] }
                    if (dup != null) {
                        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Pill("POSSIBLE DUPLICATE", c.amber)
                        }
                        Text("Matches ${dup.merchant ?: dup.note ?: "an entry"} for ${rupees(dup.amountPaise)} at ${istTime(dup.occurredAt)} (${dup.source.name.lowercase().replace('_', ' ')}).",
                            color = c.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            androidx.compose.material3.Button(onClick = { vm.merge(t.id, dup.id) },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = c.mint, contentColor = c.onMint)) { Text("Same payment") }
                            androidx.compose.material3.OutlinedButton(onClick = { vm.keepBoth(t.id, t.categoryId) }) { Text("Two payments", color = c.text) }
                        }
                    } else {
                        Text(if (t.categoryId != null) "Suggested category" else "Choose a category", color = c.textTertiary, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            val ordered = cats.filter { !it.archived }.sortedBy { if (it.id == t.categoryId) -1 else it.sortOrder }
                            items(ordered) { ce ->
                                FilterChip(selected = ce.id == t.categoryId, onClick = { vm.confirm(t.id, ce.id) }, label = { Text("${ce.glyph} ${ce.name}") }, colors = mtChipColors())
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                        androidx.compose.material3.TextButton(onClick = { onOpen(t.id) }) { Text("Edit details", color = c.mint) }
                        androidx.compose.material3.TextButton(onClick = { vm.reject(t.id) }) { Text("Not a payment", color = c.red) }
                    }
                }
            }
        }
    }
}
