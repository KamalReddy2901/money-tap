package app.moneytap.phone.ui

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import app.moneytap.core.money.AmountInput
import app.moneytap.phone.data.CategoryEntity
import app.moneytap.phone.data.PresetEntity
import app.moneytap.phone.detect.MessagesNotificationListener
import java.time.LocalDate
import java.util.UUID

@Composable
fun SettingsScreen(vm: AppViewModel, go: (Dest) -> Unit) {
    val c = Mt.colors
    val s by vm.settings.collectAsState()
    var passFor by remember { mutableStateOf<String?>(null) } // "backup" or "restore"
    var pendingRestore by remember { mutableStateOf<android.net.Uri?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }
    var backupPass by remember { mutableStateOf("") }

    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::exportCsv) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        uri?.let { vm.exportBackup(it, backupPass.ifBlank { null }) }; backupPass = ""
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { u -> pendingRestore = u; vm.restore(u, null) { passFor = "restore" } }
    }

    LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Settings", color = c.text, fontSize = 26.sp) }
        item {
            Card(padding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                SettingRow("Automatic detection", if (s.smsDetection || s.notificationDetection) "On · Axis Bank alerts" else "Off", onClick = { go(Dest.Detection) }) { Chevron() }
                HorizontalDivider(color = c.outline)
                SettingRow("Budgets", listOfNotNull(s.monthlyBudgetPaise?.let { "Month ${rupees(it)}" }, s.dailyTargetPaise?.let { "Day ${rupees(it)}" }).joinToString(" · ").ifBlank { "None set" }, onClick = { go(Dest.Budgets) }) { Chevron() }
                HorizontalDivider(color = c.outline)
                SettingRow("Categories", "Add, rename, reorder", onClick = { go(Dest.Categories) }) { Chevron() }
                HorizontalDivider(color = c.outline)
                SettingRow("Quick-add presets", "Shortcuts for the watch and phone", onClick = { go(Dest.Presets) }) { Chevron() }
                HorizontalDivider(color = c.outline)
                SettingRow("Remembered merchants", "Suggested categories and trusted merchants", onClick = { go(Dest.Merchants) }) { Chevron() }
            }
        }
        item {
            Card(padding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                SectionLabel("Privacy", Modifier.padding(top = 10.dp))
                ToggleRow("App lock", "Fingerprint or screen lock to open; hides the app in Recents", s.appLock) { on -> vm.updateSettings { it.copy(appLock = on) } }
                ToggleRow("Hide amounts on watch", "Tiles, complications and the watch home show •••", s.hideAmountsOnWatch) { on -> vm.updateSettings { it.copy(hideAmountsOnWatch = on) } }
                ToggleRow("Hide amounts in notifications", "Review alerts say \"A payment\" instead of the amount", s.hideAmountsInNotifications) { on -> vm.updateSettings { it.copy(hideAmountsInNotifications = on) } }
                ToggleRow("Review notifications", "Ask on phone and watch when a payment needs a category", s.reviewNotifications) { on -> vm.updateSettings { it.copy(reviewNotifications = on) } }
            }
        }
        item {
            Card(padding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                SectionLabel("Your data", Modifier.padding(top = 10.dp))
                SettingRow("Export CSV", "For spreadsheets. Not encrypted.", onClick = { csv.launch("money-tap-${LocalDate.now()}.csv") })
                SettingRow("Back up", "Save a file you can restore later; optional passphrase", onClick = { passFor = "backup" })
                SettingRow("Restore from backup", "Adds records that aren't already here; never overwrites", onClick = { restore.launch(arrayOf("*/*")) })
                ToggleRow("Demo mode", "Show invented sample data instead of your ledger", s.demoMode) { on -> vm.updateSettings { it.copy(demoMode = on) } }
                SettingRow("Delete all data", "Erase every record, category and setting", onClick = { confirmWipe = true })
            }
        }
        item {
            Text("Money Tap 1.0 · Stores everything on this phone. No internet permission, no ads, no analytics. Times are Indian Standard Time.",
                color = c.textTertiary, fontSize = 12.sp)
        }
    }

    if (passFor != null) {
        var p by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { passFor = null },
            title = { Text(if (passFor == "backup") "Protect this backup?" else "Backup passphrase") },
            text = {
                Column {
                    Text(if (passFor == "backup") "With a passphrase (8+ characters) the file is encrypted. Without one, anyone who gets the file can read your transactions. There is no way to recover a forgotten passphrase."
                    else "This backup is encrypted. Enter its passphrase.", color = c.textSecondary, fontSize = 13.sp)
                    OutlinedTextField(p, { p = it }, label = { Text("Passphrase") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = mtFieldColors(), modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = p.isEmpty() && passFor == "backup" || p.length >= 8, onClick = {
                    if (passFor == "backup") { backupPass = p; backup.launch("money-tap-backup-${LocalDate.now()}.moneytap") }
                    else pendingRestore?.let { vm.restore(it, p) {} }
                    passFor = null
                }) { Text(if (passFor == "backup" && p.isEmpty()) "Save unencrypted" else "Continue") }
            },
            dismissButton = { TextButton(onClick = { passFor = null }) { Text("Cancel") } },
        )
    }
    if (confirmWipe) {
        var typed by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Delete everything?") },
            text = {
                Column {
                    Text("This permanently erases your ledger, categories, presets, remembered merchants and settings on this phone. Make a backup first if you might want it back. Type DELETE to confirm.", color = c.textSecondary, fontSize = 13.sp)
                    OutlinedTextField(typed, { typed = it }, singleLine = true, colors = mtFieldColors(), modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = { TextButton(enabled = typed == "DELETE", onClick = { vm.deleteAllData(); confirmWipe = false }) { Text("Delete everything", color = c.red) } },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun Chevron() = Text("›", color = Mt.colors.textTertiary, fontSize = 22.sp)

@Composable
fun DetectionScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = Mt.colors
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    fun granted(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    var refresh by remember { mutableStateOf(0) }
    val receiveOk = remember(refresh) { granted(Manifest.permission.RECEIVE_SMS) }
    val readOk = remember(refresh) { granted(Manifest.permission.READ_SMS) }
    val notifOk = remember(refresh) { Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS) }
    val listenerOk = remember(refresh) { NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName) }

    val smsPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        refresh++
        if (res[Manifest.permission.RECEIVE_SMS] == true) vm.updateSettings { it.copy(smsDetection = true) }
    }
    val readPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> refresh++; if (ok) vm.backfill(60) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Automatic detection", onBack)
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text("Money Tap reads Axis Bank debit alerts on this phone and turns them into records for you to confirm. BHIM and Supermoney payments show up through these bank alerts.",
                    color = c.textSecondary, fontSize = 13.sp)
            }
            item {
                Card(padding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                    SectionLabel("Bank SMS", Modifier.padding(top = 10.dp))
                    ToggleRow("Read Axis Bank SMS", if (receiveOk) "Only messages from AXISBK sender ids are read. Everything else is ignored." else "Needs SMS permission", s.smsDetection && receiveOk) { on ->
                        if (on && !receiveOk) {
                            val perms = mutableListOf(Manifest.permission.RECEIVE_SMS)
                            if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
                            smsPerm.launch(perms.toTypedArray())
                        } else vm.updateSettings { it.copy(smsDetection = on) }
                    }
                    SettingRow("Import recent bank SMS", if (readOk) "Scan the last 60 days of Axis Bank alerts into Review" else "Optional. Asks to read your SMS inbox once; only AXISBK messages are queried.",
                        onClick = { if (!s.smsDetection) return@SettingRow; if (readOk) vm.backfill(60) else readPerm.launch(Manifest.permission.READ_SMS) })
                    if (!notifOk) SettingRow("Allow notifications", "So payments to review can reach your phone and watch", onClick = { smsPerm.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) })
                }
            }
            item {
                Card(padding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                    SectionLabel("Alternative without SMS permission", Modifier.padding(top = 10.dp))
                    Text("Reads bank alerts from Google Messages or Samsung Messages notifications instead. Works only while those notifications are shown and not hidden on the lock screen.",
                        color = c.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
                    ToggleRow("Use Messages notifications", if (listenerOk) "Notification access granted" else "Needs notification access", s.notificationDetection && listenerOk) { on ->
                        if (on && !listenerOk) {
                            val i = if (Build.VERSION.SDK_INT >= 30) Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(ctx, MessagesNotificationListener::class.java).flattenToString())
                            else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            runCatching { ctx.startActivity(i) }.onFailure { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                        }
                        vm.updateSettings { it.copy(notificationDetection = on) }
                        refresh++
                    }
                }
            }
            item {
                Card(padding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)) {
                    SectionLabel("Trust", Modifier.padding(top = 10.dp))
                    ToggleRow("Auto-confirm trusted merchants", "Skip review for merchants you've marked trusted (in Remembered merchants) after 2 confirmations", s.autoConfirmTrusted) { on -> vm.updateSettings { it.copy(autoConfirmTrusted = on) } }
                }
            }
            if (s.unrecognisedBankMessages > 0) item {
                Text("${s.unrecognisedBankMessages} Axis Bank message${if (s.unrecognisedBankMessages == 1) " was" else "s were"} in a format Money Tap doesn't know yet (for example credits or card spends). They were not recorded. Share a redacted copy to add support.",
                    color = c.amber, fontSize = 12.sp)
            }
            item {
                Text("What is never done: no OTPs, passwords or personal chats are read or kept; message text is never stored, logged or sent anywhere; Money Tap has no internet permission. You can turn this off at any time, and revoke the permission in Android settings.",
                    color = c.textTertiary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun BudgetsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = Mt.colors
    val s by vm.settings.collectAsState()
    val cats by vm.categories.collectAsState()
    var month by remember { mutableStateOf(s.monthlyBudgetPaise?.let(AmountInput::toEditable) ?: "") }
    var day by remember { mutableStateOf(s.dailyTargetPaise?.let(AmountInput::toEditable) ?: "") }
    var warn by remember { mutableStateOf(s.warnAtPercent.toString()) }
    fun paiseOrNull(t: String) = (AmountInput.parse(t) as? AmountInput.Result.Ok)?.paise
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Budgets", onBack) {
            TextButton(onClick = {
                vm.updateSettings { it.copy(monthlyBudgetPaise = paiseOrNull(month), dailyTargetPaise = paiseOrNull(day), warnAtPercent = warn.toIntOrNull()?.coerceIn(10, 100) ?: 80) }
                onBack()
            }) { Text("Save", color = c.mint, fontWeight = FontWeight.SemiBold) }
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("All optional. Leave a field empty for no budget.", color = c.textSecondary, fontSize = 13.sp) }
            item { OutlinedTextField(month, { month = it }, label = { Text("Monthly budget (₹)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = mtFieldColors(), modifier = Modifier.fillMaxWidth()) }
            item {
                OutlinedTextField(day, { day = it }, label = { Text("Daily spending target (₹)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = mtFieldColors(), modifier = Modifier.fillMaxWidth(),
                    supportingText = { Text("A limit you choose. Different from your average per day, which Money Tap only reports.") })
            }
            item { OutlinedTextField(warn, { warn = it.filter(Char::isDigit).take(3) }, label = { Text("Warn me at (% of budget)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = mtFieldColors(), modifier = Modifier.fillMaxWidth()) }
            item { SectionLabel("Category budgets (monthly)", Modifier.padding(top = 8.dp)) }
            cats.filter { !it.archived }.forEach { cat ->
                item(key = cat.id) {
                    var v by remember(cat.id) { mutableStateOf(cat.monthlyBudgetPaise?.let(AmountInput::toEditable) ?: "") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${cat.glyph}  ${cat.name}", color = c.text, modifier = Modifier.weight(1f))
                        OutlinedTextField(v, { v = it; vm.saveCategory(cat.copy(monthlyBudgetPaise = paiseOrNull(it))) }, placeholder = { Text("None") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = mtFieldColors(), modifier = Modifier.width(140.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun CategoriesScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = Mt.colors
    val cats by vm.categories.collectAsState()
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Categories", onBack) {
            TextButton(onClick = { editing = CategoryEntity("c-" + UUID.randomUUID().toString().take(8), "", "•", cats.size, false, null) }) { Text("Add", color = c.mint) }
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            itemsIndexed(cats, key = { _, it -> it.id }) { i, cat ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlyphBadge(cat.glyph)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cat.name, color = if (cat.archived) c.textTertiary else c.text, fontSize = 15.sp)
                        if (cat.archived) Text("Hidden", color = c.textTertiary, fontSize = 12.sp)
                    }
                    TextButton(enabled = i > 0, onClick = { vm.reorderCategories(cats.toMutableList().apply { add(i - 1, removeAt(i)) }) }) { Text("↑") }
                    TextButton(enabled = i < cats.lastIndex, onClick = { vm.reorderCategories(cats.toMutableList().apply { add(i + 1, removeAt(i)) }) }) { Text("↓") }
                    TextButton(onClick = { editing = cat }) { Text("Edit", color = c.mint) }
                }
            }
            item { Text("Hiding a category keeps its past records. Categories are never deleted, so history stays intact.", color = c.textTertiary, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp)) }
        }
    }
    editing?.let { e ->
        var name by remember(e.id) { mutableStateOf(e.name) }
        var glyph by remember(e.id) { mutableStateOf(e.glyph) }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(if (e.name.isEmpty()) "New category" else "Edit category") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it.take(24) }, label = { Text("Name") }, singleLine = true, colors = mtFieldColors())
                    OutlinedTextField(glyph, { glyph = it.take(2) }, label = { Text("Emoji") }, singleLine = true, colors = mtFieldColors(), modifier = Modifier.padding(top = 8.dp))
                    if (e.name.isNotEmpty()) TextButton(onClick = { vm.saveCategory(e.copy(archived = !e.archived)); editing = null }) { Text(if (e.archived) "Show again" else "Hide category", color = c.amber) }
                }
            },
            confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { vm.saveCategory(e.copy(name = name.trim(), glyph = glyph.ifBlank { "•" })); editing = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } })
    }
}

@Composable
fun PresetsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = Mt.colors
    val presets by vm.presets.collectAsState()
    val cats by vm.categories.collectAsState()
    var editing by remember { mutableStateOf<PresetEntity?>(null) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Quick-add presets", onBack) {
            TextButton(onClick = { editing = PresetEntity(UUID.randomUUID().toString(), "", 0, null, presets.size) }) { Text("Add", color = c.mint) }
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            item { Text("Presets appear on the watch, its Quick Expense tile, and the phone's Add screen. Make your own, like \"Tea ₹20\".", color = c.textSecondary, fontSize = 13.sp) }
            if (presets.isEmpty()) item { EmptyState("No presets yet", "Add the things you buy most often.") }
            itemsIndexed(presets, key = { _, p -> p.id }) { _, p ->
                SettingRow(p.label, "${rupees(p.amountPaise)} · ${cats.firstOrNull { it.id == p.categoryId }?.name ?: "No category"}", onClick = { editing = p }) {
                    TextButton(onClick = { vm.deletePreset(p.id) }) { Text("Remove", color = c.red) }
                }
            }
        }
    }
    editing?.let { e ->
        var label by remember(e.id) { mutableStateOf(e.label) }
        var amount by remember(e.id) { mutableStateOf(if (e.amountPaise > 0) AmountInput.toEditable(e.amountPaise) else "") }
        var cat by remember(e.id) { mutableStateOf(e.categoryId) }
        val parsed = AmountInput.parse(amount) as? AmountInput.Result.Ok
        AlertDialog(onDismissRequest = { editing = null }, title = { Text("Preset") },
            text = {
                Column {
                    OutlinedTextField(label, { label = it.take(20) }, label = { Text("Label") }, singleLine = true, colors = mtFieldColors())
                    OutlinedTextField(amount, { amount = it }, label = { Text("Amount (₹)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = mtFieldColors(), modifier = Modifier.padding(top = 8.dp))
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                        items(cats.size) { i -> val ce = cats[i]
                            androidx.compose.material3.FilterChip(selected = cat == ce.id, onClick = { cat = ce.id }, label = { Text("${ce.glyph} ${ce.name}") }, colors = mtChipColors()) }
                    }
                }
            },
            confirmButton = { TextButton(enabled = label.isNotBlank() && parsed != null, onClick = { vm.savePreset(e.copy(label = label.trim(), amountPaise = parsed!!.paise, categoryId = cat)); editing = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } })
    }
}

@Composable
fun MerchantsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val c = Mt.colors
    val rules by vm.rules.collectAsState()
    val cats by vm.categories.collectAsState()
    val s by vm.settings.collectAsState()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Remembered merchants", onBack)
        LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            item {
                Text("Learned from your confirmations. \"Trusted\" merchants skip review" + if (s.autoConfirmTrusted) "." else " once you turn on auto-confirm in Automatic detection.",
                    color = c.textSecondary, fontSize = 13.sp)
            }
            if (rules.isEmpty()) item { EmptyState("Nothing learned yet", "Confirm a few payments and Money Tap will start suggesting categories.") }
            itemsIndexed(rules, key = { _, r -> r.merchantKey }) { _, r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.displayName, color = c.text, fontSize = 15.sp)
                        Text("${cats.firstOrNull { it.id == r.categoryId }?.name ?: r.categoryId} · confirmed ${r.confirmations}×", color = c.textSecondary, fontSize = 12.sp)
                    }
                    androidx.compose.material3.Switch(checked = r.autoConfirm, onCheckedChange = { vm.setAutoConfirm(r.merchantKey, it) },
                        colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = c.mint, checkedThumbColor = c.onMint))
                    TextButton(onClick = { vm.forgetMerchant(r.merchantKey) }) { Text("Forget", color = c.red) }
                }
            }
        }
    }
}

@Composable
fun OnboardingScreen(vm: AppViewModel, onDone: () -> Unit) {
    val c = Mt.colors
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Spacer(Modifier.height(24.dp)); Text("Money Tap", color = c.mint, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        item { Text("Know where your money goes, without the typing.", color = c.text, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold) }
        item {
            Card {
                Bullet("Private by design", "Your ledger lives only on this phone. The app has no internet permission, no ads and no analytics.")
                Bullet("Bank alerts, not bank logins", "Optionally reads Axis Bank debit SMS to suggest records. Never your passwords, PINs or OTPs.")
                Bullet("You stay in charge", "Detected payments wait for your OK before they count. Manual entry always works.")
                Bullet("Your watch, too", "Log cash in seconds from the Galaxy Watch and glance at today's total.")
            }
        }
        item {
            Button(onClick = { vm.updateSettings { it.copy(onboardingDone = true) }; onDone() }, colors = ButtonDefaults.buttonColors(containerColor = c.mint, contentColor = c.onMint),
                modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Get started", fontWeight = FontWeight.SemiBold) }
        }
        item {
            TextButton(onClick = { vm.updateSettings { it.copy(onboardingDone = true, demoMode = true) }; onDone() }, modifier = Modifier.fillMaxWidth()) {
                Text("Look around with demo data first", color = c.textSecondary)
            }
        }
        item { Text("Turn on bank SMS detection any time in Settings › Automatic detection.", color = c.textTertiary, fontSize = 12.sp) }
    }
}

@Composable
private fun Bullet(title: String, body: String) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(title, color = Mt.colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(body, color = Mt.colors.textSecondary, fontSize = 13.sp)
    }
}
