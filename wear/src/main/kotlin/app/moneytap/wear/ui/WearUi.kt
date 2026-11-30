package app.moneytap.wear.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.Typography
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import app.moneytap.brand.BreathingDot
import app.moneytap.brand.DotRing
import app.moneytap.brand.Haptic
import app.moneytap.brand.Nd
import app.moneytap.brand.StatusDot
import app.moneytap.brand.dotAmount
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

/** Uppercase kicker: 11sp Geist medium, +0.10em, 50% white. The only uppercase text on the watch. */
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, color: Color = Secondary) =
    Text(text.uppercase(), style = Nd.kicker(11.sp), color = color, textAlign = TextAlign.Center, modifier = modifier)

/** Dim one-line metadata under a hero. */
@Composable
fun Meta(text: String, modifier: Modifier = Modifier) =
    Text(text, style = Nd.body(13.sp), color = Secondary, textAlign = TextAlign.Center, maxLines = 2, modifier = modifier)

/** Red dot with a white label: red stays a signal, the text stays readable. */
@Composable
fun AttentionLine(text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    StatusDot(size = 6.dp); Spacer(Modifier.width(6.dp)); Text(text, style = Nd.body(13.sp, FontWeight.Medium), color = Nd.White)
}

/** Nothing OS 5.0 scheme: black, #1B1B1B containers, inverted (white) primary, red only as error. No tertiary. */
private val WearColors = ColorScheme(
    primary = Nd.White, onPrimary = Nd.Black, primaryContainer = Nd.White, onPrimaryContainer = Nd.Black,
    primaryDim = Nd.White, secondary = Nd.Secondary, secondaryDim = Nd.Secondary, onSecondary = Nd.Black,
    secondaryContainer = Nd.Surface, onSecondaryContainer = Nd.White,
    tertiary = Nd.White, tertiaryDim = Nd.White, onTertiary = Nd.Black, tertiaryContainer = Nd.Surface, onTertiaryContainer = Nd.White,
    surfaceContainerLow = Nd.Surface, surfaceContainer = Nd.Surface, surfaceContainerHigh = Nd.SurfaceHigh,
    onSurface = Nd.White, onSurfaceVariant = Nd.Secondary, outline = Nd.Secondary, outlineVariant = Nd.Hairline,
    background = Nd.Black, onBackground = Nd.White, error = Nd.Red, onError = Nd.White,
)

private val WearType = Typography(defaultFontFamily = Nd.Sans)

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
        AppScaffold(modifier = Modifier.background(Nd.Black)) {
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

/** Full-width list button that morphs at the round edges. Secondary actions are #1B1B1B; [selected] inverts. */
@Composable
fun TransformingLazyColumnItemScope.ListButton(
    text: String, spec: TransformationSpec, onClick: () -> Unit, selected: Boolean = false, trailing: String? = null,
    content: (@Composable () -> Unit)? = null,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
        transformation = SurfaceTransformation(spec),
        colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
    ) {
        if (content != null) content() else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = Nd.body(15.sp, FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (trailing != null) Text(trailing, style = Nd.value(14.sp))
        }
    }
}

@Composable
fun HomeScreen(s: WatchSnapshot, onAdd: () -> Unit, onVoice: () -> Unit, onPresets: () -> Unit, onRecent: () -> Unit) {
    val list = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val haptic = LocalHapticFeedback.current
    val budget = s.dailyBudget
    val frac = if (budget != null && budget > 0) s.todayPaise.toFloat() / budget else 0f
    Box(Modifier.fillMaxSize()) {
        // The bezel is the Glyph ring: today's spend against the daily target, 48 dots.
        DotRing(
            fraction = frac, modifier = Modifier.fillMaxSize().padding(2.dp), size = 240.dp, dots = 48, dotRadius = 1.6.dp, alert = frac >= 0.8f,
            description = budget?.let { "${(frac * 100).toInt()} percent of daily target" },
        )
        // Wear's EdgeButton only appears once a long list is scrolled to the end, so the primary action
        // here is the first inverted button instead, visible the moment the app opens.
        ScreenScaffold(scrollState = list) { pad ->
            TransformingLazyColumn(state = list, contentPadding = pad, modifier = Modifier.fillMaxSize()) {
                item {
                    Column(Modifier.fillMaxWidth().transformedHeight(this, spec).padding(bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Kicker("Today")
                        Text(dotAmount(watchAmount(s.todayPaise, s.hideAmounts)), style = Nd.hero(34.sp), color = Nd.White, maxLines = 1)
                        val over = budget != null && s.todayPaise > budget
                        val sub = when {
                            budget == null -> "Month ${watchAmount(s.monthPaise, s.hideAmounts)}"
                            s.hideAmounts -> "of daily target"
                            over -> "${RupeeFormat.format(s.todayPaise - budget)} over"
                            else -> "${RupeeFormat.format(budget - s.todayPaise)} left"
                        }
                        Meta(sub)
                    }
                }
                item { ListButton("+  Add expense", spec, { Haptic.click(haptic); onAdd() }, selected = true) }
                if (s.summary?.demoMode == true) item { Kicker("Demo data", Modifier.transformedHeight(this, spec)) }
                if (s.waitingCount > 0) item {
                    Row(Modifier.transformedHeight(this, spec), verticalAlignment = Alignment.CenterVertically) {
                        BreathingDot(); Spacer(Modifier.width(6.dp)); Meta("${s.waitingCount} waiting for phone")
                    }
                } else if (s.summary == null) item { Meta("Open Money Tap on your phone to connect", Modifier.transformedHeight(this, spec)) }
                if (s.needsReview > 0) item {
                    ListButton("", spec, onRecent) { AttentionLine("${s.needsReview} to review on phone") }
                }
                item { ListButton("Say it", spec, onVoice) }
                item { ListButton("Presets", spec, onPresets) }
                item { ListButton("Recent", spec, onRecent) }
                if (budget != null) item { Meta("This month ${watchAmount(s.monthPaise, s.hideAmounts)}", Modifier.transformedHeight(this, spec).padding(top = 4.dp)) }
            }
        }
    }
}

@Composable
fun KeypadScreen(draft: Draft, onNext: () -> Unit) {
    var text by remember { mutableStateOf(draft.paise?.let(AmountInput::toEditable) ?: "") }
    val parsed = AmountInput.parse(text) as? AmountInput.Result.Ok
    val haptic = LocalHapticFeedback.current
    val scroll = rememberScrollState()
    ScreenScaffold(scrollState = scroll, timeText = {}) { _ ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(top = 10.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Amount and Next share the top row so the primary action never scrolls away.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (text.isEmpty()) "₹0" else "₹$text", style = Nd.value(22.sp), color = if (text.isEmpty()) Nd.Secondary else Nd.White, maxLines = 1)
                Button(
                    onClick = { if (parsed != null) { Haptic.click(haptic); draft.paise = parsed.paise; onNext() } }, enabled = parsed != null,
                    modifier = Modifier.height(36.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp),
                ) { Text("Next", style = Nd.title(14.sp)) }
            }
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "⌫")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { k ->
                        Button(onClick = {
                            text = when (k) {
                                "⌫" -> text.dropLast(1)
                                "." -> if (text.contains('.')) text else (if (text.isEmpty()) "0." else "$text.")
                                else -> {
                                    val next = if (text == "0") k else text + k
                                    val decimals = next.substringAfter('.', "")
                                    if (next.length > 9 || decimals.length > 2) text else next
                                }
                            }
                        }, modifier = Modifier.width(52.dp).height(34.dp), colors = ButtonDefaults.filledTonalButtonColors()) {
                            Text(k, style = Nd.value(17.sp), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                    }
                }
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
    val list = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(scrollState = list) { pad ->
        TransformingLazyColumn(state = list, contentPadding = pad) {
            item { ListHeader(Modifier.transformedHeight(this, spec)) { Kicker("Say an expense") } }
            heard?.let { item { Meta("\"$it\"", Modifier.transformedHeight(this, spec)) } }
            problem?.let { item { Text(it, style = Nd.body(13.sp), color = Nd.White, textAlign = TextAlign.Center, modifier = Modifier.transformedHeight(this, spec)) } }
            items(draft.candidates) { c -> ListButton("Use ${RupeeFormat.format(c)}", spec, { draft.paise = c; onParsed() }, selected = true) }
            item { ListButton("Try again", spec, { listen() }) }
            item { ListButton("Use keypad", spec, onKeypad) }
        }
    }
}

@Composable
fun CategoryScreen(draft: Draft, s: WatchSnapshot, onPicked: () -> Unit) {
    val list = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val haptic = LocalHapticFeedback.current
    val cats = s.categories.sortedBy { if (it.id == draft.categoryId) 0 else 1 }
    ScreenScaffold(scrollState = list) { pad ->
        TransformingLazyColumn(state = list, contentPadding = pad) {
            item {
                Column(Modifier.fillMaxWidth().transformedHeight(this, spec), horizontalAlignment = Alignment.CenterHorizontally) {
                    Kicker("Category")
                    Text(draft.paise?.let { RupeeFormat.format(it) } ?: "", style = Nd.value(18.sp), color = Nd.White)
                }
            }
            items(cats) { c -> ListButton(c.name, spec, { Haptic.tick(haptic); draft.categoryId = c.id; onPicked() }, selected = c.id == draft.categoryId) }
            item { ListButton("Skip", spec, { draft.categoryId = null; onPicked() }) }
        }
    }
}

@Composable
fun ConfirmScreen(draft: Draft, s: WatchSnapshot, onChangeCategory: () -> Unit, onChangeAmount: () -> Unit, onSave: () -> Unit) {
    val list = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val cat = s.categories.firstOrNull { it.id == draft.categoryId }
    var saving by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    ScreenScaffold(scrollState = list) { pad ->
        TransformingLazyColumn(state = list, contentPadding = pad) {
            item {
                Column(Modifier.fillMaxWidth().transformedHeight(this, spec), horizontalAlignment = Alignment.CenterHorizontally) {
                    Kicker(if (draft.fromVoice) "Is this right?" else "Confirm")
                    Text(dotAmount(draft.paise?.let { RupeeFormat.format(it) } ?: ""), style = Nd.hero(38.sp), color = Nd.White, maxLines = 1)
                    draft.note?.let { Meta(it) }
                }
            }
            item { ListButton("Save", spec, { if (!saving) { saving = true; Haptic.click(haptic); onSave() } }, selected = true) }
            item { ListButton(cat?.name ?: "Add category", spec, onChangeCategory) }
            item { ListButton("Change amount", spec, onChangeAmount) }
            item { Meta("Cash · saved on watch, sent to phone", Modifier.transformedHeight(this, spec)) }
        }
    }
}

/** Completion: the full ring flashes and settles, with one CLICK. */
@Composable
fun SavedScreen(s: WatchSnapshot, onDone: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) { Haptic.click(haptic); delay(1400); onDone() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DotRing(1f, Modifier.fillMaxSize().padding(2.dp), size = 240.dp, dots = 48, dotRadius = 1.6.dp, flash = true)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 28.dp)) {
            Kicker("Saved")
            Text(dotAmount(watchAmount(s.todayPaise, s.hideAmounts)), style = Nd.hero(30.sp), color = Nd.White, maxLines = 1)
            Meta(if (s.summary == null) "Syncs when your phone connects" else "Today")
        }
    }
}

@Composable
fun PresetsScreen(s: WatchSnapshot, onPick: (app.moneytap.sync.SyncPreset) -> Unit) {
    val list = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val presets = s.summary?.presets.orEmpty()
    ScreenScaffold(scrollState = list) { pad ->
        TransformingLazyColumn(state = list, contentPadding = pad) {
            item { ListHeader(Modifier.transformedHeight(this, spec)) { Kicker("Presets") } }
            if (presets.isEmpty()) item { Meta("Create presets in the phone app: Settings › Quick-add presets", Modifier.transformedHeight(this, spec)) }
            items(presets) { p -> ListButton(p.label, spec, { onPick(p) }, trailing = RupeeFormat.format(p.amountPaise)) }
        }
    }
}

@Composable
fun RecentScreen(repo: WatchRepository, s: WatchSnapshot) {
    val list = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val local by repo.observeRecent().collectAsState(initial = emptyList())
    val waiting = local.filter { it.state != "SYNCED" }
    val recent = s.summary?.recent.orEmpty()
    ScreenScaffold(scrollState = list) { pad ->
        TransformingLazyColumn(state = list, contentPadding = pad) {
            item { ListHeader(Modifier.transformedHeight(this, spec)) { Kicker("Recent") } }
            if (waiting.isNotEmpty()) item {
                Row(Modifier.transformedHeight(this, spec), verticalAlignment = Alignment.CenterVertically) { BreathingDot(); Spacer(Modifier.width(6.dp)); Meta("Waiting for phone") }
            }
            items(waiting) { e ->
                Row2(e.note ?: s.categories.firstOrNull { it.id == e.categoryId }?.name ?: "Expense", watchAmount(e.amountPaise, s.hideAmounts), "Queued", false, Modifier.transformedHeight(this, spec))
            }
            if (recent.isNotEmpty()) item { Kicker("On phone", Modifier.transformedHeight(this, spec).padding(top = 6.dp)) }
            items(recent) { r -> Row2(r.title, watchAmount(r.amountPaise, s.hideAmounts), if (r.needsReview) "Review on phone" else null, r.needsReview, Modifier.transformedHeight(this, spec)) }
            if (waiting.isEmpty() && recent.isEmpty()) item { Meta("Nothing yet", Modifier.transformedHeight(this, spec)) }
        }
    }
}

@Composable
private fun Row2(title: String, amount: String, tag: String?, attention: Boolean, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Nd.body(14.sp), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(amount, style = Nd.value(14.sp))
        }
        if (tag != null) Row(verticalAlignment = Alignment.CenterVertically) {
            if (attention) { StatusDot(size = 5.dp); Spacer(Modifier.width(5.dp)) }
            Text(tag, style = Nd.body(12.sp), color = if (attention) Nd.White else Secondary)
        }
    }
}
