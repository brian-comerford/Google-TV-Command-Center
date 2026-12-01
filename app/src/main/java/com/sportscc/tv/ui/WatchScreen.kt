@file:OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class)

package com.sportscc.tv.ui

import android.view.View
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.sportscc.core.Action
import com.sportscc.core.Game
import com.sportscc.core.Heat
import com.sportscc.tv.AutoSwitch
import com.sportscc.tv.stream.GameFeed
import androidx.compose.runtime.collectAsState
import com.sportscc.core.Alert
import com.sportscc.core.BetCard
import com.sportscc.core.Card
import com.sportscc.core.Channel
import com.sportscc.core.GameState
import com.sportscc.core.LegStatus
import com.sportscc.core.LinkKind
import com.sportscc.core.M3u
import com.sportscc.core.ParlayCard
import com.sportscc.core.ParlayStatus
import com.sportscc.core.PlayerCard
import com.sportscc.core.StatFormat
import com.sportscc.core.TeamCard
import com.sportscc.core.decided
import com.sportscc.core.orderCards
import com.sportscc.tv.BrowserLayout
import com.sportscc.tv.browser.BrowserView
import com.sportscc.tv.browser.SavedSite
import com.sportscc.tv.stream.LinkResolver
import com.sportscc.tv.stream.Opened
import com.sportscc.tv.stream.StreamPlayerView
import com.sportscc.tv.stream.StreamStatus
import com.sportscc.tv.stream.StreamStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * "Watch": a web page or a video stream in the top-left, with your cards down the right and live
 * scores plus the feed along the bottom. Stream links (.m3u8 and the like) and channels from .m3u
 * playlists play in a built-in player; everything else opens in the browser.
 */
/** One side of the video area: a player and what it's showing. */
private class Pane(val view: StreamPlayerView) {
    var channel by mutableStateOf<Channel?>(null)
    /** What channel up / down steps through. */
    var queue by mutableStateOf<List<Channel>>(emptyList())
    var status by mutableStateOf(StreamStatus(StreamStatus.State.IDLE))
    var showInfo by mutableIntStateOf(0)
    /** The game this stream is assigned to, if any. */
    var gameId by mutableStateOf<String?>(null)
    /** Known to be HLS even if the link doesn't say .m3u8. */
    var hls = false
    /** The video's shape (width / height), from the stream once it starts; 16:9 until then. */
    var aspect by mutableStateOf(16f / 9f)
}

/** "BUF in the red zone: switch?" for a game with a stream assigned. */
private data class SwitchPrompt(val feed: GameFeed, val game: Game, val reason: String)

@Composable
fun WatchScreen(
    cards: List<Card>,
    feed: List<Alert>,
    banner: Alert?,
    layout: BrowserLayout,
    desktop: Boolean,
    saved: List<SavedSite>,
    streams: StreamStore,
    /** Every game on today's scoreboards, for assigning streams to games. */
    games: List<Game>,
    autoSwitch: AutoSwitch,
    homeUrl: String,
    startInput: String?,
    incomingUrl: String?,
    onIncomingHandled: () -> Unit,
    onLayout: (BrowserLayout) -> Unit,
    onDesktop: (Boolean) -> Unit,
    onAutoSwitch: (AutoSwitch) -> Unit,
    onPage: (String) -> Unit,
    onSave: (SavedSite) -> Unit,
    onRemoveSaved: (String) -> Unit,
    onExit: () -> Unit,
) {
    val ctx = LocalContext.current
    val browser = remember { runCatching { BrowserView(ctx) }.getOrNull() }
    if (browser == null) {
        ScreenFrame {
            Column {
                ScreenTitle("Browser not available", "This TV's web view component (Android System WebView) couldn't start.")
                FocusButton("Back", onExit, Modifier.focusRequester(rememberInitialFocus()))
            }
        }
        return
    }
    val panes = remember { listOf(Pane(StreamPlayerView(ctx)), Pane(StreamPlayerView(ctx))) }
    val scope = rememberCoroutineScope()
    val feeds by streams.feeds.collectAsState()

    var url by remember { mutableStateOf(homeUrl) }
    var title by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var pointer by remember { mutableStateOf(true) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var listId by remember { mutableStateOf<String?>(null) }
    /** Two streams side by side. */
    var split by remember { mutableStateOf(false) }
    /** The side shown when not split. */
    var primary by remember { mutableIntStateOf(0) }
    /** The side with the remote and the sound. */
    var active by remember { mutableIntStateOf(0) }
    /** A playlist channel being assigned to a game from the Channels list. */
    var assigning by remember { mutableStateOf<Channel?>(null) }
    var prompt by remember { mutableStateOf<SwitchPrompt?>(null) }
    var switchedNote by remember { mutableStateOf<String?>(null) }
    var lastSwitchAt by remember { mutableStateOf(0L) }
    /** Games already offered while they're hot, so the same red-zone trip isn't offered twice. */
    val offered = remember { mutableSetOf<String>() }
    val toolbarFocus = remember { FocusRequester() }
    // The toolbar hides while you watch; ▲ from the video or the top of a page brings it back.
    var barVisible by remember { mutableStateOf(false) }
    var barFocusAsk by remember { mutableIntStateOf(0) }
    var barHasFocus by remember { mutableStateOf(false) }
    var showMenuHint by remember { mutableStateOf(true) }

    val cur = panes[active]
    val anyStream = panes.any { it.channel != null }
    val showing = if (split) panes else listOf(panes[primary])

    fun focusContent() {
        if (anyStream) panes[active].view.requestFocus() else browser.requestFocus()
    }
    fun toast(text: String) = Toast.makeText(ctx, text, Toast.LENGTH_LONG).show()
    fun applySound() = panes.forEachIndexed { i, p -> p.view.muted = split && i != active }
    fun setActive(i: Int) {
        active = i.coerceIn(0, 1)
        applySound()
        panes[active].showInfo++
        panes[active].view.requestFocus()
    }
    fun feedGame(c: Channel): String? = feeds.firstOrNull { it.channel.url == c.url }?.gameId

    fun play(c: Channel, list: List<Channel>, hls: Boolean = false, side: Int = active) {
        browser.pauseMedia()
        val pane = panes[side]
        pane.view.play(c, hls)
        pane.channel = c
        pane.hls = hls
        pane.queue = list.ifEmpty { listOf(c) }
        pane.gameId = feedGame(c)
        pane.showInfo++
        streams.last = c
        dialog = null
        if (!split) primary = side
        active = side
        applySound()
        pane.view.requestFocus()
    }
    fun stopStream() {
        panes.forEach { it.view.stop(); it.channel = null; it.gameId = null }
        split = false
        primary = 0
        active = 0
        browser.requestFocus()
    }
    fun closeSplit() {
        val keep = active
        panes.forEachIndexed { i, p -> if (i != keep) { p.view.stop(); p.channel = null; p.gameId = null } }
        split = false
        primary = keep
        applySound()
        if (panes[keep].channel == null) stopStream() else panes[keep].view.requestFocus()
    }
    fun openSplit() {
        split = true
        panes[primary].view.preload(null) // two players are enough for a TV box
        active = 1 - primary
        applySound()
        dialog = "channels" // pick what goes on the other side
    }
    // Channel up / down shows the next channel's name at once but starts its stream only once the
    // presses stop: flipping fast used to start (and tear down) a player per press.
    var stepJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun step(d: Int, side: Int = active) {
        val pane = panes[side]
        val c = pane.channel ?: return
        if (pane.queue.size < 2) return
        val i = pane.queue.indexOfFirst { it.url == c.url }.coerceAtLeast(0)
        val next = pane.queue[(i + d).mod(pane.queue.size)]
        if (pane.view.preloaded?.url == next.url) { play(next, pane.queue, side = side); return } // already loaded: instant
        pane.channel = next
        pane.status = StreamStatus(StreamStatus.State.LOADING)
        pane.showInfo++
        stepJob?.cancel()
        stepJob = scope.launch {
            delay(450)
            play(next, pane.queue, side = side)
        }
    }
    /** Puts [f]'s stream up: in split screen on the side that isn't showing anything exciting, with the sound. */
    fun watchFeed(f: GameFeed) {
        val onScreen = panes.indexOfFirst { it.channel?.url == f.channel.url && (split || it === panes[primary]) }
        if (onScreen >= 0) { setActive(onScreen); dialog = null; return }
        val side = if (split) {
            val hot = panes.map { p -> p.gameId?.let { id -> games.firstOrNull { it.id == id } }?.let { Action.interest(it).heat } == Heat.HOT }
            if (!hot[1 - active]) 1 - active else if (!hot[active]) active else 1 - active
        } else primary
        play(f.channel, panes[side].queue.takeIf { q -> q.any { it.url == f.channel.url } } ?: listOf(f.channel), f.hls, side)
        panes[side].gameId = f.gameId
        lastSwitchAt = System.currentTimeMillis()
    }
    fun openInput(input: String) {
        val text = input.trim()
        if (text.isEmpty()) return
        dialog = null
        if (M3u.classify(text) == LinkKind.WEB) {
            stopStream()
            browser.load(text)
            return
        }
        busy = "Opening…"
        scope.launch {
            val opened = try {
                LinkResolver.resolve(text, streams)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                busy = null
                toast("Couldn't load that: ${e.message ?: e::class.simpleName}")
                return@launch
            }
            busy = null
            when (opened) {
                is Opened.Web -> { stopStream(); browser.load(opened.input) }
                is Opened.Play -> play(opened.channel, listOf(opened.channel), opened.hls)
                is Opened.Channels -> {
                    toast("${opened.playlist.name}: ${opened.playlist.count} channels")
                    listId = opened.playlist.id
                    dialog = "channels"
                }
            }
        }
    }

    DisposableEffect(browser) {
        browser.onPageChanged = { u, t ->
            if (u.isNotBlank()) url = u
            title = t
            if (u.startsWith("http")) onPage(u)
        }
        browser.onLoading = { progress = it }
        browser.onExitTop = { barVisible = true; barFocusAsk++ }
        panes.forEachIndexed { i, pane ->
            pane.view.onExitTop = { barVisible = true; barFocusAsk++ }
            pane.view.onDown = { active = i; dialog = "channels" }
            pane.view.onChannelStep = { step(it, i) }
            pane.view.onOk = {
                val pr = prompt
                if (pr != null) { prompt = null; watchFeed(pr.feed); true } else false
            }
            pane.view.onAspect = { a -> pane.aspect = a.coerceIn(1f, 2.4f) }
            pane.view.onStatus = { st ->
                pane.status = st
                if (st.state != StreamStatus.State.PLAYING) pane.showInfo++
            }
        }
        browser.setDesktopMode(desktop)
        val first = startInput?.takeIf { it.isNotBlank() }
        if (first != null && M3u.classify(first) == LinkKind.WEB) browser.load(first) else browser.load(homeUrl)
        if (first != null && M3u.classify(first) != LinkKind.WEB) openInput(first)
        onDispose {
            panes.forEach { it.view.stop() }
            browser.destroy()
        }
    }
    // Split screen: left / right move between the two sides (and the sound goes with you).
    LaunchedEffect(split) {
        panes.forEachIndexed { i, pane -> pane.view.onSideStep = if (split) ({ d -> setActive(i + d) }) else null }
        applySound()
    }
    // Pause video and sound when you leave the app; pick up again when you come back.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> { browser.webView.onPause(); panes.forEach { it.view.pause() } }
                Lifecycle.Event.ON_RESUME -> { browser.webView.onResume(); panes.forEach { if (it.channel != null) it.view.resume() } }
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(desktop) { browser.setDesktopMode(desktop) }
    LaunchedEffect(pointer) { browser.mode = if (pointer) BrowserView.Mode.POINTER else BrowserView.Mode.SCROLL }
    LaunchedEffect(incomingUrl) {
        val u = incomingUrl ?: return@LaunchedEffect
        onIncomingHandled()
        openInput(u)
    }
    LaunchedEffect(Unit) {
        delay(300)
        if (dialog == null) focusContent()
    }
    // Once the toolbar has slid in, put the remote on its first button.
    LaunchedEffect(barFocusAsk) { if (barFocusAsk > 0) toolbarFocus.requestFocusWhenReady() }
    LaunchedEffect(Unit) { delay(5_000); showMenuHint = false }

    // ---- switch to the action, and preload what's next ----
    val feedGames = remember(games, feeds) { feeds.mapNotNull { f -> games.firstOrNull { it.id == f.gameId }?.let { f to it } } }
    val onScreenGames = panes.filterIndexed { i, _ -> split || i == primary }.mapNotNull { it.gameId }.toSet()
    LaunchedEffect(feedGames, onScreenGames, autoSwitch, split, primary, panes[primary].channel, panes[primary].queue) {
        // Forget offers for games that cooled down, so their next trip to the red zone is offered again.
        offered.retainAll(feedGames.filter { Action.interest(it.second).heat == Heat.HOT }.map { it.second.id }.toSet())
        val candidates = feedGames.filter { it.second.id !in onScreenGames }
        val pick = Action.pick(candidates.map { it.second }, null)
        val pickFeed = pick?.let { (g, _) -> candidates.first { it.second.id == g.id }.first }

        // Keep the likeliest next stream warm (single view only): an exciting game, else the next channel.
        val main = panes[primary]
        if (!split && main.channel != null) {
            if (pickFeed != null) main.view.preload(pickFeed.channel, pickFeed.hls)
            else {
                val q = main.queue
                val i = q.indexOfFirst { it.url == main.channel?.url }
                main.view.preload(if (q.size > 1 && i >= 0) q[(i + 1) % q.size] else null)
            }
        }

        if (pick == null || pickFeed == null || autoSwitch == AutoSwitch.OFF) return@LaunchedEffect
        val (game, interest) = pick
        if (interest.heat != Heat.HOT || game.id in offered) return@LaunchedEffect
        // Give a switch a minute and a half before the next one, so it doesn't bounce between games.
        if (System.currentTimeMillis() - lastSwitchAt < 90_000) return@LaunchedEffect
        offered += game.id
        val reason = interest.reason ?: "Big moment"
        if (autoSwitch == AutoSwitch.AUTO) {
            watchFeed(pickFeed)
            switchedNote = "Switched: $reason"
        } else {
            prompt = SwitchPrompt(pickFeed, game, reason)
        }
    }
    // An offer goes away by itself after 12 seconds; the "Switched" note after 5.
    LaunchedEffect(prompt) { if (prompt != null) { delay(12_000); prompt = null } }
    LaunchedEffect(switchedNote) { if (switchedNote != null) { delay(5_000); switchedNote = null } }

    BackHandler(enabled = dialog == null && prompt == null) {
        when {
            split -> closeSplit()
            anyStream -> stopStream()
            !browser.goBack() -> onExit()
        }
    }
    BackHandler(enabled = dialog == null && prompt != null) { prompt = null }
    BackHandler(enabled = dialog != null) {
        dialog = null
        assigning = null
        focusContent()
    }
    // Back with the toolbar open just tucks it away again.
    BackHandler(enabled = dialog == null && prompt == null && barVisible && barHasFocus) {
        barVisible = false
        focusContent()
    }

    val showRight = layout == BrowserLayout.FRAMED || layout == BrowserLayout.RIGHT
    val showBottom = layout == BrowserLayout.FRAMED || layout == BrowserLayout.BOTTOM
    val ch = cur.channel

    val reduceMotion = LocalReduceMotion.current
    // Older TVs crop the picture edges (overscan), so keep everything inside a safe margin.
    Box(Modifier.fillMaxSize().background(Palette.Bg).padding(horizontal = 30.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Box(Modifier.fillMaxWidth().height(2.dp)) {
                    if (!anyStream && progress in 1..99) ProgressBar(progress / 100f, Palette.Accent, Modifier.height(2.dp))
                }
                // The browser and both players stay in the same place in the tree whatever the layout, so they're never rebuilt.
                Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(6.dp))) {
                    AndroidView(factory = { browser }, modifier = Modifier.fillMaxSize())
                    Row(
                        Modifier.fillMaxSize().then(if (split) Modifier.background(Palette.Bg) else Modifier),
                        horizontalArrangement = Arrangement.spacedBy(if (split) 8.dp else 0.dp),
                    ) {
                        panes.forEachIndexed { i, pane ->
                            val visible = anyStream && pane in showing
                            // Split screen: each video keeps its own shape at the top, and its game's stats fill the space below.
                            Column((if (visible) Modifier.weight(1f) else Modifier.width(0.dp)).fillMaxHeight()) {
                                Box(
                                    (if (split) Modifier.fillMaxWidth().aspectRatio(pane.aspect) else Modifier.fillMaxSize())
                                        .then(if (split && i == active) Modifier.border(3.dp, Palette.Accent, RoundedCornerShape(6.dp)) else Modifier),
                                ) {
                                    AndroidView(
                                        factory = { pane.view },
                                        modifier = Modifier.fillMaxSize().padding(if (split) 3.dp else 0.dp),
                                        update = { it.visibility = if (visible) View.VISIBLE else View.INVISIBLE },
                                    )
                                    if (visible) {
                                        val c = pane.channel
                                        if (c != null) PaneInfo(c, pane, Modifier.align(Alignment.BottomStart))
                                        else Text(
                                            "Press ▼ for channels, or Games",
                                            fontSize = 15.sp, color = Palette.Muted, modifier = Modifier.align(Alignment.Center),
                                        )
                                    }
                                }
                                if (split && visible) {
                                    PaneStats(
                                        game = pane.gameId?.let { id -> games.firstOrNull { it.id == id } },
                                        cards = cards, feed = feed, active = i == active,
                                        modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                    // ---- toolbar ----
                    // Hidden while you watch: ▲ shows it, ▼ (or leaving it for a dialog) hides it again.
                    // It floats over the picture instead of pushing it down, so the video is never resized while it opens.
                    // Slides a short way and fades: quick, because it's opened often (fades only with reduced motion).
                    // Fully qualified: inside this Box the Column's own AnimatedVisibility would be picked otherwise.
                    androidx.compose.animation.AnimatedVisibility(
                        visible = barVisible,
                        modifier = Modifier.align(Alignment.TopStart),
                        enter = if (reduceMotion) fadeIn(tween(Motion.TOOLBAR_IN_MS)) else
                            slideInVertically(tween(Motion.TOOLBAR_IN_MS, easing = Motion.EaseOut)) { -it / 3 } + fadeIn(tween(Motion.TOOLBAR_IN_MS, easing = Motion.EaseOut)),
                        exit = if (reduceMotion) fadeOut(tween(Motion.TOOLBAR_OUT_MS)) else
                            slideOutVertically(tween(Motion.TOOLBAR_OUT_MS, easing = Motion.EaseOut)) { -it / 3 } + fadeOut(tween(Motion.TOOLBAR_OUT_MS, easing = Motion.EaseOut)),
                    ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp))
                            .background(Palette.Bg.copy(alpha = 0.94f))
                            .padding(start = 6.dp, end = 6.dp, top = 6.dp)
                            .onFocusChanged { f ->
                            if (f.hasFocus) barHasFocus = true
                            else if (barHasFocus) { barHasFocus = false; barVisible = false }
                        },
                    ) {
                    // Scrolls sideways if it runs out of room, so no button ever gets squeezed.
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 4.dp)
                            .onPreviewKeyEvent { e ->
                                if (e.key == Key.DirectionDown && e.type == KeyEventType.KeyDown) {
                                    barVisible = false
                                    focusContent(); true
                                } else false
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (anyStream) {
                            FocusButton("Browser", { stopStream() }, Modifier.focusRequester(toolbarFocus), compact = true)
                            FocusButton("Channels", { dialog = "channels" }, compact = true)
                            FocusButton("Games", { dialog = "games" }, compact = true)
                            FocusButton(if (split) "Single" else "Split", { if (split) closeSplit() else openSplit() }, selected = split, compact = true)
                            if (cur.queue.size > 1) {
                                FocusButton("◀ Ch", { step(-1) }, compact = true)
                                FocusButton("Ch ▶", { step(1) }, compact = true)
                            }
                            FocusButton(if (cur.status.state == StreamStatus.State.PAUSED) "Play" else "Pause", { cur.view.togglePause() }, compact = true)
                            FocusButton("Retry", { cur.view.retry() }, compact = true)
                            FocusButton("Search", { dialog = "open" }, compact = true)
                            FocusButton("Saved", { dialog = "saved" }, compact = true)
                            if (ch != null) FocusButton("Save", { onSave(SavedSite(ch.name, M3u.PLAY_PREFIX + M3u.link(ch))) }, compact = true)
                        } else {
                            FocusButton("Back", { if (!browser.goBack()) onExit() }, Modifier.focusRequester(toolbarFocus), compact = true)
                            FocusButton("Search", { dialog = "open" }, compact = true)
                            FocusButton("Channels", { dialog = "channels" }, compact = true)
                            FocusButton("Games", { dialog = "games" }, compact = true)
                            FocusButton("Saved", { dialog = "saved" }, compact = true)
                            FocusButton("Save", { onSave(SavedSite(title?.takeIf { it.isNotBlank() } ?: url, url)) }, compact = true)
                            FocusButton("Reload", { browser.reload() }, compact = true)
                            FocusButton(if (pointer) "Pointer" else "Scroll", { pointer = !pointer }, selected = true, compact = true)
                            FocusButton(if (desktop) "Desktop" else "Mobile", { onDesktop(!desktop) }, compact = true)
                        }
                        FocusButton("Auto-switch: ${autoSwitch.label}", { onAutoSwitch(autoSwitch.next()) }, selected = autoSwitch != AutoSwitch.OFF, compact = true)
                        FocusButton("Layout", { onLayout(layout.next()) }, compact = true)
                        FocusButton("Exit", onExit, accent = Palette.Live, compact = true)
                    }
                    val hint = if (split) "◀ ▶ switch side (sound follows) · ▼ channels" else "OK pause · ◀ ▶ skip 10 s · ▼ channels"
                    val line = busy ?: if (ch != null) {
                        "▶ ${ch.name}" + (ch.group?.let { "  ·  $it" } ?: "") + "  ·  $hint"
                    } else if (anyStream) {
                        "Empty side: press ▼ for channels, or Games"
                    } else {
                        listOfNotNull(title?.takeIf { it.isNotBlank() }, url.takeIf { it.startsWith("http") }).joinToString("  ·  ").ifBlank { url }
                    }
                    Text(
                        "$line   ·   Layout: ${layout.label}",
                        fontSize = 11.sp, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 2.dp, bottom = 3.dp),
                    )
                    }
                    }
                    prompt?.let { pr ->
                        SwitchOffer(pr, Modifier.align(Alignment.TopCenter), grabFocus = !anyStream, onWatch = { prompt = null; watchFeed(pr.feed) }, onIgnore = { prompt = null; focusContent() })
                    }
                    // With the toolbar hidden: a short "▲ Menu" hint at first, and "Opening…" while a link loads.
                    if (!barVisible && (showMenuHint || busy != null)) {
                        Text(
                            busy ?: "▲  Menu",
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.OnAccent,
                            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(50))
                                .background(Palette.Accent).padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    switchedNote?.let { note ->
                        Text(
                            note, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White,
                            modifier = Modifier.align(Alignment.TopCenter).padding(10.dp).clip(RoundedCornerShape(10.dp))
                                .background(Color(0xCC000000)).padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
                if (showBottom) BottomTicker(cards, feed)
            }
            // In split screen each side's own panel shows its cards, so the side column makes way for bigger video.
            if (showRight && !split) SidePanel(cards, Modifier.width(250.dp).fillMaxHeight())
        }

        AlertBanner(banner, Modifier.align(Alignment.TopEnd).padding(top = 40.dp), width = 360.dp)

        when (dialog) {
            "open" -> OpenDialog(
                initial = if (!anyStream && url.startsWith("http")) url else "",
                onGo = { text -> openInput(text) },
                onCancel = { dialog = null; focusContent() },
            )
            "saved" -> SavedDialog(
                saved,
                onOpen = { s -> openInput(s.url) },
                onRemove = onRemoveSaved,
                onClose = { dialog = null; focusContent() },
            )
            "channels" -> ChannelsDialog(
                streams = streams,
                selectedId = listId,
                onSelect = { listId = it },
                playing = ch,
                onPlay = { c, list -> play(c, list) },
                onAssign = { c -> assigning = c; dialog = "games" },
                onAdd = { dialog = "open" },
                onMessage = { toast(it) },
                onClose = { dialog = null; focusContent() },
            )
            "games" -> GamesDialog(
                games = games,
                feeds = feeds,
                myGameIds = cards.mapNotNull { it.game?.id }.toSet(),
                assigning = assigning ?: ch,
                fromChannels = assigning != null,
                autoSwitch = autoSwitch,
                onAutoSwitch = { onAutoSwitch(autoSwitch.next()) },
                onWatch = { f -> watchFeed(f) },
                onAssign = { g, c ->
                    val hls = panes.firstOrNull { it.channel?.url == c.url }?.hls ?: false
                    streams.assign(GameFeed(g.id, g.league, "${g.away.abbreviation} @ ${g.home.abbreviation}", c, hls))
                    panes.forEach { p -> if (p.channel?.url == c.url) p.gameId = g.id }
                    toast("${c.name} is now the stream for ${g.away.abbreviation} @ ${g.home.abbreviation}")
                    if (assigning != null) { assigning = null; dialog = "channels" }
                },
                onUnassign = { id -> streams.unassign(id); panes.forEach { p -> if (p.gameId == id) p.gameId = null } },
                onClose = { val back = assigning != null; assigning = null; dialog = if (back) "channels" else null; if (!back) focusContent() },
            )
        }
    }
}

/**
 * Under one side of a split screen: that game's score, clock and situation, what makes it exciting,
 * the last play, and your cards in it (props with their pace). A stream with no game assigned shows
 * the live scores of your games instead.
 */
@Composable
private fun PaneStats(game: Game?, cards: List<Card>, feed: List<Alert>, active: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(10.dp)).background(Palette.Panel)
            .then(if (active) Modifier.border(1.dp, Palette.Accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp)) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (game == null) {
            Text("Not linked to a game", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("Games → Assign this stream to its game to see that game's stats here.", fontSize = 11.sp, color = Palette.Muted)
            val live = cards.mapNotNull { it.game }.distinctBy { it.id }.filter { it.state != GameState.PRE }
            live.forEach { g ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.scoreLine, fontSize = 14.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                    StatusPill(g)
                }
            }
            feed.take(4).forEach { a -> Text("• ${a.title}", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (game.state == GameState.PRE) "${game.away.abbreviation} @ ${game.home.abbreviation}" else game.scoreLine,
                fontSize = 18.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f),
            )
            StatusPill(game)
        }
        val interest = Action.interest(game)
        val situation = listOfNotNull(game.situation, interest.reason?.takeIf { interest.heat != Heat.NONE }).joinToString("  ·  ")
        if (situation.isNotBlank()) {
            Text(situation, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (interest.heat == Heat.HOT) Palette.Live else Palette.Warn, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        game.lastPlay?.let { Text(it, fontSize = 12.sp, color = Palette.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        val mine = cards.filter { c ->
            c.game?.id == game.id && c !is TeamCard ||
                c is ParlayCard && c.state.legs.any { it.game?.id == game.id }
        }
        // Two cards side by side, as many rows as fit.
        mine.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { c -> Box(Modifier.weight(1f)) { MiniCard(c) } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (mine.isEmpty()) {
            val keys = setOf(game.home.abbreviation, game.away.abbreviation)
            feed.filter { a -> keys.any { a.title.contains(it) || (a.detail ?: "").contains(it) } }.take(4)
                .forEach { a -> Text("• ${a.title}", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** The channel name and status over the bottom of one side. */
@Composable
private fun PaneInfo(c: Channel, pane: Pane, modifier: Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(pane.showInfo, pane.status.state) {
        visible = true
        if (pane.status.state == StreamStatus.State.PLAYING) {
            delay(4_000)
            visible = false
        }
    }
    StreamInfo(c, pane.status, visible, modifier)
}

/** "BUF in the red zone (MIA 12) · OK to watch BUF @ MIA". */
@Composable
private fun SwitchOffer(p: SwitchPrompt, modifier: Modifier, grabFocus: Boolean, onWatch: () -> Unit, onIgnore: () -> Unit) {
    // Over a stream, OK answers it without moving focus; over a web page, the Watch button takes focus.
    val watchFocus = remember { FocusRequester() }
    LaunchedEffect(p, grabFocus) { if (grabFocus) watchFocus.requestFocusWhenReady() }
    Row(
        modifier.padding(10.dp).clip(RoundedCornerShape(20.dp)).background(Palette.Panel)
            .border(2.dp, Palette.Accent, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.padding(end = 12.dp)) {
            Text(p.reason, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Palette.Accent)
            Text("Press OK to watch ${p.feed.label} (${p.feed.channel.name}) · Back to ignore", fontSize = 13.sp, color = Palette.Muted)
        }
        FocusButton("Watch", onWatch, Modifier.focusRequester(watchFocus), filled = true, compact = true)
        Spacer(Modifier.width(6.dp))
        FocusButton("Ignore", onIgnore, compact = true)
    }
}

/** Channel name and what the player is doing, over the bottom of the video. */
@Composable
private fun StreamInfo(ch: Channel, status: StreamStatus, visible: Boolean, modifier: Modifier) {
    val error = status.state == StreamStatus.State.ERROR
    if (!visible && !error) return
    val state = when (status.state) {
        StreamStatus.State.LOADING -> "Loading…"
        StreamStatus.State.PAUSED -> "Paused"
        StreamStatus.State.ENDED -> "Ended"
        StreamStatus.State.ERROR -> status.message ?: "Couldn't play this stream."
        else -> null
    }
    Column(
        modifier.padding(12.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xCC000000)).padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ch.logo?.let {
                AsyncImage(model = it, contentDescription = null, modifier = Modifier.height(28.dp).width(44.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(ch.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        state?.let { Text(it, fontSize = 13.sp, color = if (error) Palette.Warn else Palette.Muted) }
        if (error) Text("Press OK to try again, or Back for the browser.", fontSize = 12.sp, color = Palette.Muted)
    }
}

// ---------------- around the browser ----------------

@Composable
private fun BottomTicker(cards: List<Card>, feed: List<Alert>) {
    val scores = cards.mapNotNull { it.game }.distinctBy { it.id }.filter { it.state != GameState.PRE }
        .joinToString("     ") { "${it.scoreLine} · ${it.shortDetail}" }
    val news = feed.take(6).joinToString("     •     ") { it.title }
    val text = listOf(scores, news).filter { it.isNotBlank() }.joinToString("     |     ")
        .ifBlank { "Scores and updates for your picks scroll here during games." }
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().height(44.dp).clip(RoundedCornerShape(10.dp)).background(Palette.Panel).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cards.any { it.game?.state == GameState.IN }) {
            Pill("LIVE", Palette.Live)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Palette.Text, maxLines = 1,
            modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE),
        )
    }
}

@Composable
private fun SidePanel(cards: List<Card>, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Palette.Panel).padding(10.dp)) {
        Text("YOUR CARDS", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Palette.Muted, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp))
        if (cards.isEmpty()) Text("Add teams, players and bets from the home screen or your phone.", fontSize = 12.sp, color = Palette.Muted)
        // Live first here regardless of the home-screen setting: this panel is about what's happening now.
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(orderCards(cards, liveFirst = true), key = { it.watch.key }) { MiniCard(it) }
        }
    }
}

@Composable
private fun MiniCard(card: Card) {
    val live = card.game?.state == GameState.IN
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.PanelHi)
            .then(if (live) Modifier.border(1.dp, Palette.Live.copy(alpha = 0.6f), RoundedCornerShape(14.dp)) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        when (card) {
            is TeamCard -> {
                val g = card.game
                if (g == null) {
                    Text(card.watch.name, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("No game today", fontSize = 12.sp, color = Palette.Muted)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (g.state == GameState.PRE) "${g.away.abbreviation} @ ${g.home.abbreviation}" else g.scoreLine,
                            fontSize = 15.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f),
                        )
                        StatusPill(g)
                    }
                    if (live) (g.situation ?: g.lastPlay)?.let { Text(it, fontSize = 12.sp, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
            is PlayerCard -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(card.watch.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    card.fantasy?.takeIf { card.watch.fantasy }?.let { (label, pts) ->
                        Text("${String.format("%.1f", pts)} $label", fontSize = 15.sp, fontWeight = FontWeight.Black, color = Palette.Accent)
                    }
                }
                val line = card.chips.take(4).joinToString(" · ") { "${it.value} ${it.label}" }
                Text(line.ifBlank { card.game?.let { if (it.state == GameState.PRE) formatStart(it) else "No stats yet" } ?: "No game today" },
                    fontSize = 12.sp, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!card.watch.fantasy) card.props.forEach { PropRow(it, card.game?.state, container = Palette.Track) }
            }
            is ParlayCard -> {
                val st = card.state
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(card.watch.displayName, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    when (st.status) {
                        ParlayStatus.WON -> Pill("CASHED", Palette.Win)
                        ParlayStatus.LOST -> Pill("BUSTED", Palette.Live)
                        else -> Unit
                    }
                }
                Text(st.summary, fontSize = 12.sp, color = Palette.Muted)
                Spacer(Modifier.height(4.dp))
                st.legs.forEach { LegRow(it) }
            }
            is BetCard -> {
                val st = card.state
                val color = when (st.status) {
                    LegStatus.WON, LegStatus.LIVE_WINNING -> Palette.Win
                    LegStatus.LOST -> Palette.Live
                    LegStatus.LIVE_LOSING -> Palette.Chase
                    else -> Palette.Muted
                }
                Text(st.label, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                card.game?.takeIf { it.state != GameState.PRE }?.let { Text("${it.scoreLine} · ${it.shortDetail}", fontSize = 12.sp, color = Palette.Muted, maxLines = 1) }
                Text(card.description, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
                val f = st.fraction
                if (f != null && !st.status.decided && st.status != LegStatus.PENDING) {
                    ProgressBar(f.toFloat(), color, Modifier.padding(top = 3.dp))
                    PaceText(st.projected, st.paceWinning)
                }
            }
        }
    }
}

// ---------------- dialogs ----------------

@Composable
private fun OpenDialog(initial: String, onGo: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { field.requestFocusWhenReady() }
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
        Column(Modifier.width(640.dp).clip(RoundedCornerShape(16.dp)).background(Palette.Panel).padding(24.dp)) {
            Text("Search, or enter a site or stream", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("A site or search words open in the browser; a stream link (.m3u8) plays; a playlist link (.m3u) adds its channels.", fontSize = 13.sp, color = Palette.Muted)
            Text("Typing is easier on your phone: on the phone website, use Open on TV.", fontSize = 13.sp, color = Palette.Muted)
            Spacer(Modifier.height(14.dp))
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = TextStyle(color = Palette.Text, fontSize = 20.sp),
                cursorBrush = SolidColor(Palette.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGo(text) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(field)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Palette.Bg)
                    .border(2.dp, Palette.Accent, RoundedCornerShape(10.dp))
                    .padding(14.dp),
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusButton("Go", { onGo(text) }, accent = Palette.Win)
                FocusButton("Cancel", onCancel)
            }
        }
    }
}

@Composable
private fun SavedDialog(saved: List<SavedSite>, onOpen: (SavedSite) -> Unit, onRemove: (String) -> Unit, onClose: () -> Unit) {
    val first = rememberInitialFocus()
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
        Column(Modifier.width(640.dp).clip(RoundedCornerShape(16.dp)).background(Palette.Panel).padding(24.dp)) {
            Text("Saved sites and streams", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            if (saved.isEmpty()) Text("Nothing saved yet. Open a page and press Save.", fontSize = 14.sp, color = Palette.Muted)
            LazyColumn(Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(saved, key = { it.url }) { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusButton(s.title.take(60), { onOpen(s) }, Modifier.weight(1f).let { if (s == saved.first()) it.focusRequester(first) else it })
                        FocusButton("Remove", { onRemove(s.url) }, accent = Palette.Live)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            FocusButton("Close", onClose, if (saved.isEmpty()) Modifier.focusRequester(first) else Modifier)
        }
    }
}
