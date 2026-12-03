package tachiyomi.presentation.core.components.material

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

// KMK -->

/**
 * Eggiku: how a library cover or list row arrives, from Motion > Library and lists. Cascade covers
 * pop in one after another, Fade fades them in, Squish shrinks them a little while pressed.
 */
fun Modifier.eggikuListItem(): Modifier = composed {
    val motion = LocalEggikuMotion.current
    when {
        motion.still -> this
        motion.list == EggikuListMotion.CASCADE || motion.list == EggikuListMotion.FADE -> {
            val cascade = motion.list == EggikuListMotion.CASCADE && !motion.reduceMotion
            val wait = remember { if (cascade) CascadeClock.nextDelay() else 0L }
            val progress = remember { Animatable(0f) }
            val rise = with(LocalDensity.current) { 24.dp.toPx() }
            LaunchedEffect(Unit) {
                delay(wait)
                progress.animateTo(1f, if (cascade) motion.spring(Spring.StiffnessLow) else motion.tween(260))
            }
            graphicsLayer {
                val p = progress.value
                alpha = p.coerceIn(0f, 1f)
                if (cascade) {
                    translationY = (1f - p) * rise
                    val s = 0.92f + 0.08f * p
                    scaleX = s
                    scaleY = s
                }
            }
        }
        motion.list == EggikuListMotion.SQUISH && !motion.reduceMotion -> eggikuSquish(motion)
        else -> this
    }
}

/** Covers loading together share one clock, so each waits a little longer than the one before */
private object CascadeClock {
    private var last = 0L
    private var count = 0

    fun nextDelay(): Long {
        val now = SystemClock.uptimeMillis()
        if (now - last > GAP_MILLIS) count = 0
        last = now
        return minOf(count++, MAX_STEPS) * STEP_MILLIS
    }

    private const val GAP_MILLIS = 120L
    private const val STEP_MILLIS = 35L
    private const val MAX_STEPS = 10
}

/** Shrinks a little while a finger is down, then springs back. Doesn't take the tap away */
private fun Modifier.eggikuSquish(motion: EggikuMotion): Modifier = composed {
    val squish = remember { Animatable(1f) }
    pointerInput(Unit) {
        coroutineScope {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                launch { squish.animateTo(SQUISHED, motion.spring(Spring.StiffnessMedium)) }
                waitForUpOrCancellation(pass = PointerEventPass.Initial)
                launch { squish.animateTo(1f, motion.spring(Spring.StiffnessMediumLow)) }
            }
        }
    }.graphicsLayer {
        scaleX = squish.value
        scaleY = squish.value
    }
}

private const val SQUISHED = 0.94f

/**
 * Eggiku: dialogs and sheets opening, from Motion > Sheets and dialogs. Pop grows them from the
 * middle with a little overshoot; Drop brings them down from above with a bounce; Slide leaves them be.
 */
fun Modifier.eggikuAppear(): Modifier = composed {
    val motion = LocalEggikuMotion.current
    if (motion.still || motion.sheet == EggikuSheetMotion.SLIDE) return@composed this
    val progress = remember { Animatable(0f) }
    val drop = with(LocalDensity.current) { 220.dp.toPx() }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, motion.spring(Spring.StiffnessMediumLow))
    }
    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        if (motion.reduceMotion) return@graphicsLayer
        when (motion.sheet) {
            EggikuSheetMotion.POP -> {
                val s = 0.8f + 0.2f * p
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin.Center
            }
            EggikuSheetMotion.DROP -> translationY = -(1f - p) * drop
            EggikuSheetMotion.SLIDE -> Unit
        }
    }
}

/** A short buzz for big moments (saving a theme, earning a badge) when haptics are on */
@Composable
fun rememberEggikuHaptics(): () -> Unit {
    val motion = LocalEggikuMotion.current
    val haptics = LocalHapticFeedback.current
    return remember(motion.haptics, haptics) {
        { if (motion.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    }
}

/**
 * Eggiku's tap looks for anything tappable that uses the app's default tap effect (most rows and
 * cards). Spring squishes it, Glow lights it up with the accent color where you pressed.
 */
fun eggikuTapIndication(motion: EggikuMotion, accent: Color): IndicationNodeFactory? = when {
    motion.still -> null
    motion.tap == EggikuTapMotion.SPRING -> SpringIndication(motion)
    motion.tap == EggikuTapMotion.GLOW -> GlowIndication(motion, accent)
    else -> null
}

private class SpringIndication(private val motion: EggikuMotion) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = SpringNode(interactionSource, motion)
    override fun equals(other: Any?) = other is SpringIndication && other.motion == motion
    override fun hashCode() = motion.hashCode()
}

private class SpringNode(
    private val source: InteractionSource,
    private val motion: EggikuMotion,
) : Modifier.Node(), DrawModifierNode {
    private val squish = Animatable(1f)

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { interaction ->
                val target = when (interaction) {
                    is PressInteraction.Press -> SQUISHED
                    is PressInteraction.Release, is PressInteraction.Cancel -> 1f
                    else -> return@collect
                }
                launch {
                    squish.animateTo(target, motion.spring(Spring.StiffnessMedium)) { invalidateDraw() }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val s = squish.value
        if (s == 1f) {
            drawContent()
        } else {
            scale(s) { this@draw.drawContent() }
        }
    }
}

private class GlowIndication(private val motion: EggikuMotion, private val accent: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        GlowNode(interactionSource, motion, accent)
    override fun equals(other: Any?) = other is GlowIndication && other.motion == motion && other.accent == accent
    override fun hashCode() = 31 * motion.hashCode() + accent.hashCode()
}

private class GlowNode(
    private val source: InteractionSource,
    private val motion: EggikuMotion,
    private val accent: Color,
) : Modifier.Node(), DrawModifierNode {
    private val strength = Animatable(0f)
    private val grow = Animatable(0f)
    private var at: Offset? = null

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        at = interaction.pressPosition
                        launch { strength.animateTo(1f, motion.tween(120)) { invalidateDraw() } }
                        launch {
                            grow.snapTo(0f)
                            grow.animateTo(1f, motion.tween(420)) { invalidateDraw() }
                        }
                    }
                    is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                        strength.animateTo(0f, motion.tween(380)) { invalidateDraw() }
                    }
                    else -> Unit
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val a = strength.value
        val center = at ?: return
        if (a <= 0f) return
        val radius = max(size.width, size.height) * (0.35f + 0.65f * grow.value)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.38f * a), accent.copy(alpha = 0.12f * a), Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}
// KMK <--
