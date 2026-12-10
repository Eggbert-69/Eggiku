package eu.kanade.tachiyomi.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.UiPreferences
import kotlinx.coroutines.delay
import tachiyomi.presentation.core.components.material.rememberReduceMotion
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// KMK -->
/**
 * The launch animation. The system launch screen is left blank (just the dark background, since
 * many phones never run animated launch icons), then this overlay plays a short animation of
 * whichever app icon is in use: the frosty egg gets snowed on, the pumpkin lights up, the UFO beams
 * the egg up, and so on. The art is the same as the launcher icons (see EggikuIconArt).
 */
object EggikuIntro {
    /** Flipped by MainActivity the moment the system launch screen lets go */
    val splashGone = mutableStateOf(false)

    /** True once the intro has finished (or was skipped or turned off) */
    val introDone = mutableStateOf(false)
}

private val SplashBackground = Color(0xFF111111)
private const val INTRO_MS = 800
private const val HOLD_AFTER_MS = 140L
private const val FADE_MS = 220

@Composable
fun EggikuIntroOverlay() {
    val context = LocalContext.current
    val enabled = remember { Injekt.get<UiPreferences>().eggikuIntroAnimation().get() }
    val reduceMotion = rememberReduceMotion()
    var show by rememberSaveable { mutableStateOf(enabled && !reduceMotion) }
    LaunchedEffect(show) { if (!show) EggikuIntro.introDone.value = true }
    if (!show) return

    val icon = remember { EggikuAppIcons.current(context) }
    val art = remember(icon) { EggikuIconArt.of(icon) }
    val layers = remember(art) { art.layers.map(::PreparedLayer) }
    val clock = remember { Animatable(0f) }
    val alpha = remember { Animatable(1f) }
    val splashGone by EggikuIntro.splashGone

    LaunchedEffect(splashGone) {
        if (!splashGone) return@LaunchedEffect
        clock.animateTo(INTRO_MS.toFloat(), tween(INTRO_MS, easing = LinearEasing))
        delay(HOLD_AFTER_MS)
        alpha.animateTo(0f, tween(FADE_MS))
        show = false
    }

    val background = lerp(SplashBackground, Color(art.background), seg(clock.value, 0f, 160f))
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha.value }
            .background(background)
            // Tap anywhere to skip
            .pointerInput(Unit) { detectTapGestures { show = false } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(288.dp)) {
            drawIconArt(icon, layers, clock.value)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Drawing
// ---------------------------------------------------------------------------------------------

private class PreparedLayer(val layer: ArtLayer) {
    val path: Path = PathParser().parsePathString(layer.d).toPath().apply {
        fillType = if (layer.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero
    }
    val clip: Path? = layer.clip?.let { PathParser().parsePathString(it).toPath() }
    val brush: Brush? = layer.gradient?.let { g ->
        Brush.linearGradient(
            *g.stops.map { (offset, color) -> offset to Color(color) }.toTypedArray(),
            start = Offset(g.startX, g.startY),
            end = Offset(g.endX, g.endY),
        )
    }
    val stroke: Stroke? = layer.stroke?.let {
        Stroke(
            width = layer.strokeWidth,
            cap = if (layer.roundCap) StrokeCap.Round else StrokeCap.Butt,
            join = StrokeJoin.Round,
        )
    }
}

/** The visible circle of an adaptive icon, in its 108x108 viewport */
private val IconCircle = Path().apply { addOval(Rect(18f, 18f, 90f, 90f)) }

private fun DrawScope.drawIconArt(icon: EggikuAppIcons.Icon, layers: List<PreparedLayer>, t: Float) {
    val unit = size.minDimension / 72f
    withTransform({
        scale(unit, unit, Offset.Zero)
        translate(-18f, -18f)
    }) {
        clipPath(IconCircle) {
            val whole = wholeMotion(icon, t)
            if (whole.alpha <= 0f) return@clipPath
            moved(whole) {
                layers.forEach { prepared ->
                    val m = roleMotion(icon, prepared.layer.role, t)
                    val a = whole.alpha * m.alpha
                    if (a <= 0f) return@forEach
                    moved(m) { drawLayer(prepared, a, m) }
                }
            }
        }
    }
}

private inline fun DrawScope.moved(m: Motion, crossinline block: DrawScope.() -> Unit) {
    withTransform({
        translate(m.dx, m.dy)
        rotate(m.rotation, Offset(m.pivotX, m.pivotY))
        scale(m.scaleX, m.scaleY, Offset(m.pivotX, m.pivotY))
    }) { block() }
}

private fun DrawScope.drawLayer(prepared: PreparedLayer, alpha: Float, m: Motion) {
    val layer = prepared.layer
    withTransform({
        layer.ops.forEach { op ->
            when (op) {
                is ArtOp.Move -> translate(op.x * m.opsK, op.y * m.opsK)
                is ArtOp.Turn -> rotate(op.degrees * m.opsK, Offset(op.pivotX, op.pivotY))
                is ArtOp.Size -> {
                    val s = 1f + (op.scale - 1f) * m.opsK
                    scale(s, s, Offset(op.pivotX, op.pivotY))
                }
            }
        }
    }) {
        val clip = prepared.clip
        if (clip == null) {
            paint(prepared, alpha)
        } else {
            translate(top = m.clipDy) {
                clipPath(clip) {
                    translate(top = -m.clipDy) { paint(prepared, alpha) }
                }
            }
        }
    }
}

private fun DrawScope.paint(prepared: PreparedLayer, alpha: Float) {
    val layer = prepared.layer
    val brush = prepared.brush
    when {
        brush != null -> drawPath(prepared.path, brush, alpha = layer.fillAlpha * alpha)
        layer.fill != null -> drawPath(prepared.path, Color(layer.fill), alpha = layer.fillAlpha * alpha)
    }
    val stroke = prepared.stroke
    if (stroke != null && layer.stroke != null) {
        drawPath(prepared.path, Color(layer.stroke), alpha = layer.strokeAlpha * alpha, style = stroke)
    }
}

// ---------------------------------------------------------------------------------------------
// Motion: where each layer is at a moment (t in ms since the animation started)
// ---------------------------------------------------------------------------------------------

private class Motion(
    val dx: Float = 0f,
    val dy: Float = 0f,
    val rotation: Float = 0f,
    val pivotX: Float = 54f,
    val pivotY: Float = 54f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val alpha: Float = 1f,
    /** Moves only the layer's clip, so a fill can rise or a picture can reveal */
    val clipDy: Float = 0f,
    /** How far along the layer's own fixed placement is, 0 = unmoved, 1 = where the icon has it */
    val opsK: Float = 1f,
)

private val Still = Motion()

private fun seg(t: Float, start: Float, duration: Float): Float = ((t - start) / duration).coerceIn(0f, 1f)

private fun easeOut(x: Float): Float = 1f - (1f - x) * (1f - x) * (1f - x)

private fun backOut(x: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val y = x - 1f
    return 1f + c3 * y * y * y + c1 * y * y
}

private fun bounceOut(x: Float): Float {
    val n = 7.5625f
    val d = 2.75f
    return when {
        x < 1f / d -> n * x * x
        x < 2f / d -> (x - 1.5f / d).let { n * it * it + 0.75f }
        x < 2.5f / d -> (x - 2.25f / d).let { n * it * it + 0.9375f }
        else -> (x - 2.625f / d).let { n * it * it + 0.984375f }
    }
}

/** A wobble that dies out by the end */
private fun wobble(x: Float, degrees: Float): Float = if (x <= 0f || x >= 1f) 0f else degrees * sin(x * 3f * PI.toFloat()) * (1f - x)

/** Fades in with a few blinks, ending fully on */
private fun blink(x: Float, times: Int): Float = if (x <= 0f) 0f else (1f - cos(x * (2 * times + 1) * PI.toFloat())) / 2f

private fun pop(t: Float): Motion {
    val s = 0.6f + 0.4f * backOut(seg(t, 0f, 300f))
    return Motion(scaleX = s, scaleY = s, pivotX = 54f, pivotY = 60f, alpha = seg(t, 0f, 140f))
}

/** Icons that make their own entrance skip the shared pop */
private fun wholeMotion(icon: EggikuAppIcons.Icon, t: Float): Motion = when (icon) {
    EggikuAppIcons.Icon.Summer,
    EggikuAppIcons.Icon.Autumn,
    EggikuAppIcons.Icon.Ufo,
    EggikuAppIcons.Icon.ThemeOldArcade,
    EggikuAppIcons.Icon.ThemeEggCarton,
    -> Still
    else -> pop(t)
}

private fun roleMotion(icon: EggikuAppIcons.Icon, role: String, t: Float): Motion = when (icon) {
    EggikuAppIcons.Icon.Cracked -> when (role) {
        "top" -> Motion(opsK = backOut(seg(t, 280f, 300f)))
        "yolk" -> {
            val s = 0.6f + 0.4f * backOut(seg(t, 300f, 260f))
            Motion(scaleX = s, scaleY = s, pivotX = 54f, pivotY = 43f, alpha = seg(t, 300f, 150f))
        }
        else -> Still
    }
    EggikuAppIcons.Icon.Alien -> when (role) {
        "ant" -> backOut(seg(t, 240f, 280f)).let { Motion(scaleX = it, scaleY = it, pivotX = 54f, pivotY = 28f) }
        "glow" -> Motion(alpha = blink(seg(t, 480f, 320f), 2))
        "spots" -> Motion(alpha = seg(t, 200f, 200f))
        else -> Still
    }
    EggikuAppIcons.Icon.Golden -> when (role) {
        "shine" -> Motion(dx = -14f * (1f - easeOut(seg(t, 260f, 380f))), alpha = seg(t, 260f, 120f))
        "star" -> {
            val s = backOut(seg(t, 460f, 260f))
            Motion(scaleX = s, scaleY = s, rotation = 90f * (1f - s), pivotX = 64f, pivotY = 37f, alpha = seg(t, 460f, 40f))
        }
        else -> Still
    }
    EggikuAppIcons.Icon.Frosty -> when (role) {
        "snow" -> Motion(dy = -22f * (1f - bounceOut(seg(t, 220f, 420f))), alpha = seg(t, 220f, 80f))
        else -> Still
    }
    EggikuAppIcons.Icon.Firework -> when (role) {
        "rays" -> backOut(seg(t, 300f, 260f)).let {
            Motion(scaleX = it, scaleY = it, pivotX = 54f, pivotY = 40f, alpha = seg(t, 300f, 60f))
        }
        "dots" -> backOut(seg(t, 460f, 220f)).let {
            Motion(scaleX = it, scaleY = it, pivotX = 54f, pivotY = 30f, alpha = seg(t, 460f, 120f))
        }
        else -> Still
    }
    EggikuAppIcons.Icon.Spring -> when (role) {
        "stem" -> Motion(scaleY = easeOut(seg(t, 260f, 220f)), pivotX = 54f, pivotY = 42f, alpha = seg(t, 260f, 40f))
        "leaves" -> backOut(seg(t, 420f, 300f)).let {
            Motion(scaleX = it, scaleY = it, pivotX = 54f, pivotY = 30f, alpha = seg(t, 420f, 60f))
        }
        else -> Still
    }
    EggikuAppIcons.Icon.Summer -> when (role) {
        "stripes" -> Motion(scaleX = easeOut(seg(t, 120f, 380f)), pivotX = 54f, pivotY = 76f)
        "shine" -> Motion(dy = 34f * (1f - easeOut(seg(t, 0f, 560f))), alpha = seg(t, 480f, 200f))
        else -> Motion(dy = 34f * (1f - easeOut(seg(t, 0f, 560f))), alpha = seg(t, 0f, 120f))
    }
    EggikuAppIcons.Icon.Autumn -> {
        val x = seg(t, 0f, 640f)
        Motion(
            dy = -30f * (1f - easeOut(x)),
            rotation = if (x >= 1f) 0f else 18f * sin(x * 2.5f * PI.toFloat()) * (1f - x),
            pivotX = 54f,
            pivotY = 25f,
            alpha = seg(t, 0f, 120f),
        )
    }
    EggikuAppIcons.Icon.Pumpkin -> when (role) {
        "lobes" -> Motion(scaleX = 0.5f + 0.5f * backOut(seg(t, 180f, 300f)), pivotX = 54f, pivotY = 58f)
        "stem" -> backOut(seg(t, 300f, 240f)).let { Motion(scaleX = it, scaleY = it, pivotX = 54f, pivotY = 27f) }
        "glow" -> {
            val x = seg(t, 380f, 380f)
            Motion(alpha = if (x >= 1f) 1f else x * (0.6f + 0.4f * abs(sin(x * 7f * PI.toFloat()))))
        }
        else -> Still
    }
    EggikuAppIcons.Icon.Ufo -> when (role) {
        "ufo" -> Motion(dy = -30f * (1f - backOut(seg(t, 0f, 320f))), alpha = seg(t, 0f, 80f))
        "lights" -> Motion(dy = -30f * (1f - backOut(seg(t, 0f, 320f))), alpha = blink(seg(t, 520f, 260f), 2))
        "beam" -> Motion(scaleY = easeOut(seg(t, 300f, 220f)), pivotX = 54f, pivotY = 31f, alpha = seg(t, 300f, 160f))
        "egg" -> Motion(dy = 18f * (1f - easeOut(seg(t, 380f, 400f))), alpha = seg(t, 380f, 160f))
        else -> Still
    }
    EggikuAppIcons.Icon.ThemeOldArcade -> {
        val x = seg(t, 60f, 560f)
        Motion(clipDy = 72f * (1f - floor(x * 12f) / 12f), alpha = if (x > 0f) 1f else 0f)
    }
    EggikuAppIcons.Icon.ThemeRainyWindow -> when (role) {
        "streaks" -> Motion(dy = -14f * (1f - easeOut(seg(t, 0f, 500f))), alpha = seg(t, 0f, 200f))
        "drops" -> Motion(dy = -8f * (1f - bounceOut(seg(t, 400f, 360f))), alpha = seg(t, 400f, 100f))
        else -> Still
    }
    EggikuAppIcons.Icon.ThemeParchmentQuill -> when (role) {
        "quill" -> (1f - backOut(seg(t, 240f, 360f))).let {
            Motion(dx = 24f * it, dy = -24f * it, alpha = seg(t, 240f, 80f))
        }
        else -> Still
    }
    EggikuAppIcons.Icon.ThemeEggCarton -> when (role) {
        "carton" -> Motion(dy = 14f * (1f - easeOut(seg(t, 0f, 260f))), alpha = seg(t, 0f, 120f))
        else -> Motion(dy = -40f * (1f - bounceOut(seg(t, 140f, 520f))), alpha = seg(t, 140f, 80f))
    }
    EggikuAppIcons.Icon.ThemeCherryCola -> when (role) {
        "liquid" -> Motion(clipDy = 42f * (1f - easeOut(seg(t, 220f, 420f))))
        "bubbles" -> Motion(dy = 6f * (1f - easeOut(seg(t, 520f, 260f))), alpha = seg(t, 520f, 120f))
        "cherry" -> Motion(dy = -30f * (1f - bounceOut(seg(t, 460f, 340f))), alpha = seg(t, 460f, 60f))
        "shine" -> Motion(alpha = seg(t, 560f, 160f))
        else -> Still
    }
    // The classic egg (and any retired icon, which draws as the classic one) gives a little wobble
    else -> Motion(rotation = wobble(seg(t, 260f, 420f), 8f), pivotX = 54f, pivotY = 82f)
}
// KMK <--
