/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.floating

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.LyricsState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.ui.components.AsyncImage
import com.metrolist.desktop.ui.components.MiniplayerProgress
import com.metrolist.desktop.ui.theme.MetrolistTheme
import com.metrolist.desktop.utils.ComposeTrayManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.floating_lyrics_title
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.lyrics.FloatingLyricsBarContent
import com.metrolist.shared.ui.components.lyrics.FloatingLyricsContent
import com.metrolist.shared.ui.components.lyrics.FloatingLyricsFrame
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.settings.SettingsPageId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.awt.Dimension
import java.awt.Rectangle
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import kotlin.math.ceil
import java.awt.Color as AwtColor
import java.awt.Window as AwtWindow

// Adapted from Metrolist Desktop's floating/FloatingLyricsWindow.kt, itself from the overlay
// window in lyrics-float Main.kt (912333d). It reads v14's player and lyrics state instead of
// its own lyrics engine and keeps its geometry in Settings.shared.

/**
 * The floating lyrics window: transparent, undecorated, always on top, not focusable and out
 * of the taskbar, resizable from every edge and corner. Hovering shows the control bar, which
 * is also the move handle, since the lyrics take drags and the wheel for scrolling. It sits in
 * the application scope next to the main window, so lyrics keep loading while the main window
 * is hidden to the tray, and shows while floating lyrics are on and a track is loaded (and
 * playing, when it hides while paused).
 */
@Composable
fun FloatingLyricsWindow() {
    val settings = Settings.shared
    val enabled = settings.floatingLyricsEnabled
    val track = PlayerState.currentTrack
    LaunchedEffect(enabled, track?.id, settings.lyricsProviderOrder, settings.lyricsEnabledProviders) {
        if (enabled && track != null) LyricsState.fetchLyrics(track)
    }
    // A pause only counts once it lasts, so skipping between songs does not flash the window.
    var pausedLongEnough by remember { mutableStateOf(false) }
    val playing = PlayerState.isPlaying
    LaunchedEffect(playing) {
        if (playing) {
            pausedLongEnough = false
        } else {
            delay(PAUSE_HIDE_DELAY_MS)
            pausedLongEnough = true
        }
    }
    if (!enabled || track == null || (settings.floatingLyricsHideWhenPaused && pausedLongEnough)) return

    val support = OverlayWindowSupport.current
    LaunchedEffect(support) {
        // Load JNA's native side before the first drag so the window does not lag behind the
        // cursor.
        withContext(Dispatchers.IO) { support.warmUp() }
    }

    val title = stringResource(Res.string.floating_lyrics_title)
    SwingWindow(
        create = {
            val bounds =
                resolveFloatingLyricsBounds(
                    savedX = settings.floatingLyricsX,
                    savedY = settings.floatingLyricsY,
                    savedWidth = settings.floatingLyricsWidth,
                    savedHeight = settings.floatingLyricsHeight,
                    screens = floatingLyricsScreens(),
                )
            ComposeWindow().apply {
                this.title = title
                // The type only applies before the window is displayable, so it is set here. Under
                // XWayland KWin still reports _NET_WM_WINDOW_TYPE_NORMAL, so the taskbar skip
                // states sent after mapping are what keep it out of the taskbar there.
                type = AwtWindow.Type.UTILITY
                isUndecorated = true
                isTransparent = true
                background = AwtColor(0, 0, 0, 0)
                isAlwaysOnTop = true
                isResizable = true
                focusableWindowState = false
                isAutoRequestFocus = false
                minimumSize = Dimension(FLOATING_LYRICS_MIN_WIDTH, FLOATING_LYRICS_MIN_HEIGHT)
                setBounds(bounds)
            }
        },
        dispose = ComposeWindow::dispose,
    ) {
        FloatingLyricsWindowContent(window, support)
    }
}

@Composable
private fun FloatingLyricsWindowContent(
    window: ComposeWindow,
    support: OverlayWindowSupport,
) {
    val settings = Settings.shared
    val scope = rememberCoroutineScope()
    var mappingSettled by remember { mutableStateOf(false) }

    // Mapping-time placement: keep overriding for a few frames because AWT/KWin re-place the
    // window while it is being mapped. The window manager also drops the skip states whenever
    // the window is hidden, and ignores requests until it manages the newly mapped window, so
    // repeat them over the first second.
    LaunchedEffect(window) {
        val target = window.location
        repeat(PLACEMENT_FRAMES) {
            window.setLocation(target)
            withFrameNanos { }
        }
        mappingSettled = true
        for (delayMs in longArrayOf(0, 150, 350, 500)) {
            delay(delayMs)
            if (window.isShowing) withContext(Dispatchers.IO) { support.hideFromTaskbar(window) }
        }
    }

    // Click pass-through removes the window's entire input region so XWayland sends pointer
    // events to the windows below. A window that is not showing has no X window to shape yet.
    val clickThrough = settings.floatingLyricsClickThrough && support.supportsClickThrough
    LaunchedEffect(window, clickThrough) {
        while (!window.isShowing) delay(SHOW_POLL_MS)
        support.setClickThrough(window, clickThrough)
    }

    // Automatic resizes must not replace the user's saved size or position.
    var manualBounds by remember(window) { mutableStateOf(window.bounds) }
    var appliedBounds by remember(window) { mutableStateOf(window.bounds) }
    var animatedTops by remember(window) { mutableStateOf<IntRange?>(null) }

    // The WM's interactive move/resize consumes the pointer release, so Compose's drag-end never
    // fires for native gestures. Persist geometry from AWT events instead, debounced, and only
    // once mapping has settled so the placement loop above is not recorded as a custom spot.
    DisposableEffect(window) {
        var persistJob: Job? = null
        val listener =
            object : ComponentAdapter() {
                override fun componentMoved(e: ComponentEvent) = persist()

                override fun componentResized(e: ComponentEvent) = persist()

                private fun persist() {
                    val actual = window.bounds
                    if (!mappingSettled || actual == appliedBounds) return
                    // The window manager can report an earlier animation step late. Anything off the
                    // animation's path is the user moving or resizing the window.
                    val lateStep =
                        animatedTops?.contains(actual.y) == true &&
                            actual.x == appliedBounds.x && actual.width == appliedBounds.width
                    if (lateStep) return
                    val auto = settings.floatingLyricsAutoHeight
                    manualBounds = if (auto) Rectangle(actual.x, actual.y, actual.width, manualBounds.height) else actual
                    appliedBounds = actual
                    persistJob?.cancel()
                    persistJob =
                        scope.launch {
                            delay(PERSIST_DEBOUNCE_MS)
                            if (!window.isShowing) return@launch
                            settings.floatingLyricsX = manualBounds.x
                            settings.floatingLyricsY = manualBounds.y
                            settings.floatingLyricsWidth = manualBounds.width
                            settings.floatingLyricsHeight = manualBounds.height
                        }
                }
            }
        window.addComponentListener(listener)
        onDispose {
            window.removeComponentListener(listener)
            persistJob?.cancel()
        }
    }

    // Reset from the settings page: put the window back at its default place and size.
    LaunchedEffect(window) {
        snapshotFlow {
            listOf(settings.floatingLyricsX, settings.floatingLyricsY, settings.floatingLyricsWidth, settings.floatingLyricsHeight)
        }.collect { saved ->
            if (saved.all { it == FLOATING_LYRICS_UNSET }) {
                manualBounds = resolveFloatingLyricsBounds(-1, -1, -1, -1, floatingLyricsScreens())
            }
        }
    }

    var hovered by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val interactive = (hovered || pressed) && !clickThrough
    val pinned = settings.floatingLyricsAlwaysShowControls && !clickThrough
    val lyrics = LyricsState.currentLyricsEntries
    val autoHeight = settings.floatingLyricsAutoHeight
    var preferredHeight by remember(autoHeight) { mutableStateOf<Dp?>(null) }
    val header = if (pinned) HEADER_INSET else 0.dp
    LaunchedEffect(mappingSettled, manualBounds, preferredHeight, header) {
        if (!mappingSettled) return@LaunchedEffect
        val target =
            preferredHeight?.let {
                val height = ceil((it + FOOTER_HEIGHT + header).value).toInt()
                fitFloatingLyricsHeight(manualBounds, height, floatingLyricsScreens())
            } ?: manualBounds
        val start = window.bounds
        val onlyHeightChanges = preferredHeight != null && start.x == target.x && start.width == target.width
        if (start == target || !onlyHeightChanges) {
            appliedBounds = target
            if (start != target) window.bounds = target
            return@LaunchedEffect
        }
        animatedTops = minOf(start.y, target.y)..maxOf(start.y, target.y)
        try {
            animateFloatingLyricsBounds(window, start, target) { appliedBounds = it }
        } finally {
            animatedTops = null
        }
    }
    val dragHandle = Modifier.windowDragHandle(window, support)
    MetrolistTheme(seedColor = UiState.seedColor) {
        val headerVisible = pinned || interactive
        val headerInset by animateDpAsState(if (headerVisible) HEADER_INSET else 0.dp, tween(150))
        FloatingLyricsFrame(
            barVisible = headerVisible,
            barAtTop = true,
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                // Keep a seek in progress active if the pointer crosses the window edge.
                                val inFooter = event.changes.any { it.position.y >= size.height - FOOTER_HEIGHT.toPx() }
                                pressed =
                                    event.changes.any { it.pressed } &&
                                    (pressed || (hovered && inFooter && event.type == PointerEventType.Press))
                                when (event.type) {
                                    PointerEventType.Enter -> hovered = true
                                    PointerEventType.Exit -> hovered = false
                                    else -> Unit
                                }
                            }
                        }
                    },
            content = {
                FloatingLyricsContent(
                    lyrics = lyrics,
                    songId = PlayerState.currentTrack?.id,
                    timingOffsetMs = LyricsState.currentLyricsOffsetMs,
                    isPlaying = PlayerState.isPlaying,
                    isLoading = LyricsState.isLyricsLoading,
                    currentPositionFlow = PlayerState.playbackPosition,
                    positionReader = PlayerState::currentMediaPositionMs,
                    onSeek = null,
                    onPreferredHeight = if (autoHeight) ({ preferredHeight = it }) else null,
                    contentPadding = PaddingValues(top = headerInset, bottom = FOOTER_HEIGHT),
                    // With nothing to scroll, the whole window moves it.
                    modifier = Modifier.fillMaxSize().then(if (lyrics.isEmpty()) dragHandle else Modifier),
                )
                FloatingPlaybackFooter(interactive, Modifier.align(Alignment.BottomCenter))
                if (!clickThrough) WindowResizeZones(window, support, autoHeight)
            },
            bar = {
                FloatingTrackHeader(
                    interactive = interactive,
                    dragHandle = dragHandle,
                    onLock = if (support.supportsClickThrough) ({ settings.floatingLyricsClickThrough = true }) else null,
                )
            },
        )
    }
}

/** Steps the window from [start] to [target] once per frame, reporting each size before it is applied. */
internal suspend fun animateFloatingLyricsBounds(
    window: AwtWindow,
    start: Rectangle,
    target: Rectangle,
    onStep: (Rectangle) -> Unit,
) {
    val startNanos = withFrameNanos { it }
    var progress = 0f
    while (progress < 1f) {
        val elapsedMs = (withFrameNanos { it } - startNanos) / 1_000_000f
        progress = (elapsedMs / HEIGHT_ANIMATION_MS).coerceIn(0f, 1f)
        val step = interpolateFloatingLyricsBounds(start, target, FastOutSlowInEasing.transform(progress))
        onStep(step)
        if (window.bounds != step) window.bounds = step
    }
    delay(RESIZE_SETTLE_MS)
    if (window.bounds != target) window.bounds = target
}

@Composable
private fun FloatingTrackHeader(
    interactive: Boolean,
    dragHandle: Modifier,
    onLock: (() -> Unit)?,
) {
    val settings = Settings.shared
    val foreground by animateColorAsState(if (interactive) Color.White else Color.White.copy(alpha = 0.78f))
    val track = PlayerState.currentTrack
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 4.dp),
    ) {
        val compact = maxWidth < 320.dp
        Row(
            modifier = Modifier.fillMaxWidth().height(HEADER_HEIGHT).then(dragHandle),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                url = PlayerState.currentArtworkUrl.orEmpty(),
                artworkPreview = PlayerState.artworkPreview,
                modifier = Modifier.size(30.dp),
                shape = RoundedCornerShape(7.dp),
                contentScale = if (settings.cropAlbumArt) ContentScale.Crop else ContentScale.Fit,
            )
            Spacer(Modifier.width(8.dp))
            FloatingLyricsBarContent(
                title = track?.title,
                artists = track?.artists,
                onOpenLyricsSettings = { openSettingsPage(SettingsPageId.LYRICS) },
                onOpenSettings = { openSettingsPage(SettingsPageId.FLOATING_LYRICS) },
                onLock = onLock,
                onHide = { settings.floatingLyricsEnabled = false },
                buttonSize = if (compact) 22.dp else 28.dp,
                contentColor = foreground,
                fillWidth = true,
                onSearchLyrics = {
                    ComposeTrayManager.showWindow()
                    if (LyricsState.providerSearch == null) LyricsState.showLyricsSearch = true
                },
            )
        }
    }
}

@Composable
private fun FloatingPlaybackFooter(
    interactive: Boolean,
    modifier: Modifier = Modifier,
) {
    val guest = ListenTogetherState.isListenTogetherGuest()
    val enabled = interactive && !guest
    val colors = MaterialTheme.colorScheme
    val accent = lerp(colors.primary, Color.White, 0.65f)
    val foreground by animateColorAsState(if (enabled) Color.White else Color.White.copy(alpha = 0.68f))
    val progress by animateColorAsState(if (enabled) accent else Color.White.copy(alpha = 0.68f))
    Row(
        modifier = modifier.fillMaxWidth().height(FOOTER_HEIGHT).padding(start = 10.dp, end = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FloatingPlaybackButtons(enabled, foreground, accent)
        Spacer(Modifier.width(8.dp))
        key(PlayerState.currentTrack?.id) {
            MiniplayerProgress(
                color = progress,
                enabled = enabled,
                modifier = Modifier.weight(1f),
                style = SliderStyle.SLIM,
                trackThicknessDp = 3f,
                showSlimThumb = enabled,
            )
        }
    }
}

@Composable
private fun FloatingPlaybackButtons(
    enabled: Boolean,
    foreground: Color,
    accent: Color,
) {
    val playing = PlayerState.isPlaying
    val skipColors =
        IconButtonDefaults.iconButtonColors(
            contentColor = foreground,
            disabledContentColor = if (enabled) foreground.copy(alpha = 0.38f) else foreground,
        )
    IconButton(
        onClick = { PlayerState.skipPrevious() },
        enabled = enabled && PlayerState.canSkipPrevious,
        colors = skipColors,
        modifier = Modifier.size(32.dp),
    ) {
        Icon(MetrolistIcons.Rounded.SkipPrevious, stringResource(Res.string.previous), Modifier.size(18.dp))
    }
    FilledIconButton(
        onClick = { PlayerState.togglePlay() },
        enabled = enabled,
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = accent,
                contentColor = Color.Black,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = foreground,
            ),
        modifier = Modifier.size(28.dp),
    ) {
        if (PlayerState.isPlaybackLoading) {
            val loading = stringResource(Res.string.loading)
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp).semantics { contentDescription = loading },
                color = if (enabled) Color.Black else foreground,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                if (playing) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                stringResource(if (playing) Res.string.pause else Res.string.play),
                Modifier.size(18.dp),
            )
        }
    }
    IconButton(
        onClick = { PlayerState.skipNext() },
        enabled = enabled,
        colors = skipColors,
        modifier = Modifier.size(32.dp),
    ) {
        Icon(MetrolistIcons.Rounded.SkipNext, stringResource(Res.string.next), Modifier.size(18.dp))
    }
}

/** Brings the main window back from the tray, open on [page] of the settings. */
private fun openSettingsPage(page: SettingsPageId) {
    UiState.selectedSettingsPage = page
    UiState.showSettings = true
    ComposeTrayManager.showWindow()
}

private val HEADER_HEIGHT = 36.dp
private val FOOTER_HEIGHT = 40.dp
private val HEADER_INSET = HEADER_HEIGHT + 12.dp
private const val PAUSE_HIDE_DELAY_MS = 1_500L
private const val PLACEMENT_FRAMES = 5
private const val SHOW_POLL_MS = 50L
private const val PERSIST_DEBOUNCE_MS = 500L
private const val HEIGHT_ANIMATION_MS = 320f
private const val RESIZE_SETTLE_MS = 100L
