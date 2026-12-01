@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.sportscc.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.sportscc.core.LegStatus
import com.sportscc.core.Tone
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.LocalTextStyle
import com.sportscc.tv.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme

/** Design 1 (docs/designs/design-1): charcoal cards, yellow accent, orange for losing, green for passing bets, light grey for still chasing. */
object Palette {
    val Bg = Color(0xFF26272B)
    val Panel = Color(0xFF34353B)
    val PanelHi = Color(0xFF3E3F46)
    /** Ring and bar tracks, chart backgrounds. */
    val Track = Color(0xFF2C2D32)
    /** Outlines of buttons that aren't focused. */
    val Outline = Color(0xFF5C5E66)
    val Text = Color(0xFFEDEDF0)
    val Muted = Color(0xFFB3B5BD) // light enough to read from the couch on a dark background
    /** Losing, busted, opponent scores and live game clocks. */
    val Live = Color(0xFFF07B3F)
    /** Passing bets: hits, covering, on pace to win. */
    val Win = Color(0xFF4FC48A)
    /** Warnings: errors, "moving", heating up. (Bets still chasing a line use [Chase].) */
    val Warn = Color(0xFFF6C446)
    /** Still chasing a line, or live but not decided. Light grey, so yellow only means focus and the main buttons. */
    val Chase = Color(0xFFDADBE0)
    /** Focus, selection and the main buttons. */
    val Accent = Color(0xFFF6C446)
    /** Text and icons on a yellow, orange or green fill. */
    val OnAccent = Color(0xFF26272B)
}

val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
    Font(R.font.poppins_extrabold, FontWeight.ExtraBold),
    Font(R.font.poppins_extrabold, FontWeight.Black),
)

@Composable
fun SccTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.Accent,
            background = Palette.Bg,
            surface = Palette.Panel,
            onSurface = Palette.Text,
            onBackground = Palette.Text,
        ),
    ) {
        val context = LocalContext.current
        val reduced = remember(context) { Motion.reduced(context) }
        // Text drawn outside a Surface (e.g. the Watch screen's side cards) otherwise defaults to black.
        CompositionLocalProvider(
            LocalReduceMotion provides reduced,
            LocalContentColor provides Palette.Text,
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = Poppins),
            content = content,
        )
    }
}

/**
 * D-pad friendly pill button: an outline at rest, filled with [accent] (dark label) when focused.
 * [selected] draws the outline and label in [accent].
 */
@Composable
fun FocusButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accent: Color = Palette.Accent,
    big: Boolean = false,
    /** Small, single-line button for dense toolbars; it never wraps or squeezes its label. */
    compact: Boolean = false,
    /** Filled even when not focused: the screen's main action (Watch, Send, Update now). */
    filled: Boolean = false,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (filled) accent else Color.Transparent,
            contentColor = if (filled) Palette.OnAccent else if (selected) accent else Palette.Text,
            focusedContainerColor = accent,
            focusedContentColor = Palette.OnAccent,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (filled) Border.None else Border(BorderStroke(2.dp, if (selected) accent else Palette.Outline)),
            focusedBorder = Border.None,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
    ) {
        Text(
            text,
            modifier = Modifier.padding(
                horizontal = if (big) 26.dp else if (compact) 12.dp else 18.dp,
                vertical = if (big) 14.dp else if (compact) 5.dp else 9.dp,
            ),
            fontSize = if (big) 18.sp else if (compact) 12.sp else 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = if (compact) 1 else Int.MAX_VALUE,
            softWrap = !compact,
        )
    }
}

/** Round icon button (outline at rest, yellow when focused), like the design's circle buttons. */
@Composable
fun IconCircleButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 46.dp) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(size).semantics { contentDescription = label },
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = Palette.Text,
            focusedContainerColor = Palette.Accent,
            focusedContentColor = Palette.OnAccent,
        ),
        border = ClickableSurfaceDefaults.border(border = Border(BorderStroke(2.dp, Palette.Outline)), focusedBorder = Border.None),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Image(icon, contentDescription = null, colorFilter = ColorFilter.tint(LocalContentColor.current), modifier = Modifier.size(size * 0.45f))
        }
    }
}

/**
 * A ring gauge: [fraction] of the way round in [color] over a dark track, with [content] in the middle
 * (a number or a check). Used for props, fantasy points and game progress.
 */
@Composable
fun Ring(
    fraction: Float, color: Color, modifier: Modifier = Modifier, size: Dp = 40.dp, stroke: Dp = 5.dp, track: Color = Palette.Track,
    /** How long the ring takes to move to a new value (a prop hitting sweeps a little slower). */
    moveMs: Int = Motion.VALUE_MS,
    content: @Composable () -> Unit = {},
) {
    val reduced = LocalReduceMotion.current
    // A short move to each new value, so updates don't jump. The number inside swaps instantly.
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), Motion.value(reduced, moveMs), label = "ring")
    val tint by animateColorAsState(color, tween(200), label = "ringColor")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val inset = w / 2
            val arc = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
            val tl = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, false, tl, arc, style = Stroke(w))
            if (shown > 0f) drawArc(tint, -90f, 360f * shown, false, tl, arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/**
 * The design's dotted step slider: a dot per step on a line, the line colored up to [filledTo] (0..1).
 * As in the design board, a colored dot is a hollow ring in that color, and a solid dot when [solid] says
 * that step is decided (a parlay leg that hit or lost). An empty grey ring is a step not reached yet.
 */
@Composable
fun StepDots(
    colors: List<Color?>, filledTo: Float, lineColor: Color, modifier: Modifier = Modifier, marker: Float? = null,
    solid: (Int) -> Boolean = { false },
) {
    Box(modifier.fillMaxWidth().height(18.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val y = this.size.height / 2
            val r = 6.dp.toPx()
            val x0 = r
            val x1 = this.size.width - r
            drawLine(Palette.Outline, androidx.compose.ui.geometry.Offset(x0, y), androidx.compose.ui.geometry.Offset(x1, y), 2.dp.toPx())
            drawLine(lineColor, androidx.compose.ui.geometry.Offset(x0, y), androidx.compose.ui.geometry.Offset(x0 + (x1 - x0) * filledTo.coerceIn(0f, 1f), y), 2.dp.toPx())
            val n = colors.size
            colors.forEachIndexed { i, c ->
                val x = if (n == 1) x0 else x0 + (x1 - x0) * i / (n - 1)
                val center = androidx.compose.ui.geometry.Offset(x, y)
                drawCircle(Palette.Panel, r, center)
                when {
                    c == null -> drawCircle(Palette.Outline, r - 1.dp.toPx(), center, style = Stroke(2.dp.toPx()))
                    solid(i) -> drawCircle(c, r, center)
                    else -> drawCircle(c, r - 1.25.dp.toPx(), center, style = Stroke(2.5.dp.toPx()))
                }
            }
            marker?.let { m ->
                drawCircle(lineColor, 9.dp.toPx(), androidx.compose.ui.geometry.Offset(x0 + (x1 - x0) * m.coerceIn(0f, 1f), y))
            }
        }
    }
}

/** Focusable dashboard tile with an accent outline when selected by the remote. */
@Composable
fun TileCard(onClick: () -> Unit, modifier: Modifier = Modifier, highlight: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(20.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Palette.Panel,
            contentColor = Palette.Text,
            focusedContainerColor = Palette.Panel,
            focusedContentColor = Palette.Text,
        ),
        border = ClickableSurfaceDefaults.border(
            border = highlight?.let { Border(BorderStroke(1.5.dp, it)) } ?: Border.None,
            focusedBorder = Border(BorderStroke(3.dp, Palette.Accent)),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f),
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun Pill(text: String, color: Color, filled: Boolean = true) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (filled) color else color.copy(alpha = 0.18f))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (filled) Palette.OnAccent else color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    // Moves to each new value briefly. Drawn rather than resized, so the move doesn't redo the layout every frame.
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), Motion.value(LocalReduceMotion.current), label = "bar")
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Palette.Track)
            .drawBehind { if (shown > 0f) drawRect(color, size = size.copy(width = size.width * shown)) },
    )
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(bottom = 16.dp)) {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Palette.Accent)
        subtitle?.let { Text(it, fontSize = 14.sp, color = Palette.Muted) }
    }
}

/** The palette color for a [Tone]: green passing, orange losing, light grey chasing, grey neutral. */
fun toneColor(t: Tone): Color = when (t) {
    Tone.WIN -> Palette.Win
    Tone.LOSE -> Palette.Live
    Tone.CHASE -> Palette.Chase
    Tone.NEUTRAL -> Palette.Muted
}

/**
 * A number that changes live, in a slot as wide as its widest digits. Poppins has no fixed-width digits
 * (a "1" is about half as wide as a "4"), so without this the text next to a ticking number jumps sideways.
 * The slot only grows when the number gains a digit.
 */
@Composable
fun NumberText(
    text: String,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier,
    color: Color = Palette.Text,
    textAlign: TextAlign = TextAlign.End,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = LocalTextStyle.current.copy(fontSize = fontSize, fontWeight = fontWeight)
    val slot = remember(text.length, text.filter { !it.isDigit() }, fontSize, fontWeight) {
        // Measure the widest digits Poppins has ("4" and "0") in the same pattern.
        listOf('4', '0').maxOf { d ->
            measurer.measure(text.map { if (it.isDigit()) d else it }.joinToString(""), style).size.width
        }
    }
    Text(
        text, modifier.widthIn(min = with(density) { slot.toDp() }), fontSize = fontSize, fontWeight = fontWeight,
        color = color, textAlign = textAlign, maxLines = 1,
    )
}

/**
 * A leg's status as a drawn icon in one stroke weight: check (hit), cross (lost), up arrow (live and
 * winning), down arrow (live and losing), dash (push), empty circle (not started). Status never relies on
 * color alone.
 */
@Composable
fun StatusMark(status: LegStatus, color: Color, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Canvas(modifier.size(size).semantics { contentDescription = statusWord(status) }) {
        val s = this.size.minDimension
        val w = s * 0.14f
        fun p(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(x * s, y * s)
        val stroke = Stroke(w, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        fun line(pts: List<androidx.compose.ui.geometry.Offset>) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(pts[0].x, pts[0].y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(path, color, style = stroke)
        }
        when (status) {
            LegStatus.WON -> line(listOf(p(0.18f, 0.52f), p(0.42f, 0.75f), p(0.84f, 0.28f)))
            LegStatus.LOST -> { line(listOf(p(0.24f, 0.24f), p(0.76f, 0.76f))); line(listOf(p(0.76f, 0.24f), p(0.24f, 0.76f))) }
            LegStatus.LIVE_WINNING -> { line(listOf(p(0.5f, 0.82f), p(0.5f, 0.2f))); line(listOf(p(0.24f, 0.44f), p(0.5f, 0.18f), p(0.76f, 0.44f))) }
            LegStatus.LIVE_LOSING -> { line(listOf(p(0.5f, 0.18f), p(0.5f, 0.8f))); line(listOf(p(0.24f, 0.56f), p(0.5f, 0.82f), p(0.76f, 0.56f))) }
            LegStatus.PUSH -> line(listOf(p(0.24f, 0.5f), p(0.76f, 0.5f)))
            LegStatus.PENDING -> drawCircle(color, s * 0.3f, center, style = Stroke(w))
        }
    }
}

private fun statusWord(s: LegStatus) = when (s) {
    LegStatus.WON -> "Hit"
    LegStatus.LOST -> "Lost"
    LegStatus.LIVE_WINNING -> "Winning"
    LegStatus.LIVE_LOSING -> "Losing"
    LegStatus.PUSH -> "Push"
    LegStatus.PENDING -> "Not started"
}
