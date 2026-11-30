package app.moneytap.phone

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import app.moneytap.phone.ui.AppViewModel
import app.moneytap.phone.ui.DemoBanner
import app.moneytap.phone.ui.HistoryScreen
import app.moneytap.phone.ui.HomeScreen
import app.moneytap.phone.ui.InsightsScreen
import app.moneytap.phone.ui.MoneyTapTheme
import app.moneytap.phone.ui.Mt
import app.moneytap.phone.ui.ReviewScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders key screens with demo data to PNGs for docs and review. Off by default;
 * run with: ./gradlew :app:testDebugUnitTest --tests '*ScreenshotTest*' -Pscreenshots
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = MoneyTapApp::class, sdk = [35], qualifiers = "w400dp-h860dp-night-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable (AppViewModel) -> Unit) {
        val out = System.getProperty("screenshots.dir")
        assumeTrue(out != null)
        val app = ApplicationProvider.getApplicationContext<MoneyTapApp>()
        app.container.settings.update { it.copy(demoMode = true, onboardingDone = true, dailyTargetPaise = 30000, monthlyBudgetPaise = 800000) }
        runBlocking { app.container.demo.ensureSeeded() }
        val vm = AppViewModel(app)
        compose.setContent {
            MoneyTapTheme {
                Column(Modifier.fillMaxSize().background(Mt.colors.background)) {
                    DemoBanner()
                    content(vm)
                }
            }
        }
        compose.waitUntil(5000) { vm.transactions.value.isNotEmpty() }
        compose.waitForIdle()
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        File(out!!).mkdirs()
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun home() = shoot("phone-home") { vm -> HomeScreen(vm, {}, {}, {}, {}, {}) }
    @Test fun history() = shoot("phone-history") { vm -> HistoryScreen(vm) {} }
    @Test fun insights() = shoot("phone-insights") { vm -> InsightsScreen(vm) }
    @Test fun add() = shoot("phone-add") { vm -> app.moneytap.phone.ui.EditScreen(vm, null) {} }
    @Test fun settings() = shoot("phone-settings") { vm -> app.moneytap.phone.ui.SettingsScreen(vm) {} }
    @Test fun review() = shoot("phone-review") { vm -> ReviewScreen(vm, {}, {}) }
}
