package app.moneytap.phone.ui

import app.moneytap.brand.Nd
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity

sealed interface Dest {
    data object Home : Dest
    data object History : Dest
    data object Insights : Dest
    data object Settings : Dest
    data class Edit(val id: String?) : Dest
    data object Review : Dest
    data object Budgets : Dest
    data object Categories : Dest
    data object Presets : Dest
    data object Merchants : Dest
    data object Detection : Dest
    data object Onboarding : Dest
}

class MainActivity : FragmentActivity() {
    private val vm: AppViewModel by viewModels()
    private var unlocked by mutableStateOf(false)
    private var pausedAt = 0L
    private var pendingDest by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDest = intent.getStringExtra(EXTRA_DEST)
        setContent {
            MoneyTapTheme {
                val s by vm.settings.collectAsState()
                if (s.appLock) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                if (s.appLock && !unlocked) LockScreen { authenticate() } else App(vm, pendingDest) { pendingDest = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingDest = intent.getStringExtra(EXTRA_DEST)
    }

    override fun onResume() {
        super.onResume()
        // Re-lock after a minute in the background.
        if (pausedAt != 0L && SystemClock.elapsedRealtime() - pausedAt > 60_000) unlocked = false
        if (vm.settings.value.appLock && !unlocked) authenticate()
    }

    override fun onPause() {
        super.onPause()
        pausedAt = SystemClock.elapsedRealtime()
    }

    private fun authenticate() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            unlocked = true // No screen lock set up on the phone; nothing to check against.
            return
        }
        val prompt = BiometricPrompt(this, mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlocked = true }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Money Tap").setAllowedAuthenticators(authenticators).build(),
        )
    }

    companion object {
        const val EXTRA_DEST = "dest"
        const val DEST_REVIEW = "review"
        const val DEST_HOME = "home"
        const val DEST_ADD = "add"
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    val c = Mt.colors
    Box(Modifier.fillMaxSize().background(c.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SectionLabel("Money Tap")
            Text("LOCKED", style = Nd.hero(40.sp), color = c.text, modifier = Modifier.padding(top = 6.dp))
            PillButton("Unlock", onUnlock, modifier = Modifier.padding(top = 24.dp))
        }
    }
}

@Composable
private fun App(vm: AppViewModel, pendingDest: String?, consumeDest: () -> Unit) {
    val c = Mt.colors
    val s by vm.settings.collectAsState()
    val stack = remember { mutableStateListOf<Dest>(Dest.Home) }
    val current = stack.last()
    fun go(d: Dest) { stack.add(d) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun tab(d: Dest) { stack.clear(); stack.add(d) }

    LaunchedEffect(s.onboardingDone) { if (!s.onboardingDone && current != Dest.Onboarding) tab(Dest.Onboarding) }
    LaunchedEffect(pendingDest) {
        when (pendingDest) {
            MainActivity.DEST_REVIEW -> { tab(Dest.Home); go(Dest.Review) }
            MainActivity.DEST_ADD -> { tab(Dest.Home); go(Dest.Edit(null)) }
            MainActivity.DEST_HOME -> tab(Dest.Home)
        }
        if (pendingDest != null) consumeDest()
    }
    BackHandler(enabled = stack.size > 1) { back() }

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.messages.collect { m ->
            val r = snackbar.showSnackbar(m.text, actionLabel = if (m.undoDeleteId != null) "Undo" else null, withDismissAction = m.undoDeleteId == null)
            if (r == SnackbarResult.ActionPerformed && m.undoDeleteId != null) vm.undoDelete(m.undoDeleteId)
        }
    }

    val isTab = current in listOf(Dest.Home, Dest.History, Dest.Insights, Dest.Settings)
    Scaffold(
        containerColor = c.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (isTab) DotTabBar(current, onSelect = { tab(it) })
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding()).background(c.background)) {
            Box(Modifier.statusBarsPadding())
            if (s.demoMode) DemoBanner()
            Box(Modifier.weight(1f)) {
                when (val d = current) {
                    Dest.Home -> HomeScreen(vm, onAdd = { go(Dest.Edit(null)) }, onOpen = { go(Dest.Edit(it)) }, onReview = { go(Dest.Review) },
                        onBudgets = { go(Dest.Budgets) }, onHistory = { tab(Dest.History) })
                    Dest.History -> HistoryScreen(vm, onOpen = { go(Dest.Edit(it)) })
                    Dest.Insights -> InsightsScreen(vm)
                    Dest.Settings -> SettingsScreen(vm, go = { go(it) })
                    is Dest.Edit -> EditScreen(vm, d.id, onDone = { back() })
                    Dest.Review -> ReviewScreen(vm, onBack = { back() }, onOpen = { go(Dest.Edit(it)) })
                    Dest.Budgets -> BudgetsScreen(vm, onBack = { back() })
                    Dest.Categories -> CategoriesScreen(vm, onBack = { back() })
                    Dest.Presets -> PresetsScreen(vm, onBack = { back() })
                    Dest.Merchants -> MerchantsScreen(vm, onBack = { back() })
                    Dest.Detection -> DetectionScreen(vm, onBack = { back() })
                    Dest.Onboarding -> OnboardingScreen(vm, onDone = { tab(Dest.Home) })
                }
            }
        }
    }
}

/** Bottom tabs: the active one is inverted (white pill, black label). No haptic: navigation isn't a meaningful moment. */
@Composable
private fun DotTabBar(current: Dest, onSelect: (Dest) -> Unit) {
    val c = Mt.colors
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().background(c.background).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
    ) {
        listOf(Dest.Home to "Home", Dest.History to "History", Dest.Insights to "Insights", Dest.Settings to "Settings").forEach { (d, label) ->
            val on = current == d
            val bg by androidx.compose.animation.animateColorAsState(if (on) c.text else androidx.compose.ui.graphics.Color.Transparent, Nd.Motion.standard(), label = "tab")
            val fg by androidx.compose.animation.animateColorAsState(if (on) c.background else c.textSecondary, Nd.Motion.standard(), label = "tabText")
            Box(
                Modifier.weight(1f).height(48.dp).clip(CircleShape).background(bg)
                    .clickable(role = androidx.compose.ui.semantics.Role.Tab) { if (!on) onSelect(d) }
                    .semantics { selected = on },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = Nd.body(13.sp, androidx.compose.ui.text.font.FontWeight.Medium), color = fg)
            }
        }
    }
}
