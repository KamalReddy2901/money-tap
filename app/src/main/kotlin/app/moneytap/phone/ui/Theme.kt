package app.moneytap.phone.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.moneytap.brand.Nd

/**
 * Money Tap palette, Nothing OS 5.0: true black, #1B1B1B surfaces, white at 100/50% for text, a 12% hairline.
 * `mint` is the inverted active/primary colour (white, with black content). Red is a rare signal.
 */
@Immutable
data class MtColors(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val outline: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    /** Primary/active colour (white). Kept under its old name so screens didn't need rewiring. */
    val mint: Color,
    val onMint: Color,
    /** Warnings use the same red as errors: one attention colour. */
    val amber: Color,
    val red: Color,
)

val DarkMt = MtColors(
    background = Nd.Black,
    surface = Nd.Surface,
    surfaceHigh = Nd.SurfaceHigh,
    outline = Nd.Hairline,
    text = Nd.White,
    textSecondary = Nd.Secondary,
    textTertiary = Nd.Secondary,
    mint = Nd.White,
    onMint = Nd.Black,
    amber = Nd.Red,
    red = Nd.Red,
)

val LocalMt = staticCompositionLocalOf { DarkMt }

object Mt {
    val colors: MtColors @Composable get() = LocalMt.current
}

/** The one dot-matrix hero numeral per screen. Use through [BigAmount] so ₹ renders. */
val AmountHero = Nd.hero(54.sp)
/** Secondary large figures: Geist Mono. */
val AmountLarge = Nd.value(28.sp)
val AmountRow = Nd.value(15.sp)
/** Uppercase kicker. */
val Eyebrow = Nd.kicker(11.sp)

private val NdTypography = Typography().let { t ->
    fun TextStyle.g() = copy(fontFamily = Nd.Sans)
    Typography(
        displayLarge = t.displayLarge.g(), displayMedium = t.displayMedium.g(), displaySmall = t.displaySmall.g(),
        headlineLarge = t.headlineLarge.g(), headlineMedium = t.headlineMedium.g(), headlineSmall = t.headlineSmall.g(),
        titleLarge = t.titleLarge.g().copy(fontWeight = FontWeight.SemiBold), titleMedium = t.titleMedium.g().copy(fontWeight = FontWeight.Medium), titleSmall = t.titleSmall.g(),
        bodyLarge = t.bodyLarge.g(), bodyMedium = t.bodyMedium.g(), bodySmall = t.bodySmall.g(),
        labelLarge = t.labelLarge.g().copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        labelMedium = t.labelMedium.g(), labelSmall = t.labelSmall.g(),
    )
}

/** Always dark: Nothing OS is black-first, and it saves power on OLED. */
@Composable
fun MoneyTapTheme(content: @Composable () -> Unit) {
    val mt = DarkMt
    val scheme = darkColorScheme(
        primary = mt.mint, onPrimary = mt.onMint, background = mt.background, onBackground = mt.text,
        surface = mt.surface, onSurface = mt.text, surfaceVariant = mt.surfaceHigh, onSurfaceVariant = mt.textSecondary,
        surfaceContainer = mt.surface, surfaceContainerHigh = mt.surfaceHigh, surfaceContainerHighest = mt.surfaceHigh,
        surfaceContainerLow = mt.surface, surfaceContainerLowest = mt.background, outline = mt.outline, outlineVariant = mt.outline,
        error = mt.red, onError = Nd.White, secondaryContainer = mt.surfaceHigh, onSecondaryContainer = mt.text,
        secondary = mt.textSecondary, onSecondary = mt.background, tertiary = mt.text, surfaceTint = Color.Transparent,
    )
    CompositionLocalProvider(LocalMt provides mt) {
        MaterialTheme(colorScheme = scheme, typography = NdTypography, content = content)
    }
}
