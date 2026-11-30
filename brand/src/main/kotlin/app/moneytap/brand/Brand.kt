package app.moneytap.brand

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The shared Nothing OS 5.0 system for Money Tap phone and watch.
 *
 * True black, #1B1B1B surfaces, white text at 100 / 50 / 18%, a 12% white hairline, and one red (#D71921)
 * used 0 to 2 times per screen for destructive, live or needs-attention only. Active states invert
 * (white fill, black content). Geist for text, Geist Mono for numbers, Doto for one hero numeral per screen.
 */
object Nd {
    val Black = Color(0xFF000000)
    val Surface = Color(0xFF1B1B1B)
    val SurfaceHigh = Color(0xFF2A2A2A)
    val Hairline = Color(0x1FFFFFFF)
    val White = Color(0xFFFFFFFF)
    /** Secondary text: white at 50% (5.3:1 on black). */
    val Secondary = Color(0x80FFFFFF)
    /** Disabled and placeholder only, never body text: white at 18%. */
    val Disabled = Color(0x2EFFFFFF)
    /** Unlit dots: white at 14%. */
    val DotOff = Color(0x24FFFFFF)
    /** Nothing red, measured on device. Below 4.5:1 for small text, so pair it with a white label rather than colouring text. */
    val Red = Color(0xFFD71921)

    // Older names kept so call sites read naturally.
    val Tertiary = Secondary
    val Outline = Hairline

    val Sans = FontFamily(
        Font(R.font.geist_regular, FontWeight.Normal),
        Font(R.font.geist_medium, FontWeight.Medium),
        Font(R.font.geist_semibold, FontWeight.SemiBold),
        Font(R.font.geist_semibold, FontWeight.Bold),
    )
    val Mono = FontFamily(
        Font(R.font.geist_mono_regular, FontWeight.Normal),
        Font(R.font.geist_mono_medium, FontWeight.Medium),
        Font(R.font.geist_mono_medium, FontWeight.SemiBold),
    )
    val Doto = FontFamily(Font(R.font.doto_bold, FontWeight.Normal), Font(R.font.doto_bold, FontWeight.Bold))

    /** Dot-matrix hero numeral. One per screen. Pass amounts through [dotAmount]. */
    fun hero(size: TextUnit) = TextStyle(fontFamily = Doto, fontSize = size, letterSpacing = 0.02.em, lineHeight = size * 1.08f)
    /** Uppercase kicker above a title or value: 11 to 12sp, +0.10em. Colour it [Secondary]. Callers uppercase the text. */
    fun kicker(size: TextUnit = 11.sp) = TextStyle(fontFamily = Sans, fontSize = size, fontWeight = FontWeight.Medium, letterSpacing = 0.10.em)
    fun title(size: TextUnit = 16.sp) = TextStyle(fontFamily = Sans, fontSize = size, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em)
    fun body(size: TextUnit = 14.sp, weight: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = Sans, fontSize = size, fontWeight = weight)
    /** Numbers and units. */
    fun value(size: TextUnit = 14.sp, weight: FontWeight = FontWeight.Medium) =
        TextStyle(fontFamily = Mono, fontSize = size, fontWeight = weight, fontFeatureSettings = "tnum")

    /** Motion: 100ms micro, 200ms standard, 300ms screen, one crisp decelerate curve, never bouncy. */
    object Motion {
        val Ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        const val MICRO = 100
        const val STANDARD = 200
        const val SCREEN = 300
        fun <T> micro() = tween<T>(MICRO, easing = Ease)
        fun <T> standard() = tween<T>(STANDARD, easing = Ease)
        fun <T> screen() = tween<T>(SCREEN, easing = Ease)
    }
}

/** Haptics only at meaningful moments. */
object Haptic {
    /** CLICK: confirm, save, expand. */
    fun click(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.Confirm)
    /** TICK: detents, selection changes, toggles. */
    fun tick(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.SegmentTick)
    /** HEAVY_CLICK: destructive actions. */
    fun heavy(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.LongPress)
}

/** Doto has no ₹ glyph, so the symbol is set in Geist at a smaller size and the digits stay dot-matrix. */
fun dotAmount(formatted: String, symbolScale: Float = 0.6f): AnnotatedString = buildAnnotatedString {
    for (ch in formatted) {
        if (ch == '₹') withStyle(SpanStyle(fontFamily = Nd.Sans, fontSize = symbolScale.em, fontWeight = FontWeight.Medium)) { append(ch) }
        else append(ch)
    }
}

/**
 * Glyph-style segmented progress ring. Lit dots white at 100%, unlit at 14%, all the same size.
 * [alert] turns only the leading dot red (nearly at the limit); past 100% every lit dot is red.
 * [flash] lights the full ring briefly and settles back, for completion.
 */
@Composable
fun DotRing(
    fraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    dots: Int = 48,
    dotRadius: Dp = 2.dp,
    alert: Boolean = false,
    description: String? = null,
    flash: Boolean = false,
) {
    val over = fraction > 1f
    val f = fraction.coerceIn(0f, 1f)
    val glow = remember { Animatable(if (flash) 0f else 1f) }
    if (flash) LaunchedEffect(Unit) {
        glow.animateTo(1f, Nd.Motion.standard())
        glow.animateTo(0f, tween(600, delayMillis = 400, easing = Nd.Motion.Ease))
    }
    Canvas(modifier.size(size).let { m -> if (description != null) m.semantics { contentDescription = description } else m }) {
        val r = dotRadius.toPx()
        val radius = this.size.minDimension / 2 - r * 1.5f
        val c = center
        val litCount = if (f <= 0f) 0 else (f * dots).roundToInt().coerceIn(1, dots)
        for (i in 0 until dots) {
            val a = -PI / 2 + 2 * PI * i / dots
            val p = Offset(c.x + (radius * cos(a)).toFloat(), c.y + (radius * sin(a)).toFloat())
            val color = when {
                flash -> Nd.White.copy(alpha = 0.14f + 0.86f * glow.value)
                i >= litCount -> Nd.DotOff
                over -> Nd.Red
                alert && i == litCount - 1 -> Nd.Red
                else -> Nd.White
            }
            drawCircle(color, r, p)
        }
    }
}

/** A row of same-size dots encoding a share or comparison. */
@Composable
fun DotBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 5.dp, gap: Dp = 3.dp, lit: Color = Nd.White) {
    val f = fraction.coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val d = this.size.height
        val step = d + gap.toPx()
        val n = floor((this.size.width + gap.toPx()) / step).toInt().coerceAtLeast(1)
        val litCount = if (f <= 0f) 0 else (f * n).roundToInt().coerceIn(1, n)
        for (i in 0 until n) drawCircle(if (i < litCount) lit else Nd.DotOff, d / 2, Offset(i * step + d / 2, d / 2))
    }
}

/** Breathing dot (about 1.6s) for waiting or syncing. Red only when something is live and needs attention. */
@Composable
fun BreathingDot(modifier: Modifier = Modifier, color: Color = Nd.White, size: Dp = 6.dp) {
    val t = rememberInfiniteTransition(label = "breath")
    val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(800, easing = Nd.Motion.Ease), RepeatMode.Reverse), label = "a")
    Box(modifier.size(size).alpha(a).clip(CircleShape).background(color))
}

/** A static status dot (attention or live). */
@Composable
fun StatusDot(modifier: Modifier = Modifier, color: Color = Nd.Red, size: Dp = 6.dp) =
    Box(modifier.size(size).clip(CircleShape).background(color))

/** Switch: on is a white track with a black knob (inversion); off is a dark track with a 50% knob. TICK on change. */
@Composable
fun DotSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val haptics = LocalHapticFeedback.current
    val x by animateDpAsState(if (checked) 20.dp else 0.dp, Nd.Motion.micro(), label = "knob")
    val track by animateColorAsState(if (checked) Nd.White else Nd.Surface, Nd.Motion.micro(), label = "track")
    val knob by animateColorAsState(if (checked) Nd.Black else Nd.Secondary, Nd.Motion.micro(), label = "knobColor")
    Box(
        modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(RoundedCornerShape(50))
            .background(track)
            .border(1.dp, if (checked) Nd.White else Nd.Hairline, RoundedCornerShape(50))
            .clickable(enabled = enabled, role = Role.Switch, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                Haptic.tick(haptics)
                onCheckedChange(!checked)
            }
            .semantics { stateDescription = if (checked) "On" else "Off" }
            .padding(5.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x).size(18.dp).clip(CircleShape).background(knob))
    }
}
