package app.moneytap.brand

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
 * The shared Nothing-style system for Money Tap phone and watch.
 * Black, white, greys, and one red that only appears when something needs attention.
 */
object Nd {
    val Black = Color(0xFF000000)
    val Surface = Color(0xFF0E0E0E)
    val SurfaceHigh = Color(0xFF1A1A1A)
    val Outline = Color(0xFF232323)
    val White = Color(0xFFFFFFFF)
    val Secondary = Color(0xFFA8A8A8) // 8.7:1 on black
    val Tertiary = Color(0xFF7C7C7C)  // 5.0:1 on black
    val DimDot = Color(0xFF333333)
    val GridDot = Color(0x14FFFFFF)
    /** Nothing crimson, lifted slightly so small text on black still reaches 4.5:1. */
    val Red = Color(0xFFE8222C)

    val Doto = FontFamily(Font(R.font.doto_bold, FontWeight.Normal), Font(R.font.doto_bold, FontWeight.Bold))
    val Mono = FontFamily(Font(R.font.space_mono_regular, FontWeight.Normal), Font(R.font.space_mono_bold, FontWeight.Bold))
    val Grotesk = FontFamily(
        Font(R.font.space_grotesk_regular, FontWeight.Normal),
        Font(R.font.space_grotesk_medium, FontWeight.Medium),
        Font(R.font.space_grotesk_medium, FontWeight.SemiBold),
        Font(R.font.space_grotesk_bold, FontWeight.Bold),
    )

    /** Dot-matrix numbers and short titles. */
    fun dot(size: TextUnit, spacing: TextUnit = 0.04.em) = TextStyle(fontFamily = Doto, fontSize = size, letterSpacing = spacing, lineHeight = size * 1.08f)
    /** Small uppercase labels. Callers pass the text already uppercased. */
    fun label(size: TextUnit = 11.sp, bold: Boolean = false) = TextStyle(
        fontFamily = Mono, fontSize = size, letterSpacing = 0.12.em,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    )
    fun body(size: TextUnit, weight: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = Grotesk, fontSize = size, fontWeight = weight)
}

/**
 * Doto has no ₹ glyph, so the symbol is set in Space Grotesk at a smaller size and the digits stay dot-matrix.
 */
fun dotAmount(formatted: String, symbolScale: Float = 0.6f): AnnotatedString = buildAnnotatedString {
    for (ch in formatted) {
        if (ch == '₹') withStyle(SpanStyle(fontFamily = Nd.Grotesk, fontSize = symbolScale.em, fontWeight = FontWeight.Medium)) { append(ch) }
        else append(ch)
    }
}

/** A faint dot grid behind content, like the back of a Nothing phone. */
fun Modifier.dotGrid(spacing: Dp = 14.dp, radius: Dp = 0.9.dp, color: Color = Nd.GridDot): Modifier = drawBehind {
    val s = spacing.toPx()
    val r = radius.toPx()
    var y = s / 2
    while (y < size.height) {
        var x = s / 2
        while (x < size.width) {
            drawCircle(color, r, Offset(x, y))
            x += s
        }
        y += s
    }
}

/**
 * Glyph-style progress ring made of dots. Lit dots are white; when [alert] is set the leading dot turns red,
 * and when the value runs past 100% every lit dot is red. The description says it in words too.
 */
@Composable
fun DotRing(
    fraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    dots: Int = 36,
    dotRadius: Dp = 2.dp,
    alert: Boolean = false,
    lit: Color = Nd.White,
    description: String? = null,
) {
    val over = fraction > 1f
    val f = fraction.coerceIn(0f, 1f)
    Canvas(modifier.size(size).let { m -> if (description != null) m.semantics { contentDescription = description } else m }) {
        val r = dotRadius.toPx()
        val radius = this.size.minDimension / 2 - r * 1.5f
        val c = center
        val litCount = if (f <= 0f) 0 else (f * dots).roundToInt().coerceIn(1, dots)
        for (i in 0 until dots) {
            val a = -PI / 2 + 2 * PI * i / dots
            val p = Offset(c.x + (radius * cos(a)).toFloat(), c.y + (radius * sin(a)).toFloat())
            val color = when {
                i >= litCount -> Nd.DimDot
                over -> Nd.Red
                alert && i == litCount - 1 -> Nd.Red
                else -> lit
            }
            drawCircle(color, if (i < litCount) r else r * 0.75f, p)
        }
    }
}

/** A horizontal run of dots, for category shares and comparisons. */
@Composable
fun DotBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 5.dp, gap: Dp = 3.dp, lit: Color = Nd.White) {
    val f = fraction.coerceIn(0f, 1f)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val d = this.size.height
        val step = d + gap.toPx()
        val n = floor((this.size.width + gap.toPx()) / step).toInt().coerceAtLeast(1)
        val litCount = if (f <= 0f) 0 else (f * n).roundToInt().coerceIn(1, n)
        for (i in 0 until n) {
            drawCircle(if (i < litCount) lit else Nd.DimDot, d / 2 * if (i < litCount) 1f else 0.7f, Offset(i * step + d / 2, d / 2))
        }
    }
}

/** Pill switch with a sliding dot. Haptic tick on change. */
@Composable
fun DotSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val haptics = LocalHapticFeedback.current
    val x by animateDpAsState(if (checked) 20.dp else 0.dp, tween(160), label = "dot")
    val track by animateColorAsState(if (checked) Nd.White else Nd.SurfaceHigh, tween(160), label = "track")
    val dot by animateColorAsState(if (checked) Nd.Black else Nd.Tertiary, tween(160), label = "dotColor")
    Box(
        modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(RoundedCornerShape(50))
            .background(track)
            .border(1.dp, if (checked) Nd.White else Nd.Outline, RoundedCornerShape(50))
            .clickable(enabled = enabled, role = Role.Switch, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                haptics.tick(if (checked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onCheckedChange(!checked)
            }
            .semantics { stateDescription = if (checked) "On" else "Off" }
            .padding(5.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x).size(16.dp).clip(CircleShape).background(dot))
    }
}

/** Subtle haptics, routed through one place so they stay consistent. */
fun HapticFeedback.tick(type: HapticFeedbackType = HapticFeedbackType.SegmentTick) = performHapticFeedback(type)
