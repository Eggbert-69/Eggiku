package eu.kanade.presentation.reader.music

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.music.rememberMusicTint
import eu.kanade.tachiyomi.data.music.EggikuMusic
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.GlassDefaults
import tachiyomi.presentation.core.components.material.Icon
import tachiyomi.presentation.core.components.material.IconButton
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.abs

// KMK -->

/** Where the reader's mini player is: hidden, the full capsule, or shrunk to the music note */
enum class MiniPlayerForm { HIDDEN, EXPANDED, COLLAPSED }

private fun View.tick() {
    performHapticFeedback(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        },
    )
}

/**
 * Eggiku: the reader's floating music player. Everything moves through graphicsLayer
 * (translation, scale, alpha) so animating never re-lays out or recomposes per frame.
 */
@Composable
fun EggikuMiniPlayer(
    nowPlaying: EggikuMusic.NowPlaying?,
    form: MiniPlayerForm,
    playlistName: String?,
    bounce: Boolean,
    onCollapse: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    // KMK -->
    position: String = "BOTTOM_CENTER",
    tintFallback: Color? = null,
    onOpenPlayer: () -> Unit = {},
    onMove: (String) -> Unit = {},
    // KMK <--
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val slideDistance = with(density) { 96.dp.toPx() }
    // KMK -->
    val atTop = position.startsWith("TOP")
    val side = position.substringAfter('_', "CENTER")
    val towardStart = side == "START"
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val motion = LocalEggikuMotion.current
    val animateMovement = !motion.reduceMotion && !motion.still
    val scope = rememberCoroutineScope()
    var availableWidth by remember { mutableIntStateOf(0) }
    var moving by remember { mutableStateOf(false) }
    var capsuleCenter by remember { mutableStateOf(Offset.Zero) }
    var drag by remember(position) { mutableStateOf(Offset.Zero) }
    var release by remember(position) { mutableStateOf<Job?>(null) }
    fun releaseDrag(destination: Offset = Offset.Zero) {
        release?.cancel()
        if (!animateMovement || drag == Offset.Zero) {
            drag = Offset.Zero
            return
        }
        release = scope.launch {
            val spec = if (destination == Offset.Zero) motion.spring<Offset>() else motion.tween<Offset>(110)
            animate(Offset.VectorConverter, drag, destination, animationSpec = spec) { value, _ -> drag = value }
            drag = Offset.Zero
        }
    }
    // KMK <--

    // Both shapes follow one reversible animation. A tap during collapse starts at the current
    // fraction, without a second entrance delay or an abrupt change of position.
    val visibility = remember { Animatable(0f) }
    val collapse = remember { Animatable(0f) }
    val settle = remember { Animatable(1f) }
    val target = if (nowPlaying == null) MiniPlayerForm.HIDDEN else form
    LaunchedEffect(target, motion, bounce) {
        val hidden = target == MiniPlayerForm.HIDDEN
        val end = if (target == MiniPlayerForm.COLLAPSED) 1f else 0f
        if (drag != Offset.Zero) releaseDrag()
        if (!animateMovement) {
            settle.snapTo(1f)
            if (!hidden) collapse.snapTo(end)
            visibility.snapTo(if (hidden) 0f else 1f)
            return@LaunchedEffect
        }
        if (hidden) {
            if (visibility.value > 0f) visibility.animateTo(0f, motion.tween(150))
            return@LaunchedEffect
        }
        if (visibility.value == 0f) collapse.snapTo(end)
        if (bounce) {
            launch {
                settle.animateTo(1.035f, motion.tween(90))
                settle.animateTo(1f, motion.spring(stiffness = 650f))
            }
        } else {
            settle.snapTo(1f)
        }
        if (visibility.value < 1f) launch { visibility.animateTo(1f, motion.tween(180)) }
        if (collapse.value != end) collapse.animateTo(end, motion.tween(230))
        if (bounce) view.tick()
    }
    val showCapsule by remember { derivedStateOf { visibility.value > 0f && collapse.value < 1f } }
    val showNote by remember { derivedStateOf { visibility.value > 0f && collapse.value > 0f } }
    if (nowPlaying == null || (target == MiniPlayerForm.HIDDEN && !showCapsule && !showNote)) return
    val tint = rememberMusicTint(nowPlaying.art, tintFallback)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .onSizeChanged { availableWidth = it.width },
    ) {
        // Keep the capsule composed only while it's on screen or animating
        if (target == MiniPlayerForm.EXPANDED || showCapsule) {
            MiniPlayerCapsule(
                nowPlaying = nowPlaying,
                playlistName = playlistName,
                ticking = target == MiniPlayerForm.EXPANDED,
                // KMK -->
                tint = tint,
                // KMK <--
                modifier = Modifier
                    // KMK -->
                    .align(
                        when (side) {
                            "START" -> Alignment.CenterStart
                            "END" -> Alignment.CenterEnd
                            else -> Alignment.Center
                        },
                    )
                    .widthIn(max = if (side == "CENTER") 520.dp else 420.dp)
                    .onGloballyPositioned { capsuleCenter = it.boundsInRoot().center }
                    // KMK <--
                    .graphicsLayer {
                        val fraction = collapse.value
                        val sign = if (towardStart xor rtl) -1f else 1f
                        val width = if (side == "CENTER") availableWidth.toFloat() else size.width
                        val edge = (width - 48.dp.toPx()) / 2f
                        val vertical = if (atTop) -1f else 1f
                        val swipe = (abs(drag.x) / size.width.coerceAtLeast(1f)).coerceAtMost(0.6f)
                        alpha = visibility.value * (1f - fraction) * (1f - swipe)
                        translationX = fraction * edge * sign + drag.x
                        translationY = vertical * (
                            (1f - visibility.value) * slideDistance +
                                fraction * (size.height - 48.dp.toPx()) / 2f
                            ) + drag.y
                        scaleX = settle.value * (1f - fraction * 0.7f) * if (moving) 1.04f else 1f
                        scaleY = scaleX
                    }
                    // KMK -->
                    .pointerInput(position, motion) {
                        val skipAt = 72.dp.toPx()
                        val collapseAt = 48.dp.toPx()
                        // Toward the screen edge it sits on: down at the bottom, up at the top
                        val collapseSign = if (atTop) -1f else 1f
                        var axis = 0
                        detectDragGestures(
                            onDragStart = {
                                release?.cancel()
                                axis = 0
                            },
                            onDragEnd = {
                                if (moving) return@detectDragGestures
                                val dx = drag.x
                                when {
                                    axis == 1 && abs(dx) > skipAt -> {
                                        if (dx < 0) EggikuMusic.next() else EggikuMusic.previous()
                                        view.tick()
                                        releaseDrag(Offset(if (dx < 0) -size.width.toFloat() else size.width.toFloat(), 0f))
                                    }
                                    axis == 2 && drag.y * collapseSign > collapseAt -> onCollapse()
                                    else -> releaseDrag()
                                }
                            },
                            onDragCancel = { if (!moving) releaseDrag() },
                        ) { change, amount ->
                            if (moving) return@detectDragGestures
                            change.consume()
                            if (axis == 0) axis = if (abs(amount.x) > abs(amount.y)) 1 else 2
                            drag = if (axis == 1) {
                                Offset(drag.x + amount.x, 0f)
                            } else {
                                val next = drag.y + amount.y
                                Offset(0f, if (atTop) next.coerceAtMost(0f) else next.coerceAtLeast(0f))
                            }
                        }
                    }
                    .pointerInput(position, motion) {
                        var moved = Offset.Zero
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                release?.cancel()
                                moving = true
                                moved = Offset.Zero
                                view.tick()
                            },
                            onDragEnd = {
                                moving = false
                                if (moved.getDistance() < 24.dp.toPx()) {
                                    onOpenPlayer()
                                } else {
                                    // Snap to the nearest of six spots: top or bottom, then start, centre or end
                                    val root = view.rootView
                                    val point = capsuleCenter + moved
                                    val vertical = if (point.y < root.height / 2f) "TOP" else "BOTTOM"
                                    val horizontal = when {
                                        point.x < root.width / 3f -> "START"
                                        point.x > root.width * 2f / 3f -> "END"
                                        else -> "CENTER"
                                    }
                                    onMove("${vertical}_$horizontal")
                                    view.tick()
                                }
                                releaseDrag()
                            },
                            onDragCancel = {
                                moving = false
                                releaseDrag()
                            },
                        ) { change, amount ->
                            change.consume()
                            moved += amount
                            drag = moved
                        }
                    },
                // KMK <--
            )
        }

        if (target == MiniPlayerForm.COLLAPSED || showNote) {
            MusicNoteButton(
                onClick = onExpand,
                // KMK -->
                tint = tint,
                // KMK <--
                modifier = Modifier
                    // KMK -->
                    .align(
                        when {
                            atTop && towardStart -> Alignment.TopStart
                            atTop -> Alignment.TopEnd
                            towardStart -> Alignment.BottomStart
                            else -> Alignment.BottomEnd
                        },
                    )
                    // KMK <--
                    .graphicsLayer {
                        alpha = visibility.value * collapse.value
                        scaleX = (0.6f + 0.4f * collapse.value) * settle.value
                        scaleY = scaleX
                    },
            )
        }
    }
}

@Composable
private fun MiniPlayerCapsule(
    nowPlaying: EggikuMusic.NowPlaying,
    playlistName: String?,
    ticking: Boolean,
    modifier: Modifier = Modifier,
    // KMK -->
    tint: Color = MaterialTheme.colorScheme.primary,
    // KMK <--
) {
    // KMK -->
    val primary = tint
    // KMK <--
    val motion = LocalEggikuMotion.current
    val progress = remember(nowPlaying.trackKey) { Animatable(fractionOf(nowPlaying)) }
    LaunchedEffect(nowPlaying, ticking, motion) {
        if (!ticking) return@LaunchedEffect
        while (true) {
            progress.animateTo(fractionOf(nowPlaying), tween(motion.ms(250), easing = LinearEasing))
            if (!nowPlaying.isPlaying) break
            delay(1_000)
        }
    }

    Column(
        modifier = modifier
            .glass(shape = GlassDefaults.BarShape)
            .clip(GlassDefaults.BarShape)
            // KMK -->
            .background(tint.copy(alpha = 0.16f)),
        // KMK <--
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val art = remember(nowPlaying.art) { nowPlaying.art?.takeUnless { it.isRecycled }?.asImageBitmap() }
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tint.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = tint,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
            ) {
                Text(
                    text = nowPlaying.title.ifBlank { nowPlaying.appName },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val source = playlistName ?: nowPlaying.queueTitle ?: nowPlaying.artist
                Text(
                    text = if (source.isBlank()) nowPlaying.appName else "${nowPlaying.appName} · $source",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PressableIconButton(onClick = EggikuMusic::previous) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(KMR.strings.music_previous))
            }
            PressableIconButton(onClick = EggikuMusic::togglePlayPause) {
                AnimatedContent(
                    targetState = nowPlaying.isPlaying,
                    transitionSpec = {
                        (fadeIn(motion.tween(120)) + scaleIn(motion.tween(120), initialScale = 0.7f)) togetherWith
                            (fadeOut(motion.tween(120)) + scaleOut(motion.tween(120), targetScale = 0.7f))
                    },
                    label = "playPause",
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (playing) KMR.strings.music_pause else KMR.strings.music_play,
                        ),
                    )
                }
            }
            PressableIconButton(onClick = EggikuMusic::next) {
                Icon(Icons.Filled.SkipNext, contentDescription = stringResource(KMR.strings.music_next))
            }
        }
        // Thin progress line, drawn (not laid out) so it never recomposes as it moves
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .padding(horizontal = 20.dp)
                .drawBehind {
                    drawRect(color = primary.copy(alpha = 0.18f))
                    drawRect(
                        color = primary,
                        size = size.copy(width = size.width * progress.value.coerceIn(0f, 1f)),
                    )
                },
        )
        Box(modifier = Modifier.height(4.dp))
    }
}

private fun fractionOf(nowPlaying: EggikuMusic.NowPlaying): Float {
    if (nowPlaying.durationMs <= 0L) return 0f
    return (nowPlaying.positionNow().toFloat() / nowPlaying.durationMs).coerceIn(0f, 1f)
}

/** Every button shrinks to 0.92 while pressed and springs back */
@Composable
private fun PressableIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = LocalEggikuMotion.current
    val scale by animateFloatAsState(if (pressed && !motion.reduceMotion) 0.92f else 1f, motion.spring(), label = "press")
    IconButton(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        content = content,
    )
}

@Composable
private fun MusicNoteButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    // KMK -->
    tint: Color = MaterialTheme.colorScheme.primary,
    // KMK <--
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = LocalEggikuMotion.current
    val scale by animateFloatAsState(if (pressed && !motion.reduceMotion) 0.92f else 1f, motion.spring(), label = "press")
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(48.dp)
            .glass(shape = CircleShape)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(onClick = onClick, interactionSource = interaction) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = stringResource(KMR.strings.music_show_player),
                tint = tint,
            )
        }
    }
}
// KMK <--
