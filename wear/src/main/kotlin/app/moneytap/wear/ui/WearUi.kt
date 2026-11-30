package app.moneytap.wear.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import app.moneytap.core.input.CategoryGuess
import app.moneytap.core.input.QuickEntryParser
import app.moneytap.core.money.AmountInput
import app.moneytap.core.money.RupeeFormat
import app.moneytap.wear.data.WatchRepository
import app.moneytap.wear.data.WatchSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val Mint = Color(0xFF5FE0AE)
val OnMint = Color(0xFF00281A)
val Amber = Color(0xFFF5B94D)
val Red = Color(0xFFFF7A70)
val Secondary = Color(0xFFA3ADA8)
private val Tnum = "tnum, lnum"

fun watchAmount(paise: Long, hide: Boolean) = if (hide) "₹•••" else RupeeFormat.format(paise, RupeeFormat.Paise.AUTO)

/** A draft expense moving through keypad/voice -> category -> confirm. */
class Draft {
    var paise by mutableStateOf<Long?>(null)
    var categoryId by mutableStateOf<String?>(null)
    var note by mutableStateOf<String?>(null)
    var fromVoice by mutableStateOf(false)
    var candidates by mutableStateOf<List<Long>>(emptyList())
    fun reset() { paise = null; categoryId = null; note = null; fromVoice = false; candidates = emptyList() }
}

@Composable
fun MoneyTapWear(repo: WatchRepository, startRoute: String?) {
    MaterialTheme(colorScheme = ColorScheme(primary = Mint, onPrimary = OnMint, background = Color.Black)) {
        AppScaffold {
            val nav = rememberSwipeDismissableNavController()
            val draft = remember { Draft() }
            val snap by repo.snapshot.collectAsState()
            LaunchedEffect(startRoute) {
                when {
                    startRoute == null -> Unit
                    startRoute.startsWith("preset:") -> {
                        val p = snap.summary?.presets?.firstOrNull { it.id == startRoute.removePrefix("preset:") }
                        if (p != null) { draft.reset(); draft.paise = p.amountPaise; draft.categoryId = p.categoryId; draft.note = p.label; nav.navigate("confirm") }
                    }
                    else -> { draft.reset(); nav.navigate(startRoute) }
                }
            }
            SwipeDismissableNavHost(navController = nav, startDestination = "home") {
                composable("home") {
                    HomeScreen(snap,
                        onAdd = { draft.reset(); nav.navigate("keypad") },
                        onVoice = { draft.reset(); nav.navigate("voice") },
                        onPresets = { nav.navigate("presets") },
                        onRecent = { nav.navigate("recent") })
                }
                composable("keypad") { KeypadScreen(draft) { nav.navigate("category") } }
                composable("voice") {
                    VoiceScreen(draft, onParsed = { nav.navigate("category") { popUpTo("home") } }, onKeypad = { nav.navigate("keypad") { popUpTo("home") } })
                }
                composable("category") { CategoryScreen(draft, snap) { nav.navigate("confirm") } }
                composable("confirm") {
                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                    ConfirmScreen(draft, snap, onChangeCategory = { nav.navigate("category") }, onChangeAmount = { nav.navigate("keypad") }) {
                        scope.launch {
                            repo.addExpense(draft.paise!!, draft.categoryId, draft.note)
                            nav.navigate("saved") { popUpTo("home") }
                        }
                    }
                }
                composable("saved") { SavedScreen(snap) { nav.popBackStack("home", inclusive = false) } }
                composable("presets") {
                    PresetsScreen(snap) { p -> draft.reset(); draft.paise = p.amountPaise; draft.categoryId = p.categoryId; draft.note = p.label; nav.navigate("confirm") }
                }
                composable("recent") { RecentScreen(repo, snap) }
            }
        }
    }
}

@Composable
fun HomeScreen(s: WatchSnapshot, onAdd: () -> Unit, onVoice: () -> Unit, onPresets: () -> Unit, onRecent: () -> Unit) {
    val list = rememberScalingLazyListState(initialCenterItemIndex = 0)
    ScreenScaffold(scrollState = list) { pad ->
        ScalingLazyColumn(state = list, contentPadding = pad, modifier = Modifier.fillMaxSize()) {
            item {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(124.dp)) {
                    val budget = s.dailyBudget
                    if (budget != null) {
                        val frac = (s.todayPaise.toFloat() / budget).coerceIn(0f, 1f)
                        CircularProgressIndicator(
                            progress = { frac }, modifier = Modifier.fillMaxSize(), strokeWidth = 7.dp,
                            colors = androidx.wear.compose.material3.ProgressIndicatorDefaults.colors(
                                indicatorColor = if (s.todayPaise > budget) Red else if (frac >= 0.8f) Amber else Mint,
                                trackColor = Color(0xFF1C201E),
                            ),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("TODAY", style = TextStyle(fontSize = 11.sp, letterSpacing = 1.2.sp), color = Secondary)
                        Text(watchAmount(s.todayPaise, s.hideAmounts), style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = Tnum), color = Color.White, maxLines = 1)
                        val sub = when {
                            budget == null -> null
                            s.hideAmounts -> "of daily target"
                            s.todayPaise > budget -> "${RupeeFormat.format(s.todayPaise - budget)} over"
                            else -> "${RupeeFormat.format(budget - s.todayPaise)} left"
                        }
                        if (sub != null) Text(sub, fontSize = 12.sp, color = if (budget != null && s.todayPaise > budget) Red else Secondary)
                    }
                }
            }
            item {
                Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                    Text("+  Add expense", fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
            }
            if (s.summary?.demoMode == true) item { Text("DEMO DATA", color = Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            if (s.waitingCount > 0) item { Text("${s.waitingCount} waiting for phone", color = Amber, fontSize = 12.sp) }
            else if (s.summary == null) item { Text("Open Money Tap on your phone to connect", color = Secondary, fontSize = 12.sp, textAlign = TextAlign.Center) }
            if (s.needsReview > 0) item {
                FilledTonalButton(onClick = onRecent, modifier = Modifier.fillMaxWidth()) { Text("${s.needsReview} to review on phone", color = Amber) }
            }
            item { FilledTonalButton(onClick = onVoice, modifier = Modifier.fillMaxWidth()) { Text("🎙  Say it") } }
            item { FilledTonalButton(onClick = onPresets, modifier = Modifier.fillMaxWidth()) { Text("⚡  Presets") } }
            item { FilledTonalButton(onClick = onRecent, modifier = Modifier.fillMaxWidth()) { Text("Recent") } }
            item {
                Text("This month ${watchAmount(s.monthPaise, s.hideAmounts)}", color = Secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
fun KeypadScreen(draft: Draft, onNext: () -> Unit) {
    var text by remember { mutableStateOf(draft.paise?.let(AmountInput::toEditable) ?: "") }
    val parsed = AmountInput.parse(text) as? AmountInput.Result.Ok
    val haptic = LocalHapticFeedback.current
    ScreenScaffold(timeText = {}) { _ ->
        Column(Modifier.fillMaxSize().padding(top = 14.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
            Text(if (text.isEmpty()) "₹0" else "₹$text", style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = Tnum),
                color = if (text.isEmpty()) Secondary else Color.White, maxLines = 1)
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "⌫")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { k ->
                        Button(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            text = when (k) {
                                "⌫" -> text.dropLast(1)
                                "." -> if (text.contains('.')) text else (if (text.isEmpty()) "0." else "$text.")
                                else -> {
                                    val next = if (text == "0") k else text + k
                                    val decimals = next.substringAfter('.', "")
                                    if (next.length > 9 || decimals.length > 2) text else next
                                }
                            }
                        }, modifier = Modifier.width(48.dp).height(32.dp), colors = ButtonDefaults.filledTonalButtonColors()) {
                            Text(k, fontSize = 16.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Button(onClick = { if (parsed != null) { draft.paise = parsed.paise; onNext() } }, enabled = parsed != null,
                modifier = Modifier.width(96.dp).height(32.dp)) {
                Text("Next", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun VoiceScreen(draft: Draft, onParsed: () -> Unit, onKeypad: () -> Unit) {
    var heard by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (r.resultCode != Activity.RESULT_OK || text.isNullOrBlank()) { problem = "Didn't catch that"; return@rememberLauncherForActivityResult }
        heard = text
        when (val p = QuickEntryParser.parse(text)) {
            is QuickEntryParser.Result.Parsed -> {
                draft.paise = p.paise; draft.note = p.description; draft.categoryId = CategoryGuess.guess(p.description); draft.fromVoice = true
                onParsed()
            }
            is QuickEntryParser.Result.Ambiguous -> {
                draft.note = p.description; draft.categoryId = CategoryGuess.guess(p.description); draft.fromVoice = true
                draft.candidates = p.candidates
                problem = p.reason
            }
        }
    }
    val context = LocalContext.current
    fun listen() {
        problem = null
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "e.g. \"80 for lunch\"")
        if (i.resolveActivity(context.packageManager) != null) launcher.launch(i) else problem = "Voice input isn't available. Use the keypad."
    }
    LaunchedEffect(Unit) { listen() }
    val list = rememberScalingLazyListState()
    ScreenScaffold(scrollState = list) { pad ->
        ScalingLazyColumn(state = list, contentPadding = pad) {
            item { ListHeader { Text("Say an expense") } }
            heard?.let { item { Text("\"$it\"", color = Secondary, fontSize = 13.sp, textAlign = TextAlign.Center) } }
            problem?.let { item { Text(it, color = Amber, fontSize = 13.sp, textAlign = TextAlign.Center) } }
            items(draft.candidates) { c ->
                Button(onClick = { draft.paise = c; onParsed() }, modifier = Modifier.fillMaxWidth()) { Text("Use ${RupeeFormat.format(c)}") }
            }
            item { FilledTonalButton(onClick = { listen() }, modifier = Modifier.fillMaxWidth()) { Text("🎙  Try again") } }
            item { FilledTonalButton(onClick = onKeypad, modifier = Modifier.fillMaxWidth()) { Text("Use keypad") } }
        }
    }
}

@Composable
fun CategoryScreen(draft: Draft, s: WatchSnapshot, onPicked: () -> Unit) {
    val list = rememberScalingLazyListState()
    val cats = s.categories.sortedBy { if (it.id == draft.categoryId) 0 else 1 }
    ScreenScaffold(scrollState = list) { pad ->
        ScalingLazyColumn(state = list, contentPadding = pad) {
            item { ListHeader { Text(draft.paise?.let { RupeeFormat.format(it) } ?: "", style = TextStyle(fontFeatureSettings = Tnum)) } }
            items(cats) { c ->
                Button(onClick = { draft.categoryId = c.id; onPicked() }, modifier = Modifier.fillMaxWidth(),
                    colors = if (c.id == draft.categoryId) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()) {
                    Text("${c.glyph}  ${c.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            item { FilledTonalButton(onClick = { draft.categoryId = null; onPicked() }, modifier = Modifier.fillMaxWidth()) { Text("Skip") } }
        }
    }
}

@Composable
fun ConfirmScreen(draft: Draft, s: WatchSnapshot, onChangeCategory: () -> Unit, onChangeAmount: () -> Unit, onSave: () -> Unit) {
    val list = rememberScalingLazyListState()
    val cat = s.categories.firstOrNull { it.id == draft.categoryId }
    var saving by remember { mutableStateOf(false) }
    ScreenScaffold(scrollState = list, edgeButton = { EdgeButton(onClick = { if (!saving) { saving = true; onSave() } }) { Text("Save") } }) { pad ->
        ScalingLazyColumn(state = list, contentPadding = pad) {
            item { Text(if (draft.fromVoice) "Is this right?" else "Confirm", color = Secondary, fontSize = 12.sp) }
            item {
                Text(draft.paise?.let { RupeeFormat.format(it) } ?: "", style = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = Tnum), color = Color.White)
            }
            draft.note?.let { item { Text(it, color = Secondary, fontSize = 14.sp, maxLines = 2, textAlign = TextAlign.Center) } }
            item { FilledTonalButton(onClick = onChangeCategory, modifier = Modifier.fillMaxWidth()) { Text(cat?.let { "${it.glyph}  ${it.name}" } ?: "Add category") } }
            item { FilledTonalButton(onClick = onChangeAmount, modifier = Modifier.fillMaxWidth()) { Text("Change amount") } }
            item { Text("Cash · saved on watch, sent to phone", color = Secondary, fontSize = 11.sp, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
fun SavedScreen(s: WatchSnapshot, onDone: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); delay(1400); onDone() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("✓", color = Mint, fontSize = 40.sp)
            Text("Saved", color = Color.White, fontSize = 18.sp)
            Spacer(Modifier.height(4.dp))
            Text(if (s.summary == null) "Will sync when your phone connects" else "Today ${watchAmount(s.todayPaise, s.hideAmounts)}", color = Secondary, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun PresetsScreen(s: WatchSnapshot, onPick: (app.moneytap.sync.SyncPreset) -> Unit) {
    val list = rememberScalingLazyListState()
    val presets = s.summary?.presets.orEmpty()
    ScreenScaffold(scrollState = list) { pad ->
        ScalingLazyColumn(state = list, contentPadding = pad) {
            item { ListHeader { Text("Presets") } }
            if (presets.isEmpty()) item { Text("Create presets in the phone app: Settings › Quick-add presets", color = Secondary, fontSize = 13.sp, textAlign = TextAlign.Center) }
            items(presets) { p ->
                Button(onClick = { onPick(p) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.filledTonalButtonColors()) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(p.label, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(RupeeFormat.format(p.amountPaise), style = TextStyle(fontFeatureSettings = Tnum))
                    }
                }
            }
        }
    }
}

@Composable
fun RecentScreen(repo: WatchRepository, s: WatchSnapshot) {
    val list = rememberScalingLazyListState()
    val local by repo.observeRecent().collectAsState(initial = emptyList())
    val waiting = local.filter { it.state != "SYNCED" }
    ScreenScaffold(scrollState = list) { pad ->
        ScalingLazyColumn(state = list, contentPadding = pad) {
            item { ListHeader { Text("Recent") } }
            if (waiting.isNotEmpty()) item { Text("Waiting for phone", color = Amber, fontSize = 12.sp) }
            items(waiting) { e -> Row2(e.note ?: s.categories.firstOrNull { it.id == e.categoryId }?.name ?: "Expense", watchAmount(e.amountPaise, s.hideAmounts), "Queued") }
            val recent = s.summary?.recent.orEmpty()
            if (recent.isNotEmpty()) item { Text("On phone", color = Secondary, fontSize = 12.sp) }
            items(recent) { r -> Row2(r.title, watchAmount(r.amountPaise, s.hideAmounts), if (r.needsReview) "Review on phone" else null) }
            if (waiting.isEmpty() && recent.isEmpty()) item { Text("Nothing yet", color = Secondary, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun Row2(title: String, amount: String, tag: String?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row {
            Text(title, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
            Text(amount, style = TextStyle(fontSize = 14.sp, fontFeatureSettings = Tnum))
        }
        if (tag != null) Text(tag, color = Amber, fontSize = 11.sp)
    }
}
