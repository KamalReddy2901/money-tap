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
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.wear.compose.material3.Typography
import app.moneytap.brand.DotRing
import app.moneytap.brand.Nd
import app.moneytap.brand.dotAmount
import app.moneytap.brand.dotGrid
import app.moneytap.brand.tick
import app.moneytap.core.input.CategoryGuess
import app.moneytap.core.input.QuickEntryParser
import app.moneytap.core.money.AmountInput
import app.moneytap.core.money.RupeeFormat
import app.moneytap.wear.data.WatchRepository
import app.moneytap.wear.data.WatchSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val Red = Nd.Red
val Secondary = Nd.Secondary
private val Tnum = "tnum, lnum"

/** Mono caps label, the small type of the Nothing system. */
@Composable
fun Label(text: String, color: Color = Secondary, size: Float = 11f, modifier: Modifier = Modifier, bold: Boolean = false) =
    Text(text.uppercase(), style = Nd.label(size.sp, bold), color = color, textAlign = TextAlign.Center, modifier = modifier)

/** Red dot plus label, for the few things that need attention. */
@Composable
fun AlertLabel(text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(5.dp).clip(CircleShape).background(Red)); Spacer(Modifier.width(6.dp)); Label(text, Red)
}

private val WearColors = ColorScheme(
    primary = Nd.White, onPrimary = Nd.Black, primaryContainer = Nd.White, onPrimaryContainer = Nd.Black,
    secondary = Nd.Secondary, onSecondary = Nd.Black, secondaryContainer = Nd.SurfaceHigh, onSecondaryContainer = Nd.White,
    tertiary = Nd.Red, onTertiary = Nd.White, tertiaryContainer = Nd.Red, onTertiaryContainer = Nd.White,
    surfaceContainerLow = Nd.Surface, surfaceContainer = Nd.SurfaceHigh, surfaceContainerHigh = Nd.SurfaceHigh,
    onSurface = Nd.White, onSurfaceVariant = Nd.Secondary, outline = Nd.Tertiary, outlineVariant = Nd.Outline,
    background = Nd.Black, onBackground = Nd.White, error = Nd.Red, onError = Nd.White,
)

private val WearType = Typography(defaultFontFamily = Nd.Grotesk)

@Composable
fun MoneyTapWearTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = WearColors, typography = WearType, content = content)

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
    MoneyTapWearTheme {
        AppScaffold(modifier = Modifier.background(Nd.Black).dotGrid(spacing = 12.dp)) {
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
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
                    val budget = s.dailyBudget
                    val frac = if (budget != null && budget > 0) s.todayPaise.toFloat() / budget else 0f
                    DotRing(
                        fraction = frac, size = 132.dp, dots = 40, dotRadius = 1.8.dp, alert = frac >= 0.8f,
                        description = budget?.let { "${(frac * 100).toInt()} percent of daily target" },
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Label("Today")
                        Text(if (s.hideAmounts) dotAmount("₹•••") else dotAmount(watchAmount(s.todayPaise, false)), style = Nd.dot(30.sp), color = Nd.White, maxLines = 1)
                        val over = budget != null && s.todayPaise > budget
                        val sub = when {
                            budget == null -> null
                            s.hideAmounts -> "of daily target"
                            over -> "${RupeeFormat.format(s.todayPaise - budget)} over"
                            else -> "${RupeeFormat.format(budget - s.todayPaise)} left"
                        }
                        if (sub != null) Label(sub, if (over) Red else Secondary, size = 10f)
                    }
                }
            }
            item { PrimaryPill("+ Add expense", onAdd) }
            if (s.summary?.demoMode == true) item { AlertLabel("Demo data") }
            if (s.waitingCount > 0) item { Label("${s.waitingCount} waiting for phone") }
            else if (s.summary == null) item { Text("Open Money Tap on your phone to connect", color = Secondary, fontSize = 12.sp, textAlign = TextAlign.Center) }
            if (s.needsReview > 0) item {
                FilledTonalButton(onClick = onRecent, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { AlertLabel("${s.needsReview} to review") }
                }
            }
            item { SecondaryPill("Say it", onVoice) }
            item { SecondaryPill("Presets", onPresets) }
            item { SecondaryPill("Recent", onRecent) }
            item { Label("This month ${watchAmount(s.monthPaise, s.hideAmounts)}", size = 10f, modifier = Modifier.padding(top = 4.dp)) }
        }
    }
}

/** White pill: the one primary action. */
@Composable
fun PrimaryPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier.fillMaxWidth(), enabled: Boolean = true) {
    val haptic = LocalHapticFeedback.current
    Button(onClick = { haptic.tick(HapticFeedbackType.Confirm); onClick() }, enabled = enabled, modifier = modifier) {
        Text(text.uppercase(), style = Nd.label(12.sp, bold = true), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** Dark pill for everything else. */
@Composable
fun SecondaryPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    val haptic = LocalHapticFeedback.current
    FilledTonalButton(onClick = { haptic.tick(); onClick() }, modifier = modifier) {
        Text(text.uppercase(), style = Nd.label(12.sp, bold = true), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
fun KeypadScreen(draft: Draft, onNext: () -> Unit) {
    var text by remember { mutableStateOf(draft.paise?.let(AmountInput::toEditable) ?: "") }
    val parsed = AmountInput.parse(text) as? AmountInput.Result.Ok
    val haptic = LocalHapticFeedback.current
    ScreenScaffold(timeText = {}) { _ ->
        Column(Modifier.fillMaxSize().padding(top = 14.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
            Text(dotAmount(if (text.isEmpty()) "₹0" else "₹$text"), style = Nd.dot(26.sp),
                color = if (text.isEmpty()) Nd.Tertiary else Nd.White, maxLines = 1)
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "⌫")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { k ->
                        Button(onClick = {
                            haptic.tick(HapticFeedbackType.VirtualKey)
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
                            Text(k, style = Nd.label(16.sp, bold = true), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Button(onClick = { if (parsed != null) { haptic.tick(HapticFeedbackType.Confirm); draft.paise = parsed.paise; onNext() } }, enabled = parsed != null,
                modifier = Modifier.width(96.dp).height(32.dp)) {
                Text("NEXT", style = Nd.label(12.sp, bold = true), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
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
            item { ListHeader { Label("Say an expense") } }
            heard?.let { item { Text("\"$it\"", color = Secondary, fontSize = 13.sp, textAlign = TextAlign.Center) } }
            problem?.let { item { Text(it, color = Red, fontSize = 13.sp, textAlign = TextAlign.Center) } }
            items(draft.candidates) { c ->
                PrimaryPill("Use ${RupeeFormat.format(c)}", { draft.paise = c; onParsed() })
            }
            item { SecondaryPill("Try again", { listen() }) }
            item { SecondaryPill("Use keypad", onKeypad) }
        }
    }
}

@Composable
fun CategoryScreen(draft: Draft, s: WatchSnapshot, onPicked: () -> Unit) {
    val list = rememberScalingLazyListState()
    val cats = s.categories.sortedBy { if (it.id == draft.categoryId) 0 else 1 }
    ScreenScaffold(scrollState = list) { pad ->
        ScalingLazyColumn(state = list, contentPadding = pad) {
            item { ListHeader { Text(dotAmount(draft.paise?.let { RupeeFormat.format(it) } ?: ""), style = Nd.dot(22.sp)) } }
            items(cats) { c ->
                val haptic = LocalHapticFeedback.current
                Button(onClick = { haptic.tick(); draft.categoryId = c.id; onPicked() }, modifier = Modifier.fillMaxWidth(),
                    colors = if (c.id == draft.categoryId) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()) {
                    Text(c.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            item { SecondaryPill("Skip", { draft.categoryId = null; onPicked() }) }
        }
    }
}

@Composable
fun ConfirmScreen(draft: Draft, s: WatchSnapshot, onChangeCategory: () -> Unit, onChangeAmount: () -> Unit, onSave: () -> Unit) {
    val list = rememberScalingLazyListState()
    val cat = s.categories.firstOrNull { it.id == draft.categoryId }
    var saving by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    ScreenScaffold(scrollState = list, edgeButton = {
        EdgeButton(onClick = { if (!saving) { saving = true; haptic.tick(HapticFeedbackType.Confirm); onSave() } }) { Text("SAVE", style = Nd.label(13.sp, bold = true)) }
    }) { pad ->
        ScalingLazyColumn(state = list, contentPadding = pad) {
            item { Label(if (draft.fromVoice) "Is this right?" else "Confirm") }
            item {
                Text(dotAmount(draft.paise?.let { RupeeFormat.format(it) } ?: ""), style = Nd.dot(36.sp), color = Nd.White, maxLines = 1)
            }
            draft.note?.let { item { Text(it, color = Secondary, fontSize = 14.sp, maxLines = 2, textAlign = TextAlign.Center) } }
            item { FilledTonalButton(onClick = { haptic.tick(); onChangeCategory() }, modifier = Modifier.fillMaxWidth()) { Text(cat?.name ?: "Add category", maxLines = 1) } }
            item { SecondaryPill("Change amount", onChangeAmount) }
            item { Label("Cash · saved on watch, sent to phone", size = 9f) }
        }
    }
}

@Composable
fun SavedScreen(s: WatchSnapshot, onDone: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) { haptic.tick(HapticFeedbackType.Confirm); delay(1400); onDone() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DotRing(1f, Modifier.fillMaxSize().padding(4.dp), size = 220.dp, dots = 48, dotRadius = 1.8.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 28.dp)) {
            Text("SAVED", style = Nd.dot(34.sp), color = Nd.White)
            Spacer(Modifier.height(6.dp))
            Label(if (s.summary == null) "Syncs when phone connects" else "Today ${watchAmount(s.todayPaise, s.hideAmounts)}", size = 10f)
        }
    }
}

@Composable
fun PresetsScreen(s: WatchSnapshot, onPick: (app.moneytap.sync.SyncPreset) -> Unit) {
    val list = rememberScalingLazyListState()
    val presets = s.summary?.presets.orEmpty()
    ScreenScaffold(scrollState = list) { pad ->
        ScalingLazyColumn(state = list, contentPadding = pad) {
            item { ListHeader { Label("Presets") } }
            if (presets.isEmpty()) item { Text("Create presets in the phone app: Settings › Quick-add presets", color = Secondary, fontSize = 13.sp, textAlign = TextAlign.Center) }
            items(presets) { p ->
                val haptic = LocalHapticFeedback.current
                Button(onClick = { haptic.tick(); onPick(p) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.filledTonalButtonColors()) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(p.label, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(RupeeFormat.format(p.amountPaise), style = Nd.label(13.sp))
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
            item { ListHeader { Label("Recent") } }
            if (waiting.isNotEmpty()) item { Label("Waiting for phone") }
            items(waiting) { e -> Row2(e.note ?: s.categories.firstOrNull { it.id == e.categoryId }?.name ?: "Expense", watchAmount(e.amountPaise, s.hideAmounts), "Queued") }
            val recent = s.summary?.recent.orEmpty()
            if (recent.isNotEmpty()) item { Label("On phone") }
            items(recent) { r -> Row2(r.title, watchAmount(r.amountPaise, s.hideAmounts), if (r.needsReview) "Review on phone" else null) }
            if (waiting.isEmpty() && recent.isEmpty()) item { Label("Nothing yet") }
        }
    }
}

@Composable
private fun Row2(title: String, amount: String, tag: String?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row {
            Text(title, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
            Text(amount, style = Nd.label(13.sp))
        }
        if (tag != null) Text(tag.uppercase(), style = Nd.label(9.sp), color = if (tag.startsWith("Review")) Red else Secondary)
    }
}
