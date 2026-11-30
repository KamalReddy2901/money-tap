package app.moneytap.wear

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import app.moneytap.core.model.DefaultCategories
import app.moneytap.sync.PhoneSummary
import app.moneytap.sync.SyncCategory
import app.moneytap.sync.SyncPreset
import app.moneytap.wear.data.WatchSnapshot
import app.moneytap.wear.ui.CategoryScreen
import app.moneytap.wear.ui.ConfirmScreen
import app.moneytap.wear.ui.Draft
import app.moneytap.wear.ui.HomeScreen
import app.moneytap.wear.ui.KeypadScreen
import app.moneytap.wear.ui.MoneyTapWearTheme
import app.moneytap.wear.ui.SavedScreen
import org.junit.Assume.assumeTrue
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w225dp-h225dp-round-night-xhdpi")
class WatchScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val snap = WatchSnapshot(
        PhoneSummary(0, 13200, 1258700, 30000, 800000, 1, false, true,
            DefaultCategories.all.map { SyncCategory(it.id, it.name, it.glyph) },
            listOf(SyncPreset("a", "Tea", 2000, "food"), SyncPreset("b", "Auto", 5000, "transport")), emptyList(), emptyList()),
        13200, 1258700, 1, true, false,
    )

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        val out = System.getProperty("screenshots.dir")
        assumeTrue(out != null)
        compose.setContent {
            MoneyTapWearTheme {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.Black)) {
                    AppScaffold { content() }
                }
            }
        }
        compose.waitForIdle()
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        File(out!!).mkdirs()
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun home() = shoot("watch-home") { HomeScreen(snap, {}, {}, {}, {}) }
    @Test fun keypad() = shoot("watch-keypad") { KeypadScreen(Draft().apply { paise = 4000 }) {} }
    @Test fun category() = shoot("watch-category") { CategoryScreen(Draft().apply { paise = 4000; categoryId = "transport" }, snap) {} }
    // Google's smallest round baseline: everything must still fit and stay tappable at 192dp.
    @Test @Config(qualifiers = "w192dp-h192dp-round-night-xhdpi") fun home192() = shoot("watch-home-192") { HomeScreen(snap, {}, {}, {}, {}) }
    @Test @Config(qualifiers = "w192dp-h192dp-round-night-xhdpi") fun keypad192() = shoot("watch-keypad-192") { KeypadScreen(Draft().apply { paise = 4000 }) {} }
    @Test @Config(qualifiers = "w192dp-h192dp-round-night-xhdpi") fun confirm192() = shoot("watch-confirm-192") {
        ConfirmScreen(Draft().apply { paise = 8000; categoryId = "food"; note = "Lunch"; fromVoice = true }, snap, {}, {}) {}
    }
    @Test fun saved() = shoot("watch-saved") { SavedScreen(snap) {} }
    @Test fun confirm() = shoot("watch-confirm") {
        ConfirmScreen(Draft().apply { paise = 8000; categoryId = "food"; note = "Lunch"; fromVoice = true }, snap, {}, {}) {}
    }
}
