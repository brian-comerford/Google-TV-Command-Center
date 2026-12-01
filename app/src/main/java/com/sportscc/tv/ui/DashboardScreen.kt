@file:OptIn(ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)

package com.sportscc.tv.ui

import com.sportscc.core.ReleaseInfo
import com.sportscc.core.Clock
import com.sportscc.core.look
import com.sportscc.core.tone
import com.sportscc.core.Tone
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.delay
import com.sportscc.tv.UpdateState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.sportscc.core.moved
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.sportscc.core.Alert
import com.sportscc.core.League
import com.sportscc.core.BetCard
import com.sportscc.core.Card
import com.sportscc.core.Competitor
import com.sportscc.core.Dashboard
import com.sportscc.core.Game
import com.sportscc.core.GameState
import com.sportscc.core.LegState
import com.sportscc.core.LegStatus
import com.sportscc.core.ParlayCard
import com.sportscc.core.ParlayStatus
import com.sportscc.core.PlayerCard
import com.sportscc.core.decided
import com.sportscc.core.Prop
import com.sportscc.core.Pace
import com.sportscc.core.PropProgress
import com.sportscc.core.SportKind
import com.sportscc.core.StatFormat
import com.sportscc.core.TeamCard
import java.text.DateFormat
import java.util.Date

@Composable
fun DashboardScreen(
    dashboard: Dashboard?,
    /** Already in on-screen order (see orderCards). */
    cards: List<Card>,
    feed: List<Alert>,
    banner: Alert?,
    liveFirst: Boolean,
    /** 1 or 2 card columns (Settings). Fixed, so it doesn't depend on the TV's screen density. */
    columns: Int,
    /** Card to focus when the screen opens (the one you last selected), else the first. */
    focusKey: String?,
    /** Card being moved with the arrows, or null. */
    movingKey: String?,
    onAdd: () -> Unit,
    onWatch: () -> Unit,
    onPhone: () -> Unit,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
    onCardClick: (Card) -> Unit,
    onMoveDone: (List<String>) -> Unit,
    onMoveCancel: () -> Unit,
    /** A newer version of the app, if one was found (and not put off with Later). */
    update: ReleaseInfo? = null,
    updateState: UpdateState = UpdateState.Idle,
    onUpdate: () -> Unit = {},
    onUpdateLater: () -> Unit = {},
) {
    val addFocus = remember { FocusRequester() }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    fun requester(key: String) = requesters.getOrPut(key) { FocusRequester() }
    var initialFocusDone by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()

    // While moving, the grid shows this working order; it's saved on OK and dropped on Back.
    var moveOrder by remember(movingKey) { mutableStateOf(movingKey?.let { cards.map { c -> c.watch.key } }) }
    val byKey = cards.associateBy { it.watch.key }
    val shown = moveOrder?.mapNotNull { byKey[it] } ?: cards
    val movingName = movingKey?.let { byKey[it]?.watch?.displayName }

    BackHandler(enabled = movingKey != null) { onMoveCancel() }

    Box(Modifier.fillMaxSize().background(Palette.Bg)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 20.dp)) {
            // ---- top bar ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("SPORTS COMMAND CENTER", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.Accent, letterSpacing = 2.sp)
                    if (movingName != null) MoveHint(movingName, liveFirst) else StatusLine(dashboard)
                }
                FocusButton("▶  Watch", onWatch, Modifier.padding(start = 8.dp), filled = true)
                IconCircleButton(Icons.Default.Add, "Add", onAdd, Modifier.focusRequester(addFocus).padding(start = 10.dp))
                IconCircleButton(Icons.Default.Phone, "Phone", onPhone, Modifier.padding(start = 10.dp))
                IconCircleButton(Icons.Default.Refresh, "Refresh", onRefresh, Modifier.padding(start = 10.dp))
                IconCircleButton(Icons.Default.Settings, "Settings", onSettings, Modifier.padding(start = 10.dp))
            }
            if (update != null) UpdateBanner(update, updateState, onUpdate, onUpdateLater)
            Spacer(Modifier.height(14.dp))

            Row(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onPreviewKeyEvent { e ->
                            val key = movingKey ?: return@onPreviewKeyEvent false
                            val order = moveOrder ?: return@onPreviewKeyEvent false
                            val columns = (gridState.layoutInfo.visibleItemsInfo.maxOfOrNull { it.column } ?: 0) + 1
                            val delta = when (e.key) {
                                Key.DirectionLeft -> -1
                                Key.DirectionRight -> 1
                                Key.DirectionUp -> -columns
                                Key.DirectionDown -> columns
                                else -> null
                            }
                            when {
                                delta != null -> {
                                    if (e.type == KeyEventType.KeyDown) {
                                        val next = order.moved(order.indexOf(key), delta)
                                        moveOrder = next
                                        scope.launch { gridState.revealItem(next.indexOf(key)) }
                                    }
                                    true
                                }
                                e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter -> {
                                    if (e.type == KeyEventType.KeyUp) onMoveDone(order)
                                    true
                                }
                                else -> false
                            }
                        },
                ) {
                    when {
                        dashboard == null -> Text("Loading scores…", color = Palette.Muted, fontSize = 18.sp)
                        shown.isEmpty() -> EmptyState()
                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(columns.coerceIn(1, 2)),
                            state = gridState,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(6.dp),
                        ) {
                            items(shown, key = { it.watch.key }) { card ->
                                val mod = Modifier.focusRequester(requester(card.watch.key))
                                val moving = card.watch.key == movingKey
                                when (card) {
                                    is TeamCard -> TeamCardView(card, mod, moving) { onCardClick(card) }
                                    is PlayerCard -> PlayerCardView(card, mod, moving) { onCardClick(card) }
                                    is ParlayCard -> ParlayCardView(card, mod, moving) { onCardClick(card) }
                                    is BetCard -> BetCardView(card, mod, moving) { onCardClick(card) }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.width(18.dp))
                FeedPanel(feed, Modifier.width(280.dp).fillMaxHeight())
            }
        }

        AlertBanner(banner, Modifier.align(Alignment.TopCenter).padding(top = 18.dp))
    }

    LaunchedEffect(dashboard != null, shown.isEmpty()) {
        if (initialFocusDone || dashboard == null) return@LaunchedEffect
        if (shown.isEmpty()) {
            initialFocusDone = addFocus.requestFocusWhenReady()
            return@LaunchedEffect
        }
        val target = (movingKey ?: focusKey)?.takeIf { k -> shown.any { it.watch.key == k } } ?: shown.first().watch.key
        gridState.revealItem(shown.indexOfFirst { it.watch.key == target })
        initialFocusDone = requester(target).requestFocusWhenReady()
    }
}

/** Scrolls just enough to bring [index] into view; no-op when it's already fully visible. */
private suspend fun LazyGridState.revealItem(index: Int) {
    if (index < 0) return
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.index == index }
    val fullyVisible = item != null && item.offset.y >= info.viewportStartOffset &&
        item.offset.y + item.size.height <= info.viewportEndOffset
    if (!fullyVisible) animateScrollToItem(index)
}

@Composable
private fun MoveHint(name: String, liveFirst: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Pill("MOVING", Palette.Warn)
        Spacer(Modifier.width(8.dp))
        Text(
            "$name · arrows to move · OK to place · Back to cancel" +
                if (liveFirst) " · Live games first is on, so live games stay on top" else "",
            fontSize = 12.sp, color = Palette.Warn, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatusLine(d: Dashboard?) {
    if (d == null) return
    val time = DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(d.updatedAt))
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (d.anyLive) {
            Pill("LIVE", Palette.Live)
            Spacer(Modifier.width(8.dp))
        }
        Text("Updated $time", fontSize = 12.sp, color = Palette.Muted)
        if (d.errors.isNotEmpty()) {
            Text("  ·  ${d.errors.first()}", fontSize = 12.sp, color = Palette.Warn, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptyState() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Your command center is empty", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
        Spacer(Modifier.height(8.dp))
        Text(
            "Press  + Add  to follow teams and players, or  Phone  to type them in on your phone.",
            fontSize = 16.sp, color = Palette.Muted,
        )
    }
}

// ---------------- cards ----------------

@Composable
private fun TeamCardView(card: TeamCard, modifier: Modifier, moving: Boolean, onClick: () -> Unit) {
    val g = card.game
    TileCard(onClick, modifier.fillMaxWidth(), highlight = cardHighlight(g, moving)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(card.watch.league.label, Palette.Accent, filled = false)
            Spacer(Modifier.weight(1f))
            g?.let { StatusPill(it) }
        }
        Spacer(Modifier.height(10.dp))
        if (g == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Logo(card.watch.logo, 36)
                Spacer(Modifier.width(10.dp))
                Text(card.watch.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text("No game on today's slate", fontSize = 13.sp, color = Palette.Muted)
            return@TileCard
        }
        CompetitorRow(g, g.away, watched = g.away.teamId == card.watch.teamId)
        Spacer(Modifier.height(4.dp))
        CompetitorRow(g, g.home, watched = g.home.teamId == card.watch.teamId)
        val ball = listOf(g.home, g.away).firstOrNull { it.teamId == g.possessionTeamId }
        val yards = g.yardsToGoal
        if (g.state == GameState.IN && g.league.kind == SportKind.FOOTBALL && ball != null && yards != null) {
            Spacer(Modifier.height(10.dp))
            // Own goal line on the left, the end zone on the right, the ball where it is.
            val at = ((100 - yards) / 100f).coerceIn(0f, 1f)
            StepDots(colors = listOf(Palette.Accent, Palette.Accent, null, null), filledTo = at, lineColor = Palette.Accent, marker = at)
            Row(Modifier.fillMaxWidth()) {
                Text("${ball.abbreviation} goal", fontSize = 10.sp, color = Palette.Muted, modifier = Modifier.weight(1f))
                Text(if (g.redZone || yards <= 20) "Red zone · $yards to go" else "$yards yds to go", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (g.redZone || yards <= 20) Palette.Live else Palette.Accent)
                Text("End zone", fontSize = 10.sp, color = Palette.Muted, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
        }
        val extra = listOfNotNull(g.situation, g.lastPlay).joinToString("\n")
        if (extra.isNotBlank() && g.state == GameState.IN) {
            Spacer(Modifier.height(8.dp))
            Text(extra, fontSize = 12.sp, color = Palette.Muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
        } else if (g.state == GameState.PRE && g.broadcast != null) {
            Spacer(Modifier.height(8.dp))
            Text("on ${g.broadcast}", fontSize = 12.sp, color = Palette.Muted)
        }
    }
}

private fun cardHighlight(g: Game?, moving: Boolean): Color? = when {
    moving -> Palette.Warn
    g?.state == GameState.IN -> Palette.Live.copy(alpha = 0.6f)
    else -> null
}

@Composable
private fun CompetitorRow(g: Game, c: Competitor, watched: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Logo(c.logo, 30)
        Spacer(Modifier.width(10.dp))
        Text(
            c.abbreviation, fontSize = 18.sp, fontWeight = if (watched) FontWeight.Black else FontWeight.SemiBold,
            color = if (watched) Palette.Text else Palette.Muted,
        )
        c.record?.let { Text("  $it", fontSize = 12.sp, color = Palette.Muted) }
        if (g.state == GameState.IN && g.possessionTeamId == c.teamId && g.league.kind == SportKind.FOOTBALL) {
            Text("  ●", fontSize = 12.sp, color = Palette.Warn)
        }
        Spacer(Modifier.weight(1f))
        if (g.state != GameState.PRE) {
            val other = if (c.isHome) g.away else g.home
            val leading = (c.score ?: 0) > (other.score ?: 0)
            Text(
                "${c.score ?: 0}", fontSize = 26.sp, fontWeight = FontWeight.Black,
                color = if (leading || g.state == GameState.IN) Palette.Text else Palette.Muted,
            )
        }
    }
}

@Composable
private fun PlayerCardView(card: PlayerCard, modifier: Modifier, moving: Boolean, onClick: () -> Unit) {
    val w = card.watch
    val g = card.game
    TileCard(onClick, modifier.fillMaxWidth(), highlight = cardHighlight(g, moving)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = w.headshot,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(CircleShape).background(Palette.PanelHi),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(w.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(w.teamAbbreviation, w.position, w.jersey?.let { "#$it" }).joinToString(" · "),
                    fontSize = 12.sp, color = Palette.Muted,
                )
            }
            g?.let { StatusPill(it) }
        }
        Spacer(Modifier.height(8.dp))
        val fantasy = card.fantasy?.takeIf { w.fantasy }
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                if (w.fantasy) Pill("FANTASY", Palette.Accent, filled = false)
                if (w.fantasy) Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        g == null -> "No game on today's slate"
                        g.state == GameState.PRE -> "${g.away.abbreviation} @ ${g.home.abbreviation}"
                        else -> g.scoreLine
                    },
                    fontSize = 13.sp, color = Palette.Muted,
                )
            }
            // Fantasy players lead with the live score instead of over/under bars.
            if (fantasy != null) {
                // The design's donut: the ring is how much of the game is played, the points sit inside.
                val played = g?.let { if (it.state == GameState.POST) 1.0 else Pace.elapsed(it) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Ring((played ?: 0.0).toFloat(), Palette.Accent, size = 92.dp, stroke = 9.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(String.format("%.1f", fantasy.second), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Text)
                            Text(fantasy.first, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Palette.Accent)
                        }
                    }
                    card.fantasyPace?.let { Text("On pace for ${String.format("%.1f", it)}", fontSize = 11.sp, color = Palette.Muted) }
                    if (played != null && g?.state == GameState.IN) Text("Game ${(played * 100).toInt()}% played", fontSize = 10.sp, color = Palette.Muted)
                }
            }
        }
        if (g != null && g.state != GameState.PRE) {
            Spacer(Modifier.height(6.dp))
            if (card.chips.isEmpty()) {
                Text(if (card.line?.didNotPlay == true) "Did not play" else "No stats yet", fontSize = 13.sp, color = Palette.Muted)
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!w.fantasy) card.fantasy?.let { (label, pts) -> StatChipView(StatFormat.number(pts), label, Palette.Accent) }
                    card.chips.forEach { StatChipView(it.value, it.label) }
                }
            }
        }
        if (card.props.isNotEmpty()) {
            // The design's pace chart, for the first prop with points recorded this game.
            val charted = card.props.firstOrNull { (card.history[it.prop.statId]?.size ?: 0) >= 2 }
            if (charted != null) {
                Spacer(Modifier.height(10.dp))
                PaceChart(charted, card.history.getValue(charted.prop.statId), w.league)
            }
            Spacer(Modifier.height(10.dp))
            card.props.forEach { PropRow(it, g?.state, start = g?.let { formatStart(it) }) }
        }
    }
}

/**
 * How a prop's stat has grown through the game (share of the game played across), the line dashed in
 * yellow, and where the pace says it ends up, dotted. Green while it's on track to win, light grey if not.
 */
@Composable
private fun PaceChart(p: PropProgress, points: List<Pair<Double, Double>>, league: League) {
    val over = p.prop.side == Prop.Side.OVER
    val good = p.paceWinning ?: p.winning
    val color = if (good) Palette.Win else Palette.Chase
    val top = listOf(p.prop.line * 1.25, p.current, p.projected ?: 0.0).maxOrNull()!!.coerceAtLeast(1.0)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.Track).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            NumberText(StatFormat.number(p.current), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Text(
                p.def.short + (p.projected?.let { " · on pace for ${Pace.format(it)}" } ?: ""),
                fontSize = 11.sp, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        }
        Canvas(Modifier.fillMaxWidth().height(70.dp).padding(top = 4.dp)) {
            val w = size.width
            val h = size.height
            fun x(f: Double) = (f.coerceIn(0.0, 1.0) * w).toFloat()
            fun y(v: Double) = (h - (v / top).coerceIn(0.0, 1.0) * h).toFloat()
            // quarter lines
            val periods = when {
                league == League.NCAAM -> 2
                league.kind == SportKind.HOCKEY || league.kind == SportKind.BASEBALL -> 3
                else -> 4
            }
            for (i in 1 until periods) drawLine(Palette.PanelHi, Offset(w * i / periods, 0f), Offset(w * i / periods, h), 1f)
            // the line
            drawLine(Palette.Accent, Offset(0f, y(p.prop.line)), Offset(w, y(p.prop.line)), 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
            val path = Path().apply { points.forEachIndexed { i, (f, v) -> if (i == 0) moveTo(x(f), y(v)) else lineTo(x(f), y(v)) } }
            val area = Path().apply {
                addPath(path)
                lineTo(x(points.last().first), h)
                lineTo(x(points.first().first), h)
                close()
            }
            drawPath(area, color.copy(alpha = 0.22f))
            drawPath(path, color, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val (lf, lv) = points.last()
            p.projected?.let { proj ->
                drawLine(color, Offset(x(lf), y(lv)), Offset(w, y(proj)), 4f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 12f)))
            }
            drawCircle(color, 7f, Offset(x(lf), y(lv)))
        }
        Row(Modifier.fillMaxWidth()) {
            val marks = when {
                league == League.NCAAM -> listOf("1st half", "2nd half")
                league.kind == SportKind.HOCKEY -> listOf("P1", "P2", "P3")
                league.kind == SportKind.BASEBALL -> listOf("1st", "4th", "7th")
                else -> listOf("Q1", "Q2", "Q3", "Q4")
            }
            marks.forEach { Text(it, fontSize = 9.sp, color = Palette.Muted, modifier = Modifier.weight(1f)) }
            Text("${if (over) "line" else "under"} ${StatFormat.number(p.prop.line)}", fontSize = 9.sp, color = Palette.Accent)
        }
    }
}

/** A single bet: what it is, the score, and whether it's hitting. No odds or money, by design (same for parlays). */
@Composable
private fun BetCardView(card: BetCard, modifier: Modifier, moving: Boolean, onClick: () -> Unit) {
    val st = card.state
    val g = card.game
    val color = when (st.status) {
        LegStatus.WON, LegStatus.LIVE_WINNING -> Palette.Win
        LegStatus.LOST -> Palette.Live
        LegStatus.LIVE_LOSING -> Palette.Chase
        LegStatus.PUSH, LegStatus.PENDING -> Palette.Muted
    }
    TileCard(onClick, modifier.fillMaxWidth(), highlight = cardHighlight(g, moving)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill("${card.watch.league.label} ${card.watch.kind}", Palette.Accent, filled = false)
            Spacer(Modifier.weight(1f))
            when (st.status) {
                LegStatus.WON -> Pill("HIT", Palette.Win)
                LegStatus.LOST -> Pill("LOST", Palette.Live)
                LegStatus.PUSH -> Pill("PUSH", Palette.Muted, filled = false)
                LegStatus.PENDING -> g?.let { Pill(formatStart(it), Palette.Accent, filled = false) }
                else -> g?.let { StatusPill(it) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(st.label, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        g?.let {
            Text(
                if (it.state == GameState.PRE) "${it.away.abbreviation} @ ${it.home.abbreviation}" else it.scoreLine,
                fontSize = 13.sp, color = Palette.Muted,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(card.description, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = color)
        val f = st.fraction
        if (f != null && !st.status.decided && st.status != LegStatus.PENDING) {
            Spacer(Modifier.height(4.dp))
            ProgressBar(f.toFloat(), color)
            PaceText(st.projected, st.paceWinning)
        }
    }
}

@Composable
private fun ParlayCardView(card: ParlayCard, modifier: Modifier, moving: Boolean, onClick: () -> Unit) {
    val w = card.watch
    val st = card.state
    TileCard(onClick, modifier.fillMaxWidth(), highlight = cardHighlight(card.game, moving)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill("${w.legs.size}-LEG PARLAY", Palette.Accent, filled = false)
            Spacer(Modifier.weight(1f))
            when (st.status) {
                ParlayStatus.WON -> Pill("CASHED", Palette.Win)
                ParlayStatus.LOST -> Pill("BUSTED", Palette.Live)
                ParlayStatus.PUSH -> Pill("PUSH", Palette.Muted, filled = false)
                ParlayStatus.LIVE -> Pill("LIVE", Palette.Live)
                ParlayStatus.PENDING -> card.game?.let { Pill(formatStart(it), Palette.Accent, filled = false) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(w.displayName, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(
            st.summary, fontSize = 14.sp, fontWeight = FontWeight.Bold,
            color = when (st.status) {
                ParlayStatus.WON -> Palette.Win
                ParlayStatus.LOST -> Palette.Live
                else -> Palette.Text
            },
        )
        Spacer(Modifier.height(6.dp))
        // The design's step slider: one dot per leg, green once hit, the line filled up to the legs decided.
        // Past 8 legs the dots turn into slivers, so the summary line above says it alone ("6 of 10 hit").
        if (st.legs.size <= Clock.MAX_LEG_DOTS) {
            StepDots(
                colors = st.legs.map { legColor(it.status) },
                filledTo = if (st.legs.size > 1) (st.legs.count { it.status.decided }.coerceAtMost(st.legs.size - 1)).toFloat() / (st.legs.size - 1) else 1f,
                lineColor = if (st.status == ParlayStatus.LOST) Palette.Live else Palette.Win,
                solid = { i -> st.legs[i].status.decided },
            )
            Spacer(Modifier.height(8.dp))
        }
        st.legs.forEach { LegRow(it) }
    }
}

/** A leg's dot: green hit, light grey live, orange losing or lost, empty before it starts. */
internal fun legColor(s: LegStatus): Color? = if (s == LegStatus.PENDING) null else toneColor(s.tone())

@Composable
internal fun LegRow(l: LegState) {
    val color = toneColor(l.status.tone())
    Column(Modifier.padding(bottom = 5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(18.dp)) { StatusMark(l.status, color, size = 14.dp) }
            Text(
                l.label, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                color = if (l.status == LegStatus.LOST) Palette.Muted else Palette.Text,
            )
            l.now?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(start = 6.dp)) }
        }
        val f = l.fraction
        if (f != null && !l.status.decided && l.status != LegStatus.PENDING) {
            ProgressBar(f.toFloat(), color, Modifier.padding(start = 18.dp, top = 2.dp))
            PaceText(l.projected, l.paceWinning, Modifier.padding(start = 18.dp))
        }
    }
}

@Composable
private fun StatChipView(value: String, label: String, accent: Color? = null) {
    Row(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent?.copy(alpha = 0.22f) ?: Palette.PanelHi)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NumberText(value, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(" $label", fontSize = 10.sp, color = Palette.Muted)
    }
}

@Composable
internal fun PropRow(p: PropProgress, state: GameState?, container: Color = Palette.PanelHi, start: String? = null) {
    val over = p.prop.side == Prop.Side.OVER
    val look = p.look(state)
    val color = toneColor(look.tone)
    val reduced = LocalReduceMotion.current
    // A prop hitting while you watch is the one moment that gets a longer beat: the ring sweeps closed and
    // the row glows green once. Not on first show, so opening the app doesn't light up every old hit.
    val glow = remember(p.prop) { Animatable(0f) }
    var wasHit by remember(p.prop) { mutableStateOf(look.check) }
    LaunchedEffect(look.check) {
        if (look.check && !wasHit) {
            glow.snapTo(0.32f)
            if (!reduced) delay(Motion.HIT_SWEEP_MS - 100L)
            glow.animateTo(0f, tween(if (reduced) Motion.HIT_GLOW_MS / 2 else Motion.HIT_GLOW_MS, easing = Motion.EaseOut))
        }
        wasHit = look.check
    }
    // The design's prop row: a ring that fills toward the line, the line itself, and how it's going.
    Row(
        Modifier.padding(bottom = 6.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(container)
            .drawBehind { if (glow.value > 0f) drawRect(Palette.Win.copy(alpha = glow.value)) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // An under that's holding gets a green-tinted track, as in the design board ("Under 0.5 INT · Holding").
        val holding = !over && look.tone == Tone.WIN && !look.check
        Ring(
            look.ring.toFloat(), color, size = 38.dp, moveMs = if (look.check) Motion.HIT_SWEEP_MS else Motion.VALUE_MS,
            track = if (holding) Palette.Win.copy(alpha = 0.3f) else Palette.Track,
        ) {
            if (look.check) Text("✓", fontSize = 15.sp, fontWeight = FontWeight.Black, color = Palette.Win)
            else Text(look.center, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (look.notStarted) Palette.Muted else Palette.Text, maxLines = 1)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "${if (over) "Over" else "Under"} ${StatFormat.number(p.prop.line)} ${p.def.short}",
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            when {
                look.notStarted -> Text(start?.let { "Starts $it" } ?: "Not started", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Palette.Muted)
                look.status != null -> Text(look.status!!, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color)
                p.projected != null -> PaceText(p.projected, p.paceWinning, Modifier)
                else -> Text(look.fallback, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color)
            }
        }
    }
}

/** "On pace for 287": green if that pace wins the bet, amber if not. Nothing when there's no pace yet. */
@Composable
internal fun PaceText(projected: Double?, winning: Boolean?, modifier: Modifier = Modifier) {
    if (projected == null || winning == null) return
    Text(
        "On pace for ${Pace.format(projected)}",
        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (winning) Palette.Win else Palette.Live,
        modifier = modifier.padding(top = 2.dp),
    )
}

@Composable
internal fun StatusPill(g: Game) {
    when (g.state) {
        GameState.IN -> Pill(Clock.short(g.shortDetail).uppercase().ifBlank { "LIVE" }, Palette.Live)
        GameState.POST -> Pill(Clock.short(g.shortDetail).uppercase().ifBlank { "FINAL" }, Palette.Muted, filled = false)
        GameState.PRE -> Pill(formatStart(g), Palette.Accent, filled = false)
    }
}

@Composable
private fun Logo(url: String?, size: Int) {
    AsyncImage(model = url, contentDescription = null, modifier = Modifier.size(size.dp))
}

// ---------------- feed + banner ----------------

@Composable
private fun FeedPanel(feed: List<Alert>, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Panel)
            .padding(14.dp),
    ) {
        Text("LIVE FEED", fontSize = 13.sp, fontWeight = FontWeight.Black, color = Palette.Muted, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(10.dp))
        if (feed.isEmpty()) {
            Text("Scores, stat changes and prop updates for your picks will appear here.", fontSize = 12.sp, color = Palette.Muted)
        }
        // New alerts go on top. A keyed list stays put on the item it was showing, which would leave
        // every new alert above the visible area, so jump back to the top whenever a new one arrives.
        val feedState = rememberLazyListState()
        LaunchedEffect(feed.firstOrNull()?.id) { feedState.scrollToItem(0) }
        LazyColumn(state = feedState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(feed, key = { _, a -> a.id }) { i, a -> FeedRow(a, newest = i == 0) }
        }
    }
}

/** What kind of event an alert is, for its icon: good for your bets, bad for them, a score, or news. */
private enum class FeedKind { GOOD, BAD, SCORE, INFO }

private fun feedKind(a: Alert): FeedKind {
    val t = a.title.lowercase()
    return when {
        listOf("hit", "cashed", "won", "covering", "holding").any { it in t } -> FeedKind.GOOD
        listOf("busted", "lost", "bust", "not covering").any { it in t } -> FeedKind.BAD
        a.big || listOf("touchdown", "field goal", "goal", "home run", "score").any { it in t } -> FeedKind.SCORE
        else -> FeedKind.INFO
    }
}

/** A feed line styled like the design's transaction list; the newest one is highlighted in yellow. */
@Composable
private fun FeedRow(a: Alert, newest: Boolean) {
    val kind = feedKind(a)
    val (circle, icon, tint) = when (kind) {
        FeedKind.GOOD -> Triple(Palette.Win, Icons.Default.Check, Palette.OnAccent)
        FeedKind.BAD -> Triple(Palette.Live, Icons.Default.Close, Palette.OnAccent)
        FeedKind.SCORE -> Triple(Palette.Accent, Icons.Default.KeyboardArrowUp, Palette.OnAccent)
        FeedKind.INFO -> Triple(Palette.PanelHi, Icons.Default.PlayArrow, Palette.Text)
    }
    val fg = if (newest) Palette.OnAccent else Palette.Text
    val sub = if (newest) Palette.OnAccent else Palette.Muted
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (newest) Palette.Accent else Palette.Panel).padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(if (newest && kind == FeedKind.SCORE) Palette.OnAccent else circle),
            contentAlignment = Alignment.Center,
        ) {
            Image(icon, null, colorFilter = ColorFilter.tint(if (newest && kind == FeedKind.SCORE) Palette.Accent else tint), modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(a.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
            a.detail?.let { Text(it, fontSize = 11.sp, color = sub, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(a.time)), fontSize = 10.sp, color = sub, modifier = Modifier.padding(start = 6.dp))
    }
}

/** "Update available" strip under the top bar. */
@Composable
fun UpdateBanner(update: ReleaseInfo, state: UpdateState, onUpdate: () -> Unit, onLater: () -> Unit) {
    Row(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Palette.Panel)
            .border(2.dp, Palette.Accent, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Update available: version ${update.version}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Palette.Text)
            Text(
                when (state) {
                    is UpdateState.Downloading -> "Downloading… ${state.percent}%"
                    is UpdateState.Failed -> state.message
                    else -> update.whatsNew?.let { "What's new: $it" } ?: "Update now installs it over this version and keeps your list."
                },
                fontSize = 13.sp, color = if (state is UpdateState.Failed) Palette.Warn else Palette.Muted,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        FocusButton(if (state is UpdateState.Downloading) "Downloading…" else "Update now", onUpdate, Modifier.padding(start = 8.dp), filled = true)
        FocusButton("Later", onLater, Modifier.padding(start = 8.dp))
    }
}

@Composable
fun AlertBanner(alert: Alert?, modifier: Modifier = Modifier, width: Dp = 620.dp) {
    // Keep the last alert around so the exit animation still has content to draw.
    var last by remember { mutableStateOf<Alert?>(null) }
    if (alert != null) last = alert
    val reduceMotion = LocalReduceMotion.current
    AnimatedVisibility(
        visible = alert != null,
        modifier = modifier,
        // Comes in from the top and leaves the same way, a little faster than it came (fades only with reduced motion).
        enter = if (reduceMotion) fadeIn(tween(Motion.BANNER_IN_MS)) else
            slideInVertically(tween(Motion.BANNER_IN_MS, easing = Motion.EaseOut)) { -it * 4 / 10 } + fadeIn(tween(Motion.BANNER_IN_MS, easing = Motion.EaseOut)),
        exit = if (reduceMotion) fadeOut(tween(Motion.BANNER_OUT_MS)) else
            slideOutVertically(tween(Motion.BANNER_OUT_MS, easing = Motion.EaseOut)) { -it * 4 / 10 } + fadeOut(tween(Motion.BANNER_OUT_MS, easing = Motion.EaseOut)),
    ) {
        val a = last ?: return@AnimatedVisibility
        val accent = if (a.big) Palette.Live else Palette.Accent
        Row(
            Modifier
                .width(width)
                .clip(RoundedCornerShape(22.dp))
                .background(Palette.Panel.copy(alpha = 0.97f))
                .border(BorderStroke(2.dp, accent), RoundedCornerShape(22.dp))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            a.imageUrl?.let {
                AsyncImage(model = it, contentDescription = null, modifier = Modifier.size(56.dp).clip(CircleShape).background(Palette.PanelHi), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(14.dp))
            }
            Column {
                Text(
                    if (a.big) "${a.league.label} · BIG PLAY" else a.league.label,
                    fontSize = 12.sp, fontWeight = FontWeight.Black, color = accent, letterSpacing = 1.sp,
                )
                Text(a.title, fontSize = if (a.big) 22.sp else 19.sp, fontWeight = FontWeight.Bold, color = Palette.Text, maxLines = 2)
                a.detail?.let { Text(it, fontSize = 14.sp, color = Palette.Muted, maxLines = if (a.props.isEmpty()) 3 else 2) }
                if (a.props.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    a.props.forEach { PropRow(it, null) }
                }
            }
        }
    }
}
