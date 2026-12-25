package eu.kanade.presentation.watch

import android.app.Activity
import android.content.pm.ActivityInfo
import android.util.TypedValue
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import eu.kanade.tachiyomi.data.watch.EggikuWatchPlayer
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import eu.kanade.tachiyomi.data.watch.EggikuWatchStreams
import eu.kanade.tachiyomi.data.watch.JfItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

/**
 * Eggiku Watch: the video, drawn over every screen. Full screen with the controls, or a small floating
 * window (the mini player) you can drag to any corner while you keep using the app. The same video view
 * is kept between the two, so switching never restarts or stutters the video.
 */
@OptIn(UnstableApi::class)
@Composable
fun EggikuWatchPlayerHost() {
    val mode by EggikuWatchPlayer.mode.collectAsState()
    val now by EggikuWatchPlayer.now.collectAsState()
    val pipFlag by EggikuWatchPlayer.inPictureInPicture.collectAsState()
    // The screen is rebuilt when it shrinks to picture-in-picture, so also ask the window itself
    val hostActivity = LocalContext.current as? Activity
    val inPip = pipFlag || hostActivity?.isInPictureInPictureMode == true
    if (mode == EggikuWatchPlayer.Mode.HIDDEN || now == null) return
    val context = LocalContext.current
    val player = remember { EggikuWatchPlayer.player(context) }
    val full = mode == EggikuWatchPlayer.Mode.FULL || inPip

    val motion = LocalEggikuMotion.current
    val target = if (full) 1f else 0f
    // PiP already has a system transition. Start at the right endpoint on window recreation too.
    val expansion = remember(inPip) { Animatable(target) }
    var immersive by remember(inPip) { mutableStateOf(full && !inPip) }
    LaunchedEffect(full, inPip, motion) {
        if (inPip || motion.still || motion.reduceMotion || expansion.value == target) {
            expansion.snapTo(target)
        } else {
            expansion.animateTo(target, motion.tween(if (full) 300 else 260))
        }
        // Requesting rotation mid-flight can recreate the activity and cut the animation short.
        immersive = full && !inPip
    }
    FullScreenWindow(immersive)
    BackHandler(enabled = full && !inPip) { EggikuWatchPlayer.minimize() }

    var videoSize by remember(player) { mutableStateOf(player.videoSize) }
    // The screen only stays on while something is playing, not while it's paused or finished
    var awake by remember(player) { mutableStateOf(player.wantsScreen) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(size: VideoSize) {
                videoSize = size
            }

            override fun onEvents(player: Player, events: Player.Events) {
                awake = player.wantsScreen
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    // KMK -->
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
    val subtitleSize by preferences.subtitleSize().collectPrefAsState()
    val subtitleLook by preferences.subtitleLook().collectPrefAsState()
    // KMK <--
    val aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height.coerceAtLeast(1)
    var corner by rememberSaveable { mutableIntStateOf(3) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val bars = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.safeDrawing)
        val viewport = with(density) {
            WatchViewport(
                width = constraints.maxWidth.coerceAtLeast(1),
                height = constraints.maxHeight.coerceAtLeast(1),
                left = bars.getLeft(this, direction) + 12.dp.roundToPx(),
                top = bars.getTop(this) + 64.dp.roundToPx(),
                right = bars.getRight(this, direction) + 12.dp.roundToPx(),
                bottom = bars.getBottom(this) + 104.dp.roundToPx(),
                preferredWidth = (if (maxWidth > 600.dp) 300.dp else 208.dp).roundToPx(),
                rtl = direction == LayoutDirection.Rtl,
            )
        }
        val scope = rememberCoroutineScope()
        var drag by remember(constraints, direction) { mutableStateOf(Offset.Zero) }
        var settle by remember(constraints, direction) { mutableStateOf<Job?>(null) }
        val miniDrag = if (full) {
            Modifier
        } else {
            Modifier.pointerInput(viewport, motion) {
                fun settleAt(next: Int) {
                    // Rebase in the same frame as the corner change, even if a previous spring is moving.
                    drag += Offset(
                        (viewport.x(corner) - viewport.x(next)).toFloat(),
                        (viewport.y(corner) - viewport.y(next)).toFloat(),
                    )
                    corner = next
                    settle?.cancel()
                    if (motion.still || motion.reduceMotion) {
                        drag = Offset.Zero
                    } else {
                        settle = scope.launch {
                            animate(Offset.VectorConverter, drag, Offset.Zero, animationSpec = motion.spring()) { value, _ ->
                                drag = value
                            }
                        }
                    }
                }
                detectDragGestures(
                    onDragStart = { settle?.cancel() },
                    onDrag = { change, amount ->
                        change.consume()
                        drag += amount
                    },
                    onDragCancel = { settleAt(corner) },
                    onDragEnd = {
                        val x = viewport.x(corner) + drag.x
                        val y = viewport.y(corner) + drag.y
                        if (viewport.pastBottom(y, 80.dp.toPx())) {
                            EggikuWatchPlayer.close()
                        } else {
                            settleAt(viewport.nearest(x, y))
                        }
                    },
                )
            }
        }

        // Animate the window around a single, consistently measured Media3 surface. Position reads
        // happen at placement, so dragging doesn't recompose or remeasure the controls.
        Box(
            Modifier
                .align(AbsoluteAlignment.TopLeft)
                .absoluteOffset {
                    val remaining = 1f - expansion.value
                    IntOffset(
                        ((viewport.x(corner) + drag.x) * remaining).roundToInt(),
                        ((viewport.y(corner) + drag.y) * remaining).roundToInt(),
                    )
                }
                .layout { measurable, _ ->
                    val w = viewport.frameWidth(expansion.value)
                    val h = viewport.frameHeight(expansion.value)
                    val child = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) { child.place(0, 0) }
                }
                .graphicsLayer {
                    clip = true
                    shape = RoundedCornerShape(14.dp * (1f - expansion.value))
                }
                .background(Color.Black)
                .then(miniDrag),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        setKeepContentOnPlayerReset(true)
                        setEnableComposeSurfaceSyncWorkaround(true)
                        this.player = player
                    }
                },
                update = { view ->
                    if (view.player !== player) view.player = player
                    view.keepScreenOn = awake
                    // KMK -->
                    view.subtitleView?.let { EggikuSubtitleLook.of(subtitleLook).applyTo(it, subtitleSize) }
                    // KMK <--
                    // Subtitles are too small to read in the mini player
                    view.subtitleView?.visibility = if (full) android.view.View.VISIBLE else android.view.View.GONE
                },
                onRelease = { view -> view.player = null },
                modifier = Modifier.layout { measurable, bounds ->
                    val surface = measurable.measure(Constraints.fixed(viewport.width, viewport.height))
                    val w = bounds.maxWidth
                    val h = bounds.maxHeight
                    val scale = viewport.videoScale(w, h, aspect)
                    layout(w, h) {
                        surface.placeWithLayer((w - viewport.width) / 2, (h - viewport.height) / 2) {
                            scaleX = scale
                            scaleY = scale
                        }
                    }
                },
            )
            if (!full) {
                Box(Modifier.graphicsLayer { alpha = (1f - expansion.value * 3f).coerceIn(0f, 1f) }) {
                    MiniControls(player)
                }
            }
        }
        // Keep full controls measured at their final size, so text and buttons never reflow in flight.
        if (full && !inPip) {
            Box(Modifier.graphicsLayer { alpha = ((expansion.value - 0.7f) / 0.3f).coerceIn(0f, 1f) }) {
                FullControls(player)
            }
        }
    }
}

private val Player.wantsScreen: Boolean
    get() = playWhenReady && (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)

/** Hides the status and navigation bars and turns the phone sideways while the video is full screen */
@Composable
private fun FullScreenWindow(active: Boolean) {
    val view = LocalView.current
    val activity = LocalContext.current as? Activity ?: return
    // Preserve the original choice across the configuration change caused by going full screen.
    val before = rememberSaveable { activity.requestedOrientation }
    DisposableEffect(active) {
        if (!active) return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            // The new activity inherits this request. Undoing it here would trigger a second rotation.
            if (!activity.isChangingConfigurations) {
                controller.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = before
            }
        }
    }
}

/** Media3 delivers pause, seek, end and buffering immediately. Only the playhead needs a clock. */
@Composable
private fun rememberPlayerTick(player: Player, controlsVisible: Boolean = true): PlayerTick {
    val tick = remember(player) { PlayerTick(player) }
    DisposableEffect(player) {
        player.addListener(tick)
        onDispose { player.removeListener(tick) }
    }
    LaunchedEffect(player, tick.playing, controlsVisible) {
        while (player.isPlaying) {
            tick.position = player.currentPosition
            delay(if (controlsVisible) 250L else 1_000L)
        }
    }
    return tick
}

private class PlayerTick(player: Player) : Player.Listener {
    var position by mutableLongStateOf(player.currentPosition)
    var duration by mutableLongStateOf(player.duration.coerceAtLeast(0L))
    var playing by mutableStateOf(player.isPlaying)
    var playWhenReady by mutableStateOf(player.playWhenReady)
    var buffering by mutableStateOf(player.playbackState == Player.STATE_BUFFERING)
    var ended by mutableStateOf(player.playbackState == Player.STATE_ENDED)

    override fun onEvents(player: Player, events: Player.Events) {
        position = player.currentPosition
        duration = player.duration.coerceAtLeast(0L)
        playing = player.isPlaying
        playWhenReady = player.playWhenReady
        buffering = player.playbackState == Player.STATE_BUFFERING
        ended = player.playbackState == Player.STATE_ENDED
    }
}

@Composable
private fun MiniControls(player: Player) {
    val tick = rememberPlayerTick(player, controlsVisible = false)
    val loading by EggikuWatchPlayer.loading.collectAsState()
    Box(
        Modifier
            .fillMaxSize()
            .clickable { EggikuWatchPlayer.expand() },
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.18f)),
        )
        if (loading || tick.buffering) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp),
            )
        }
        Row(Modifier.align(Alignment.TopEnd)) {
            IconButton(onClick = EggikuWatchPlayer::togglePlay, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = if (tick.playWhenReady && !tick.ended) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(if (tick.playWhenReady && !tick.ended) KMR.strings.watch_pause else KMR.strings.watch_play),
                    tint = Color.White,
                )
            }
            IconButton(onClick = EggikuWatchPlayer::close, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(KMR.strings.watch_close), tint = Color.White)
            }
        }
        LinearProgressIndicator(
            progress = { if (tick.duration > 0) tick.position.toFloat() / tick.duration else 0f },
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.White.copy(alpha = 0.25f),
            drawStopIndicator = {},
            gapSize = 0.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(3.dp),
        )
    }
}

@Composable
private fun FullControls(player: Player) {
    val context = LocalContext.current
    val now by EggikuWatchPlayer.now.collectAsState()
    val loading by EggikuWatchPlayer.loading.collectAsState()
    val current = now ?: return
    val motion = LocalEggikuMotion.current
    var visible by remember { mutableStateOf(true) }
    val tick = rememberPlayerTick(player, visible)
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val upNext by EggikuWatchPlayer.upNext.collectAsState()
    // The menu behind the ⋯ button. The page is kept while the panel slides away.
    var panelOpen by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(PlayerPage.MENU) }
    var seeking by remember { mutableStateOf<Long?>(null) }
    // Where you were before a big jump on the timeline, so it can be undone
    var undoTo by remember(current.item.id) { mutableStateOf<Long?>(null) }
    val activity = context as? Activity

    // Controls fade away after a few seconds of playing untouched
    LaunchedEffect(visible, lastTouch, tick.playing, seeking == null, panelOpen) {
        if (visible && tick.playing && seeking == null && !panelOpen) {
            delay(3_500)
            visible = false
        }
    }
    fun touched() {
        lastTouch = System.currentTimeMillis()
    }
    // KMK -->
    // The sheet you're on is ready before you touch the timeline
    val previews = current.previews
    if (previews != null && visible) {
        val sheet = previews.spot(tick.position).sheet
        LaunchedEffect(previews, sheet) { loadPreviewSheet(context, previews, sheet) }
    }
    // Unfolded there's room for a bigger one
    val previewWidth = if (LocalConfiguration.current.smallestScreenWidthDp >= 600) 300.dp else 208.dp
    // The buttons in the middle make room for the picture
    val middle by animateFloatAsState(if (seeking != null && previews != null) 0f else 1f, motion.tween(120), label = "playerMiddle")
    // KMK <--
    // A finished video shows its controls instead of a black screen
    LaunchedEffect(tick.ended) { if (tick.ended) visible = true }
    LaunchedEffect(undoTo) {
        if (undoTo != null) {
            delay(UNDO_MS)
            undoTo = null
        }
    }

    val intro = current.intro
    val inIntro by remember(tick, intro) {
        derivedStateOf { intro != null && tick.position in intro.startMs until (intro.endMs - 1_000) }
    }
    val outro = current.outro
    val nearEnd by remember(tick, outro, current.next) {
        derivedStateOf {
            current.next != null && tick.duration > 0 &&
                ((outro != null && tick.position >= outro.startMs) || tick.duration - tick.position < 90_000)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Taps answer right away (no waiting to see if a second tap comes). A quick second tap
                // on the same side goes back or ahead 10 seconds.
                var lastTapAt = 0L
                var lastTapLeft = false
                detectTapGestures(
                    onTap = { spot ->
                        val now = System.currentTimeMillis()
                        val left = spot.x < size.width / 2f
                        if (now - lastTapAt < 320 && left == lastTapLeft) {
                            if (left) player.seekBack() else player.seekForward()
                            visible = true
                        } else {
                            visible = !visible
                            lastTapLeft = left
                        }
                        lastTapAt = now
                        touched()
                    },
                )
            },
    ) {
        if (loading || (tick.buffering && !visible)) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.align(Alignment.Center))
        }

        current.error?.let { error ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(20.dp),
            ) {
                Text(stringResource(KMR.strings.watch_error_title), color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    text = stringResource(KMR.strings.watch_error_body, error),
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { EggikuWatchPlayer.reload(context) }) { Text(stringResource(KMR.strings.watch_retry)) }
                    TextButton(onClick = EggikuWatchPlayer::close) { Text(stringResource(KMR.strings.watch_close)) }
                }
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(motion.tween(150)),
            exit = fadeOut(motion.tween(250)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                // Top: shrink, title and the ⋯ menu
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    IconButton(onClick = EggikuWatchPlayer::minimize) {
                        Icon(Icons.Filled.ExpandMore, stringResource(KMR.strings.watch_minimize), tint = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = current.item.name,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = if (current.item.isEpisode) {
                            listOfNotNull(current.item.seriesName, current.item.episodeTag).joinToString(" · ")
                        } else {
                            current.item.productionYear?.toString().orEmpty()
                        }
                        if (sub.isNotBlank()) {
                            Text(sub, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    }
                    // Unfolded, the inner camera sits near the end of this row: keep the title clear of it
                    if (LocalConfiguration.current.smallestScreenWidthDp >= 600) {
                        Spacer(Modifier.width(160.dp))
                    }
                    IconButton(
                        onClick = {
                            panel = PlayerPage.MENU
                            panelOpen = true
                        },
                    ) {
                        Icon(Icons.Filled.MoreHoriz, stringResource(KMR.strings.watch_options), tint = Color.White)
                    }
                }

                // Middle: back 10, play/pause, ahead 10. The next-episode card takes this spot.
                if (upNext == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                        modifier = Modifier.align(Alignment.Center).graphicsLayer { alpha = middle },
                    ) {
                        IconButton(onClick = {
                            player.seekBack()
                            touched()
                        }, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Filled.Replay10, stringResource(KMR.strings.watch_back_10), tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(76.dp)) {
                            if (tick.buffering || loading) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.fillMaxSize())
                            }
                            IconButton(
                                onClick = {
                                    EggikuWatchPlayer.togglePlay()
                                    touched()
                                },
                                modifier = Modifier
                                    .size(68.dp)
                                    .background(Color.White.copy(alpha = 0.16f), CircleShape),
                            ) {
                                Icon(
                                    imageVector = when {
                                        tick.ended -> Icons.Filled.Replay
                                        tick.playWhenReady -> Icons.Filled.Pause
                                        else -> Icons.Filled.PlayArrow
                                    },
                                    contentDescription = stringResource(if (tick.playWhenReady && !tick.ended) KMR.strings.watch_pause else KMR.strings.watch_play),
                                    tint = Color.White,
                                    modifier = Modifier.size(44.dp),
                                )
                            }
                        }
                        IconButton(onClick = {
                            player.seekForward()
                            touched()
                        }, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Filled.Forward10, stringResource(KMR.strings.watch_ahead_10), tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                    }
                }

                // Bottom: the timeline with the intro marked on it
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    WatchSeekBar(
                        position = { tick.position },
                        duration = tick.duration,
                        intro = intro,
                        onDrag = {
                            seeking = it
                            touched()
                        },
                        onSeek = { target ->
                            val from = player.currentPosition
                            player.seekTo(target)
                            undoTo = from.takeIf { abs(target - from) >= BIG_JUMP_MS }
                            touched()
                        },
                        // KMK -->
                        preview = previews?.let { sheets -> { moment -> WatchPreview(sheets, moment, width = previewWidth) } },
                        // KMK <--
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val position = seeking ?: tick.position
                        Text(
                            text = remember(position / 1000, tick.duration) {
                                formatTime(position) + " / " + formatTime(tick.duration)
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.weight(1f))
                        if (current.transcoding) {
                            Text(
                                stringResource(KMR.strings.watch_converting),
                                color = Color.White.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        if (current.next != null) {
                            TextButton(onClick = { EggikuWatchPlayer.playNext(context) }) {
                                Icon(Icons.Filled.SkipNext, null, tint = Color.White)
                                Text(stringResource(KMR.strings.watch_next_episode), color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Skip intro / Next episode pills stay up even with the controls hidden
        val pill: (@Composable () -> Unit)? = when {
            inIntro && !Injekt.get<EggikuWatchPreferences>().autoSkipIntro().get() -> {
                { PillButton(stringResource(KMR.strings.watch_skip_intro), EggikuWatchPlayer::skipIntro) }
            }
            nearEnd && upNext == null -> {
                { PillButton(stringResource(KMR.strings.watch_next_episode)) { EggikuWatchPlayer.playNext(context) } }
            }
            else -> null
        }
        if (pill != null) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 24.dp, bottom = if (visible) 96.dp else 32.dp),
            ) { pill() }
        }

        val back = undoTo
        if (back != null && upNext == null) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 24.dp, bottom = if (visible) 96.dp else 32.dp),
            ) {
                PillButton(stringResource(KMR.strings.watch_undo_jump, formatTime(back))) {
                    player.seekTo(back)
                    undoTo = null
                    touched()
                }
            }
        }

        val next = current.next
        val left = upNext
        if (left != null && next != null) {
            UpNextCard(
                next = next,
                seconds = left,
                onPlay = { EggikuWatchPlayer.playNext(context) },
                onStay = EggikuWatchPlayer::cancelUpNext,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        AnimatedVisibility(
            visible = panelOpen,
            enter = fadeIn(motion.tween(160)),
            exit = fadeOut(motion.tween(160)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val slide = if (motion.reduceMotion) {
                Modifier
            } else {
                Modifier.animateEnterExit(
                    enter = slideInHorizontally(motion.tween(220)) { it },
                    exit = slideOutHorizontally(motion.tween(180)) { it },
                )
            }
            val close = { panelOpen = false }
            when (panel) {
                PlayerPage.MENU -> OptionsPanel(
                    activity = activity,
                    slide = slide,
                    onOpen = { panel = it },
                    onDismiss = close,
                )
                PlayerPage.TRACKS -> TracksPanel(player, slide, onBack = { panel = PlayerPage.MENU }, onDismiss = close)
                PlayerPage.QUALITY -> QualityPanel(
                    slide = slide,
                    onPick = {
                        close()
                        EggikuWatchPlayer.reload(context)
                    },
                    onBack = { panel = PlayerPage.MENU },
                    onDismiss = close,
                )
                PlayerPage.SPEED -> SpeedPanel(slide, onBack = { panel = PlayerPage.MENU }, onDismiss = close)
                // KMK -->
                PlayerPage.SUBTITLES -> SubtitleLookPanel(slide, onBack = { panel = PlayerPage.MENU }, onDismiss = close)
                // KMK <--
            }
        }
    }
}

/** What the ⋯ menu can show */
private enum class PlayerPage { MENU, TRACKS, QUALITY, SPEED, SUBTITLES }

/** Jumps at least this long offer a way back */
private const val BIG_JUMP_MS = 30_000L
private const val UNDO_MS = 8_000L

/** Shown when an episode ends: the next one starts by itself unless you stay */
@Composable
private fun UpNextCard(next: JfItem, seconds: Int, onPlay: () -> Unit, onStay: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .padding(24.dp)
            .widthIn(max = 420.dp)
            .background(PlayerLook.Panel, RoundedCornerShape(28.dp))
            // Taps on the card stay on the card
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(horizontal = 28.dp, vertical = 22.dp),
    ) {
        Text(
            pluralStringResource(KMR.plurals.watch_up_next_in, seconds, seconds),
            color = PlayerLook.Faint,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            listOfNotNull(next.episodeTag, next.name).joinToString(" · "),
            color = PlayerLook.Text,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            TextButton(onClick = onStay) { Text(stringResource(KMR.strings.watch_stay_here), color = PlayerLook.Text) }
            PillButton(stringResource(KMR.strings.watch_play_now), onPlay)
        }
    }
}

@Composable
private fun PillButton(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White,
        contentColor = Color.Black,
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}

internal fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

/** The player's panels: dark like the video, with the theme's color for what's picked */
private object PlayerLook {
    val Panel = Color(0xF0141416)
    val Text = Color.White
    val Faint = Color.White.copy(alpha = 0.62f)
    val Selected = Color.White.copy(alpha = 0.12f)
}

/**
 * A panel that slides in from the side of the video for audio, subtitles and quality. Part of the
 * player, so it matches it, scrolls on short landscape screens, and never covers the whole video.
 */
@Composable
private fun PlayerPanel(
    title: String,
    slide: Modifier,
    onDismiss: () -> Unit,
    /** Back to the ⋯ menu, from one of its pages */
    onBack: (() -> Unit)? = null,
    // KMK -->
    /** Stays put above the part that scrolls */
    pinned: @Composable ColumnScope.() -> Unit = {},
    // KMK <--
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onBack ?: onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
    ) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                // The limit comes first, or the panel takes most of a wide screen anyway
                .widthIn(max = 400.dp)
                .fillMaxWidth(0.9f)
                .then(slide)
                .background(PlayerLook.Panel, RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp))
                // Taps inside the panel stay in the panel
                .pointerInput(Unit) { detectTapGestures { } }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = if (onBack != null) 8.dp else 20.dp, end = 8.dp),
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(KMR.strings.watch_options), tint = PlayerLook.Text)
                    }
                }
                Text(
                    title,
                    color = PlayerLook.Text,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, stringResource(KMR.strings.watch_close), tint = PlayerLook.Text)
                }
            }
            // KMK -->
            pinned()
            // KMK <--
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun PanelHeading(text: String) {
    Text(
        text.uppercase(Locale.getDefault()),
        color = PlayerLook.Faint,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun PanelRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) PlayerLook.Selected else Color.Transparent)
            .clickable(onClick = onClick)
            .height(52.dp)
            .padding(horizontal = 12.dp),
    ) {
        Text(
            label,
            color = PlayerLook.Text,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}

/** Everything that isn't play, pause or the timeline, tucked behind one button */
@Composable
private fun OptionsPanel(activity: Activity?, slide: Modifier, onOpen: (PlayerPage) -> Unit, onDismiss: () -> Unit) {
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
    val speed by EggikuWatchPlayer.speed.collectAsState()
    val original = stringResource(KMR.strings.watch_quality_original)
    PlayerPanel(stringResource(KMR.strings.watch_options), slide, onDismiss) {
        MenuRow(Icons.Filled.Subtitles, stringResource(KMR.strings.watch_tracks)) { onOpen(PlayerPage.TRACKS) }
        // KMK -->
        val look by preferences.subtitleLook().collectPrefAsState()
        MenuRow(Icons.Filled.FormatSize, stringResource(KMR.strings.watch_sub_title), stringResource(EggikuSubtitleLook.of(look).label)) {
            onOpen(PlayerPage.SUBTITLES)
        }
        // KMK <--
        MenuRow(
            Icons.Filled.HighQuality,
            stringResource(KMR.strings.watch_quality),
            QUALITIES.firstOrNull { it.first == preferences.maxBitrate().get() }?.second ?: original,
        ) { onOpen(PlayerPage.QUALITY) }
        MenuRow(Icons.Filled.Speed, stringResource(KMR.strings.watch_speed), speedLabel(speed)) { onOpen(PlayerPage.SPEED) }
        if (activity != null) {
            MenuRow(Icons.Filled.PictureInPictureAlt, stringResource(KMR.strings.watch_pip)) {
                onDismiss()
                EggikuWatchPip.enter(activity)
            }
            // Android ignores this on big screens, where turning the phone does it instead
            if (LocalConfiguration.current.smallestScreenWidthDp < 600) {
                MenuRow(Icons.Filled.ScreenRotation, stringResource(KMR.strings.watch_rotate)) {
                    onDismiss()
                    activity.requestedOrientation =
                        if (activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, value: String? = null, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .height(56.dp)
            .padding(horizontal = 12.dp),
    ) {
        Icon(icon, null, tint = PlayerLook.Text, modifier = Modifier.size(24.dp))
        Text(label, color = PlayerLook.Text, maxLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
        if (value != null) Text(value, color = PlayerLook.Faint, maxLines = 1, style = MaterialTheme.typography.bodySmall)
    }
}

private fun speedLabel(speed: Float): String = (if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()) + "×"

@Composable
private fun SpeedPanel(slide: Modifier, onBack: () -> Unit, onDismiss: () -> Unit) {
    val speed by EggikuWatchPlayer.speed.collectAsState()
    PlayerPanel(stringResource(KMR.strings.watch_speed), slide, onDismiss, onBack) {
        Text(
            stringResource(KMR.strings.watch_speed_hint),
            color = PlayerLook.Faint,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        )
        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { option ->
            PanelRow(speedLabel(option), option == speed) {
                EggikuWatchPlayer.setSpeed(option)
                onDismiss()
            }
        }
    }
}

/** Size and look of the subtitles, with a line to see it on. Stays open, so you can try a few. */
@OptIn(UnstableApi::class)
@Composable
private fun SubtitleLookPanel(slide: Modifier, onBack: () -> Unit, onDismiss: () -> Unit) {
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
    val size by preferences.subtitleSize().collectPrefAsState()
    val look by preferences.subtitleLook().collectPrefAsState()
    val current = EggikuSubtitleLook.of(look)
    val sample = stringResource(KMR.strings.watch_sub_sample)
    PlayerPanel(
        stringResource(KMR.strings.watch_sub_title),
        slide,
        onDismiss,
        onBack,
        pinned = {
            AndroidView(
                factory = { SubtitleView(it) },
                update = { view ->
                    current.applyTo(view, size)
                    view.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 16f * EggikuSubtitleLook.phoneScale(view.context) * size / 100f)
                    view.setCues(listOf(Cue.Builder().setText(sample).build()))
                },
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF6E8CA8), Color(0xFFD9B38C)))),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                EggikuSubtitleLook.SIZES.forEach { (percent, label) ->
                    val picked = percent == size
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(if (picked) Color.White else PlayerLook.Selected)
                            .selectable(selected = picked, role = Role.RadioButton) { preferences.subtitleSize().set(percent) },
                    ) {
                        Text(
                            stringResource(label),
                            color = if (picked) Color.Black else PlayerLook.Text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
    ) {
        EggikuSubtitleLook.entries.forEach { option ->
            PanelRow(stringResource(option.label), option == current) { preferences.subtitleLook().set(option.name) }
        }
    }
}

/** Audio and subtitle picker, from the tracks inside the video */
@OptIn(UnstableApi::class)
@Composable
private fun TracksPanel(player: Player, slide: Modifier, onBack: () -> Unit, onDismiss: () -> Unit) {
    val tracks = remember { player.currentTracks }
    val audio = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    val text = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
    val subtitlesOff = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
        text.none { it.isSelected }

    // KMK -->
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
    // KMK <--

    fun pick(group: Tracks.Group, index: Int) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(group.type, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
            .build()
        // KMK -->
        // Remembered for the next shows too, like the pickers on the title page
        val language = EggikuWatchStreams.normalize(group.getTrackFormat(index).language).orEmpty()
        when (group.type) {
            C.TRACK_TYPE_AUDIO -> preferences.audioLanguage().set(language)
            C.TRACK_TYPE_TEXT -> preferences.subtitleChoice().set(language)
        }
        // KMK <--
        onDismiss()
    }

    PlayerPanel(stringResource(KMR.strings.watch_tracks), slide, onDismiss, onBack) {
        PanelHeading(stringResource(KMR.strings.watch_audio))
        audio.forEach { group ->
            for (i in 0 until group.length) {
                PanelRow(trackLabel(group, i), group.isTrackSelected(i)) { pick(group, i) }
            }
        }
        PanelHeading(stringResource(KMR.strings.watch_subtitles))
        PanelRow(stringResource(KMR.strings.watch_subtitles_off), subtitlesOff) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            // KMK -->
            preferences.subtitleChoice().set(EggikuWatchStreams.SUBTITLES_OFF)
            // KMK <--
            onDismiss()
        }
        text.forEach { group ->
            for (i in 0 until group.length) {
                PanelRow(trackLabel(group, i), !subtitlesOff && group.isTrackSelected(i)) { pick(group, i) }
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun trackLabel(group: Tracks.Group, index: Int): String {
    val format = group.getTrackFormat(index)
    val language = format.language?.let { Locale.forLanguageTag(it).displayLanguage }?.takeIf { it.isNotBlank() }
    val channels = if (format.channelCount > 0) {
        when (format.channelCount) {
            1 -> "Mono"
            2 -> "Stereo"
            6 -> "5.1"
            8 -> "7.1"
            else -> "${format.channelCount}ch"
        }
    } else {
        null
    }
    return listOfNotNull(format.label, language, channels).distinct().joinToString(" · ").ifBlank { "Track ${index + 1}" }
}

private val QUALITIES = listOf(
    20_000_000 to "20 Mbps · 1080p",
    10_000_000 to "10 Mbps · 1080p",
    6_000_000 to "6 Mbps · 720p",
    3_000_000 to "3 Mbps · 720p",
    1_500_000 to "1.5 Mbps · 480p",
)

/** Original quality plays the file as it is; lower ones ask the PC to shrink it for slow connections */
@Composable
private fun QualityPanel(slide: Modifier, onPick: () -> Unit, onBack: () -> Unit, onDismiss: () -> Unit) {
    val preferences = remember { Injekt.get<EggikuWatchPreferences>() }
    val current = preferences.maxBitrate().get()
    val options = listOf(0 to stringResource(KMR.strings.watch_quality_original)) + QUALITIES
    PlayerPanel(stringResource(KMR.strings.watch_quality), slide, onDismiss, onBack) {
        Text(
            stringResource(KMR.strings.watch_quality_hint),
            color = PlayerLook.Faint,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        )
        options.forEach { (bitrate, label) ->
            PanelRow(label, bitrate == current) {
                if (bitrate != current) {
                    preferences.maxBitrate().set(bitrate)
                    onPick()
                } else {
                    onDismiss()
                }
            }
        }
    }
}
// KMK <--
