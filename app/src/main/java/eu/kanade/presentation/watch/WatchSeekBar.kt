package eu.kanade.presentation.watch

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.watch.JfSegment
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

// KMK -->

/**
 * The video's timeline. Only the dot moves the video: touching or brushing the rest of the bar does
 * nothing, so a stray finger can't jump an hour ahead. Holding the dot shows the time you'd land on.
 */
@Composable
internal fun WatchSeekBar(
    position: () -> Long,
    duration: Long,
    intro: JfSegment?,
    /** The spot under your finger while the dot is held, then null */
    onDrag: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** The picture at a moment, shown over the time while the dot is held */
    preview: (@Composable (Long) -> Unit)? = null,
) {
    val motion = LocalEggikuMotion.current
    val haptic = LocalHapticFeedback.current
    val accent = MaterialTheme.colorScheme.primary
    val introColor = MaterialTheme.colorScheme.tertiary
    var held by remember { mutableStateOf<Float?>(null) }
    val radius by animateDpAsState(if (held != null) 12.dp else 8.dp, motion.spring(), label = "seekDot")
    val length by rememberUpdatedState(duration)
    val currentPosition by rememberUpdatedState(position)
    val drag by rememberUpdatedState(onDrag)
    val seek by rememberUpdatedState(onSeek)
    val label = stringResource(KMR.strings.watch_timeline)

    fun fraction(): Float = held ?: if (duration > 0) (position().toFloat() / duration).coerceIn(0f, 1f) else 0f

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            // Grabbing the dot near either end shouldn't count as Android's back swipe
            .systemGestureExclusion()
            .semantics {
                contentDescription = label
                stateDescription = formatTime(position())
                progressBarRangeInfo = ProgressBarRangeInfo(fraction(), 0f..1f)
                setProgress { target ->
                    if (duration <= 0) return@setProgress false
                    onSeek((target.coerceIn(0f, 1f) * duration).toLong())
                    true
                }
            }
            .pointerInput(Unit) {
                val edge = EDGE.toPx()
                val reach = GRAB.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // The bar keeps its own touches, so missing the dot doesn't hide the controls either
                    down.consume()
                    val track = size.width - edge * 2
                    val total = length
                    if (total <= 0 || track <= 0) return@awaitEachGesture
                    val start = (currentPosition().toFloat() / total).coerceIn(0f, 1f)
                    val grabbed = abs(down.position.x - (edge + start * track)) <= reach
                    var landed = false
                    var moved = false
                    if (grabbed) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        held = start
                        drag((start * total).toLong())
                    }
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) {
                                landed = true
                                break
                            }
                            if (!grabbed) continue
                            // Moves by how far the finger went, not to where it is, so the dot never jumps
                            val travel = change.position.x - down.position.x
                            if (abs(travel) > viewConfiguration.touchSlop) moved = true
                            if (moved) {
                                val next = (start + travel / track).coerceIn(0f, 1f)
                                held = next
                                drag((next * total).toLong())
                            }
                        }
                    } finally {
                        val target = held
                        held = null
                        drag(null)
                        if (grabbed && landed && moved && target != null) seek((target * total).toLong())
                    }
                }
            },
    ) {
        val width = constraints.maxWidth
        Canvas(Modifier.fillMaxSize()) {
            val edge = EDGE.toPx()
            val track = size.width - edge * 2
            val thick = 4.dp.toPx()
            val top = size.height / 2 - thick / 2
            val round = CornerRadius(thick / 2)
            val x = edge + fraction() * track
            drawRoundRect(Color.White.copy(alpha = 0.3f), Offset(edge, top), Size(track, thick), round)
            if (intro != null && duration > 0) {
                val from = track * (intro.startMs.toFloat() / duration).coerceIn(0f, 1f)
                val to = track * (intro.endMs.toFloat() / duration).coerceIn(0f, 1f)
                drawRoundRect(
                    introColor.copy(alpha = 0.7f),
                    Offset(edge + from, top + thick * 2),
                    Size((to - from).coerceAtLeast(2f), 3.dp.toPx()),
                    round,
                )
            }
            drawRoundRect(accent, Offset(edge, top), Size(x - edge, thick), round)
            drawCircle(accent, radius.toPx(), Offset(x, size.height / 2))
        }
        val shown = held
        if (shown != null) {
            val moment = (shown * duration).toLong()
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                // Sits just above the bar, over the dot, and stops at the ends of the bar
                modifier = Modifier.layout { measurable, _ ->
                    val bubble = measurable.measure(Constraints(maxWidth = width))
                    layout(0, 0) {
                        val x = EDGE.toPx() + shown * (width - EDGE.toPx() * 2) - bubble.width / 2f
                        bubble.place(
                            x.roundToInt().coerceIn(0, (width - bubble.width).coerceAtLeast(0)),
                            -bubble.height - 6.dp.roundToPx(),
                        )
                    }
                },
            ) {
                preview?.invoke(moment)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .widthIn(min = 96.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        formatTime(moment),
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/** Room at both ends for the dot */
private val EDGE = 14.dp

/** How close to the dot a finger has to land to pick it up */
private val GRAB = 28.dp
// KMK <--
