package app.moneytap.phone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneytap.core.merchant.MerchantKey
import app.moneytap.core.model.Direction
import app.moneytap.core.model.EntrySource
import app.moneytap.core.model.PaymentMethod
import app.moneytap.core.model.PaymentStatus
import app.moneytap.core.model.ReviewState
import app.moneytap.core.money.AmountInput
import app.moneytap.core.time.IndiaTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

@Composable
fun mtFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Mt.colors.mint, unfocusedBorderColor = Mt.colors.outline, cursorColor = Mt.colors.mint,
    focusedLabelColor = Mt.colors.mint, unfocusedLabelColor = Mt.colors.textSecondary,
    focusedTextColor = Mt.colors.text, unfocusedTextColor = Mt.colors.text,
)

@Composable
fun mtChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Mt.colors.mint, selectedLabelColor = Mt.colors.onMint,
    labelColor = Mt.colors.textSecondary, containerColor = Mt.colors.surface,
)

/** Pill chip: white when selected, outlined when not, with a haptic tick. */
@Composable
fun MtChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, colors: androidx.compose.material3.SelectableChipColors = mtChipColors(), modifier: Modifier = Modifier) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    FilterChip(
        selected = selected, onClick = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentTick); onClick() },
        label = label, modifier = modifier, shape = androidx.compose.foundation.shape.RoundedCornerShape(50), colors = colors,
        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = Mt.colors.outline, selectedBorderColor = Mt.colors.mint),
    )
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        TextAction("‹ Back", onBack, color = Mt.colors.textSecondary)
        Text(title.uppercase(), style = app.moneytap.brand.Nd.dot(22.sp), color = Mt.colors.text, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
        action?.invoke()
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(vm: AppViewModel, id: String?, onDone: () -> Unit) {
    val c = Mt.colors
    val all by vm.transactions.collectAsState()
    val cats by vm.categories.collectAsState()
    val presets by vm.presets.collectAsState()
    val rules by vm.rules.collectAsState()
    val existing = remember(id) { id?.let { i -> all.firstOrNull { it.id == i } } }
    val now = remember { System.currentTimeMillis() }

    var amount by rememberSaveable { mutableStateOf(existing?.let { AmountInput.toEditable(it.amountPaise) } ?: "") }
    var merchant by rememberSaveable { mutableStateOf(existing?.merchant ?: "") }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var categoryId by rememberSaveable { mutableStateOf(existing?.categoryId) }
    var direction by rememberSaveable { mutableStateOf(existing?.direction ?: Direction.EXPENSE) }
    var method by rememberSaveable { mutableStateOf(existing?.paymentMethod ?: PaymentMethod.CASH) }
    var status by rememberSaveable { mutableStateOf(existing?.paymentStatus ?: PaymentStatus.SUCCESS) }
    var occurredAt by rememberSaveable { mutableStateOf(existing?.occurredAt ?: now) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (existing == null) runCatching { focus.requestFocus() } }

    // Suggest a category from remembered merchants while typing.
    val suggestion = MerchantKey.of(merchant)?.let { k -> rules.firstOrNull { it.merchantKey == k } }
    LaunchedEffect(suggestion?.categoryId) { if (categoryId == null && suggestion != null) categoryId = suggestion.categoryId }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(if (existing == null) "Add expense" else "Edit", onBack = onDone) {
            if (existing != null) TextAction("Delete", { confirmDelete = true }, color = c.red)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (existing == null && presets.isNotEmpty()) {
                SectionLabel("Quick add")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { p ->
                        MtChip(selected = false, onClick = {
                            amount = AmountInput.toEditable(p.amountPaise); note = p.label; categoryId = p.categoryId ?: categoryId
                        }, label = { Text("${p.label} ${rupees(p.amountPaise)}") })
                    }
                }
            }
            OutlinedTextField(
                value = amount, onValueChange = { amount = it.take(16); error = null },
                label = { Text("Amount (₹)") }, singleLine = true, textStyle = AmountLarge,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = error != null, supportingText = error?.let { { Text(it, color = c.red) } },
                colors = mtFieldColors(), modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Direction.EXPENSE to "Expense", Direction.REFUND to "Refund", Direction.INCOME to "Income", Direction.OWN_TRANSFER to "Own transfer").forEach { (d, l) ->
                    MtChip(selected = direction == d, onClick = { direction = d }, label = { Text(l) }, colors = mtChipColors())
                }
            }
            SectionLabel("Category")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                cats.filter { !it.archived || it.id == categoryId }.forEach { cat ->
                    MtChip(selected = categoryId == cat.id, onClick = { categoryId = if (categoryId == cat.id) null else cat.id },
                        label = { Text(cat.name) }, colors = mtChipColors())
                }
            }
            OutlinedTextField(merchant, { merchant = it.take(60) }, label = { Text("Merchant or person (optional)") }, singleLine = true,
                colors = mtFieldColors(), modifier = Modifier.fillMaxWidth(),
                supportingText = suggestion?.let { r -> { Text("Remembered: ${cats.firstOrNull { it.id == r.categoryId }?.name ?: r.categoryId}", color = c.textSecondary) } })
            OutlinedTextField(note, { note = it.take(120) }, label = { Text("Note (optional)") }, colors = mtFieldColors(), modifier = Modifier.fillMaxWidth())
            SectionLabel("Paid with")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(PaymentMethod.CASH to "Cash", PaymentMethod.UPI to "UPI", PaymentMethod.CARD to "Card", PaymentMethod.WALLET to "Wallet", PaymentMethod.BANK_TRANSFER to "Bank", PaymentMethod.OTHER to "Other").forEach { (m, l) ->
                    MtChip(selected = method == m, onClick = { method = m }, label = { Text(l) }, colors = mtChipColors())
                }
            }
            SectionLabel("When")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val today = IndiaTime.dateOf(now)
                val chosen = IndiaTime.dateOf(occurredAt)
                MtChip(selected = chosen == today, onClick = { occurredAt = shiftToDate(occurredAt, today) }, label = { Text("Today") }, colors = mtChipColors())
                MtChip(selected = chosen == today.minusDays(1), onClick = { occurredAt = shiftToDate(occurredAt, today.minusDays(1)) }, label = { Text("Yesterday") }, colors = mtChipColors())
                MtChip(selected = chosen < today.minusDays(1), onClick = { showDate = true }, label = { Text(if (chosen < today.minusDays(1)) istDay(occurredAt) else "Pick date") }, colors = mtChipColors())
            }
            if (existing != null) {
                SectionLabel("Payment status")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentStatus.entries.forEach { st ->
                        MtChip(selected = status == st, onClick = { status = st }, label = { Text(st.name.lowercase().replaceFirstChar { it.uppercase() }) }, colors = mtChipColors())
                    }
                }
                Text("Only successful payments count toward totals.", color = c.textTertiary, fontSize = 12.sp)
                Card {
                    SectionLabel("Record")
                    val lines = listOfNotNull(
                        "Source: " + when (existing.source) {
                            EntrySource.BANK_SMS -> "${existing.sourceApp ?: "Bank"} SMS"; EntrySource.NOTIFICATION -> "Messages notification"
                            EntrySource.MANUAL_WATCH -> "Watch"; EntrySource.MANUAL_PHONE -> "Phone"; EntrySource.IMPORT -> "Restored backup"; EntrySource.DEMO -> "Demo data"
                        },
                        existing.externalRef?.let { "UPI reference: $it" },
                        existing.accountMask?.let { "Account: $it" },
                        existing.confidence?.let { "Detection confidence: $it%" },
                        "Time: ${istDay(existing.occurredAt)}, ${istTime(existing.occurredAt)} IST",
                    )
                    lines.forEach { Text(it, color = c.textSecondary, fontSize = 13.sp) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        PillButton(
            text = if (existing?.needsReview == true) "Confirm" else "Save",
            onClick = {
                when (val r = AmountInput.parse(amount)) {
                    is AmountInput.Result.Invalid -> error = when (r.reason) {
                        AmountInput.Reason.EMPTY -> "Enter an amount"
                        AmountInput.Reason.ZERO -> "Amount must be more than ₹0"
                        AmountInput.Reason.NEGATIVE -> "Enter a positive amount; choose Refund or Income for money in"
                        AmountInput.Reason.TOO_MANY_DECIMALS -> "Use at most two decimal places"
                        AmountInput.Reason.TOO_LARGE -> "That's more than ₹10,00,000; check the amount"
                        AmountInput.Reason.NOT_A_NUMBER -> "That doesn't look like an amount"
                    }
                    is AmountInput.Result.Ok -> {
                        val t = System.currentTimeMillis()
                        val base = existing ?: app.moneytap.core.model.Transaction(
                            id = UUID.randomUUID().toString(), amountPaise = r.paise, occurredAt = occurredAt, direction = direction,
                            paymentStatus = PaymentStatus.SUCCESS, reviewState = ReviewState.CONFIRMED, source = EntrySource.MANUAL_PHONE,
                            createdAt = t, updatedAt = t,
                        )
                        val categoryChanged = existing == null || existing.categoryId != categoryId
                        vm.save(base.copy(
                            amountPaise = r.paise, occurredAt = occurredAt, direction = direction, paymentStatus = status,
                            reviewState = ReviewState.CONFIRMED, possibleDuplicateOf = null,
                            merchant = merchant.trim().ifBlank { null }, note = note.trim().ifBlank { null },
                            categoryId = categoryId, paymentMethod = method, updatedAt = t,
                        ), learnCategory = categoryChanged)
                        onDone()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(20.dp),
        )
    }

    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = IndiaTime.dateOf(occurredAt).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(onDismissRequest = { showDate = false }, confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { ms -> occurredAt = shiftToDate(occurredAt, Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()) }
                showDate = false
            }) { Text("OK") }
        }) { DatePicker(state) }
    }
    if (confirmDelete && existing != null) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this record?") }, text = { Text("You can undo right after deleting.") },
            confirmButton = { TextButton(onClick = { vm.delete(existing.id); confirmDelete = false; onDone() }) { Text("Delete", color = c.red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
    }
}

/** Keeps the time of day (IST) and moves the date. Future dates clamp to now. */
private fun shiftToDate(ms: Long, date: LocalDate): Long {
    val z = Instant.ofEpochMilli(ms).atZone(IndiaTime.ZONE)
    val moved = date.atTime(z.toLocalTime()).atZone(IndiaTime.ZONE).toInstant().toEpochMilli()
    return minOf(moved, System.currentTimeMillis())
}
