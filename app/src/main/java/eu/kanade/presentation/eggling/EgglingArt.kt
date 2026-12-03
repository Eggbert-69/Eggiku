package eu.kanade.presentation.eggling

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import eu.kanade.tachiyomi.data.eggling.EgglingMood
import eu.kanade.tachiyomi.data.eggling.EgglingOutfit
import eu.kanade.tachiyomi.data.eggling.EgglingProp
import eu.kanade.tachiyomi.data.eggling.EgglingStage
import eu.kanade.tachiyomi.data.eggling.EgglingState
import eu.kanade.tachiyomi.data.eggling.EgglingTrait
import eu.kanade.tachiyomi.data.eggling.EgglingVisitor
import kotlinx.coroutines.delay
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// KMK -->

/** Everything needed to draw an Eggling */
@Immutable
data class EgglingLook(
    val stage: EgglingStage,
    val primary: EgglingTrait?,
    val secondary: EgglingTrait?,
    val mood: EgglingMood,
    /** 0..1, how close the egg is to hatching */
    val warmth: Float,
    val outfit: EgglingOutfit?,
    val prop: EgglingProp?,
    val body: Color,
    val accent: Color,
)

/** The extra it wears for a theme (by the theme's effect) */
fun EggikuEffect?.egglingProp(): EgglingProp? = when (this) {
    EggikuEffect.FROSTBITE -> EgglingProp.BEANIE
    EggikuEffect.PAPER_LANTERN, EggikuEffect.LIBRARY_AT_MIDNIGHT -> EgglingProp.LANTERN
    EggikuEffect.MIDNIGHT_ARCADE, EggikuEffect.OLD_ARCADE, EggikuEffect.GOLDEN_HOUR, EggikuEffect.DESERT_DUSK ->
        EgglingProp.SUNGLASSES
    EggikuEffect.THUNDERSTORM, EggikuEffect.RAINY_WINDOW -> EgglingProp.UMBRELLA
    EggikuEffect.SAKURA_DRIFT, EggikuEffect.CLOUD_NINE -> EgglingProp.BLOSSOM
    EggikuEffect.KITSUNE -> EgglingProp.FOX_EARS
    EggikuEffect.MANGA_INK -> EgglingProp.HEADBAND
    EggikuEffect.DEEP_SEA, EggikuEffect.KOI_POND, EggikuEffect.SEA_GLASS, EggikuEffect.BUBBLE_TEA -> EgglingProp.BUBBLES
    else -> null
}

private fun bodyColor(primary: EgglingTrait?, accent: Color): Color =
    primary?.let { lerp(Color(it.color), accent, 0.25f) } ?: accent

fun EgglingState.look(scheme: ColorScheme, effect: EggikuEffect?, withMood: EgglingMood? = null): EgglingLook =
    EgglingLook(
        stage = stage,
        primary = primary,
        secondary = secondary,
        mood = withMood ?: mood(),
        warmth = warmth,
        outfit = outfit,
        prop = if (save.themeOutfits) effect.egglingProp() else null,
        body = bodyColor(primary, scheme.primary),
        accent = scheme.tertiary,
    )

fun EgglingVisitor.look(scheme: ColorScheme): EgglingLook {
    val first = EgglingTrait.entries.firstOrNull { it.name == primary }
    return EgglingLook(
        stage = when {
            level < 5 -> EgglingStage.BABY
            level < 10 -> EgglingStage.TEEN
            else -> EgglingStage.ADULT
        },
        primary = first,
        secondary = EgglingTrait.entries.firstOrNull { it.name == secondary },
        mood = EgglingMood.HAPPY,
        warmth = 1f,
        outfit = EgglingOutfit.entries.firstOrNull { it.name == outfit },
        prop = null,
        body = bodyColor(first, scheme.secondary),
        accent = scheme.tertiary,
    )
}

/**
 * An Eggling that bobs, blinks and hops (with hearts) when you pet it. With Motion > Eggling moves on
 * it also wiggles now and then, and hops hello when [hopOnShow] (the More tab)
 */
@Composable
fun EgglingView(
    look: EgglingLook,
    modifier: Modifier = Modifier,
    onPet: (() -> Unit)? = null,
    hopOnShow: Boolean = false,
) {
    val motion = LocalEggikuMotion.current
    val still = rememberReduceMotion() || motion.still
    val lively = motion.egglingIdle && !motion.reduceMotion
    val clock = remember { mutableFloatStateOf(1.3f) }
    val petAt = remember { mutableFloatStateOf(-10f) }
    val hopAt = remember { mutableFloatStateOf(-10f) }
    val currentOnPet = rememberUpdatedState(onPet)
    LaunchedEffect(hopOnShow, lively, still) {
        if (!hopOnShow || !lively || still) return@LaunchedEffect
        delay(HELLO_DELAY_MILLIS)
        hopAt.floatValue = clock.floatValue
    }
    LaunchedEffect(still) {
        if (still) return@LaunchedEffect
        val start = withFrameNanos { it } - (clock.floatValue * 1e9f).toLong()
        while (true) {
            withFrameNanos { now -> clock.floatValue = (now - start) / 1e9f }
        }
    }
    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures {
                petAt.floatValue = clock.floatValue
                currentOnPet.value?.invoke()
            }
        },
    ) {
        val t = clock.floatValue
        val since = t - petAt.floatValue
        val sinceHello = t - hopAt.floatValue
        val hop = when {
            since in 0f..HOP_SECONDS -> since / HOP_SECONDS
            sinceHello in 0f..HOP_SECONDS -> sinceHello / HOP_SECONDS
            else -> -1f
        }
        // Now and then a little wiggle, rocking on its feet
        val wiggle = if (lively && !still) {
            val local = t % WIGGLE_EVERY_SECONDS
            if (local < WIGGLE_SECONDS) sin(local * TAU * 3f) * WIGGLE_DEGREES * (1f - local / WIGGLE_SECONDS) else 0f
        } else {
            0f
        }
        rotate(degrees = wiggle, pivot = Offset(size.width / 2, size.height * 0.92f)) {
            drawEggling(look, t, hop)
        }
        if (since in 0f..HEARTS_SECONDS) drawHearts(since / HEARTS_SECONDS)
    }
}

private const val HELLO_DELAY_MILLIS = 250L
private const val WIGGLE_EVERY_SECONDS = 7f
private const val WIGGLE_SECONDS = 0.9f
private const val WIGGLE_DEGREES = 7f

private const val HOP_SECONDS = 0.6f
private const val HEARTS_SECONDS = 1.2f
private const val TAU = 6.2831855f
private val Ink = Color(0xFF1B1B22)
private val Cream = Color(0xFFF7EEDC)

/**
 * Draws an Eggling filling this area (size-relative, so the same art works in the app and as a picture
 * for the widget). [t] is seconds, for bobbing and blinking; [hop] is 0..1 through a hop, or below 0.
 */
fun DrawScope.drawEggling(look: EgglingLook, t: Float, hop: Float = -1f) {
    val s = minOf(size.width, size.height)
    val cx = size.width / 2
    val ground = size.height / 2 + s * 0.42f
    // Shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.16f),
        topLeft = Offset(cx - s * 0.24f, ground - s * 0.035f),
        size = Size(s * 0.48f, s * 0.07f),
    )
    if (look.stage == EgglingStage.EGG) {
        drawEgg(look, t, s, cx, ground)
        return
    }
    val scale = when (look.stage) {
        EgglingStage.BABY -> 0.72f
        EgglingStage.TEEN -> 0.86f
        else -> 1f
    }
    val bob = sin(t * 2.4f) * 0.025f
    val jump = if (hop >= 0f) sin(hop * PI.toFloat()) * s * 0.18f else 0f
    val squash = if (hop >= 0f) 1f - 0.12f * sin(hop * PI.toFloat() * 2f).coerceAtLeast(0f) else 1f
    val ghost = look.primary == EgglingTrait.SPOOKY
    val float = if (ghost) s * 0.05f + sin(t * 1.6f) * s * 0.02f else 0f
    val w = s * 0.56f * scale * (if (look.primary == EgglingTrait.SLEEPY) 1.08f else 1f)
    val h = s * 0.5f * scale * squash * (if (look.primary == EgglingTrait.SLEEPY) 0.92f else 1f)
    val cy = ground - h / 2 - jump - float
    val body = look.body
    val shade = lerp(body, Color.Black, 0.22f)

    scale(1f - bob, 1f + bob, pivot = Offset(cx, ground)) {
        // Behind the body
        if (look.primary == EgglingTrait.FLUFFY) drawFluff(body, cx, cy, w, h)
        if (look.primary == EgglingTrait.SPIKY || look.secondary == EgglingTrait.SPIKY) {
            drawSpikes(shade, cx, cy, w, h, big = look.primary == EgglingTrait.SPIKY)
        }
        if (look.primary == EgglingTrait.SLEEPY) drawDroopyEars(shade, cx, cy, w, h)
        if (look.primary == EgglingTrait.MAGIC) drawHorns(shade, look.accent, cx, cy, w, h, t)

        // Feet
        if (!ghost) {
            listOf(-1f, 1f).forEach { side ->
                drawOval(
                    color = shade,
                    topLeft = Offset(cx + side * w * 0.2f - w * 0.1f, cy + h / 2 - h * 0.08f),
                    size = Size(w * 0.2f, h * 0.16f),
                )
            }
        }

        // Body
        if (ghost) {
            drawPath(ghostPath(cx, cy, w, h, t), body.copy(alpha = 0.94f))
        } else {
            drawOval(body, topLeft = Offset(cx - w / 2, cy - h / 2), size = Size(w, h))
        }
        // Soft light on top, belly patch
        drawOval(
            color = Color.White.copy(alpha = 0.18f),
            topLeft = Offset(cx - w * 0.3f, cy - h * 0.42f),
            size = Size(w * 0.36f, h * 0.22f),
        )
        drawOval(
            color = lerp(body, Color.White, 0.35f),
            topLeft = Offset(cx - w * 0.2f, cy + h * 0.05f),
            size = Size(w * 0.4f, h * 0.32f),
        )
        if (look.primary == null) drawSprout(cx, cy - h / 2)
        if (look.secondary == EgglingTrait.SPOOKY) drawGhostTail(body, cx + w * 0.42f, cy + h * 0.15f, w, t)
        if (look.primary == EgglingTrait.MAGIC || look.secondary == EgglingTrait.MAGIC) {
            drawSparkles(look.accent, cx, cy, w, t)
        }

        drawFace(look, t, cx, cy, w, h)

        // Outfit, then the theme's extra (which wins the head if both want it)
        val prop = look.prop
        val outfit = look.outfit?.takeUnless { prop != null && prop.onHead && it.onHead }
        outfit?.let { drawOutfit(it, cx, cy, w, h) }
        prop?.let { drawProp(it, cx, cy, w, h, t) }
    }

    if (look.mood == EgglingMood.SLEEPING) drawSleepyZs(cx + s * 0.22f, cy - s * 0.22f, s, t)
}

private val EggSpots = listOf(Triple(-0.18f, 0.45f, 0.07f), Triple(0.16f, 0.3f, 0.05f), Triple(0.05f, 0.65f, 0.06f))

private fun DrawScope.drawEgg(look: EgglingLook, t: Float, s: Float, cx: Float, ground: Float) {
    val w = s * 0.46f
    val h = s * 0.6f
    val warmth = look.warmth
    val wobble = sin(t * (2f + 6f * warmth)) * warmth * 8f
    rotate(wobble, pivot = Offset(cx, ground)) {
        if (warmth > 0f) {
            val center = Offset(cx, ground - h / 2)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(look.body.copy(alpha = 0.35f * warmth), Color.Transparent),
                    center,
                    w * 1.1f,
                ),
                radius = w * 1.1f,
                center = center,
            )
        }
        val egg = Path().apply {
            moveTo(cx, ground - h)
            cubicTo(cx + w * 0.62f, ground - h, cx + w * 0.58f, ground, cx, ground)
            cubicTo(cx - w * 0.58f, ground, cx - w * 0.62f, ground - h, cx, ground - h)
            close()
        }
        drawPath(egg, Cream)
        drawPath(egg, lerp(Cream, Color.Black, 0.12f), style = Stroke(s * 0.008f))
        EggSpots.forEach { (x, y, r) ->
            drawCircle(look.body.copy(alpha = 0.6f), w * r, Offset(cx + w * x, ground - h * y))
        }
        if (warmth > 0.3f) {
            val crack = Path()
            val y = ground - h * 0.55f
            val span = w * 0.8f * ((warmth - 0.3f) / 0.7f)
            var x = cx - span / 2
            crack.moveTo(x, y)
            var up = true
            while (x < cx + span / 2) {
                x += w * 0.08f
                crack.lineTo(x, y + if (up) -h * 0.04f else h * 0.04f)
                up = !up
            }
            drawPath(crack, Ink.copy(alpha = 0.6f), style = Stroke(s * 0.01f, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.drawFace(look: EgglingLook, t: Float, cx: Float, cy: Float, w: Float, h: Float) {
    val eyeY = cy - h * 0.06f
    val eyeDx = w * 0.17f
    val r = w * 0.065f
    val blink = (t % 3.7f) < 0.14f
    val line = Stroke(w * 0.025f, cap = StrokeCap.Round)
    val sleepyLids = look.primary == EgglingTrait.SLEEPY || look.secondary == EgglingTrait.SLEEPY
    listOf(-1f, 1f).forEach { side ->
        val eye = Offset(cx + side * eyeDx, eyeY)
        when {
            look.mood == EgglingMood.SLEEPING -> drawArc(
                color = Ink,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(eye.x - r, eye.y - r),
                size = Size(r * 2, r * 2),
                style = line,
            )
            look.mood == EgglingMood.CHEERING -> drawArc(
                color = Ink,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(eye.x - r, eye.y - r * 0.5f),
                size = Size(r * 2, r * 2),
                style = line,
            )
            blink -> drawLine(Ink, eye - Offset(r, 0f), eye + Offset(r, 0f), w * 0.025f, StrokeCap.Round)
            else -> {
                val eyeR = if (look.mood == EgglingMood.HUNGRY) r * 0.85f else r
                drawCircle(Ink, eyeR, eye)
                drawCircle(Color.White, eyeR * 0.35f, eye + Offset(-eyeR * 0.3f, -eyeR * 0.35f))
                if (sleepyLids) {
                    drawRect(
                        color = look.body,
                        topLeft = Offset(eye.x - eyeR * 1.2f, eye.y - eyeR * 1.3f),
                        size = Size(eyeR * 2.4f, eyeR * 1.2f),
                    )
                }
            }
        }
        if (look.mood == EgglingMood.GRUMPY) {
            drawLine(
                color = Ink,
                start = Offset(eye.x - side * r * 1.3f, eye.y - r * 2.1f),
                end = Offset(eye.x + side * r * 0.9f, eye.y - r * 1.4f),
                strokeWidth = w * 0.025f,
                cap = StrokeCap.Round,
            )
        }
    }
    // Cheeks
    val blush = look.primary == EgglingTrait.FLUFFY ||
        look.secondary == EgglingTrait.FLUFFY ||
        look.mood == EgglingMood.CHEERING
    if (blush) {
        listOf(-1f, 1f).forEach { side ->
            drawOval(
                color = Color(0xFFFF7FA6).copy(alpha = 0.55f),
                topLeft = Offset(cx + side * w * 0.3f - w * 0.06f, eyeY + h * 0.08f),
                size = Size(w * 0.12f, h * 0.07f),
            )
        }
    }
    // Mouth
    val mouthY = cy + h * 0.1f
    when (look.mood) {
        EgglingMood.CHEERING -> {
            drawArc(
                color = Ink,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - w * 0.08f, mouthY - h * 0.05f),
                size = Size(w * 0.16f, h * 0.14f),
            )
            drawOval(
                color = Color(0xFFFF7F8E),
                topLeft = Offset(cx - w * 0.045f, mouthY + h * 0.02f),
                size = Size(w * 0.09f, h * 0.045f),
            )
        }
        EgglingMood.HUNGRY -> drawOval(
            color = Ink,
            topLeft = Offset(cx - w * 0.04f, mouthY - h * 0.02f),
            size = Size(w * 0.08f, h * 0.09f),
        )
        EgglingMood.GRUMPY -> drawArc(
            color = Ink,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.08f, mouthY),
            size = Size(w * 0.16f, h * 0.12f),
            style = line,
        )
        EgglingMood.SLEEPING -> drawCircle(Ink, w * 0.02f, Offset(cx, mouthY + h * 0.02f))
        else -> drawArc(
            color = Ink,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.08f, mouthY - h * 0.06f),
            size = Size(w * 0.16f, h * 0.12f),
            style = line,
        )
    }
}

private fun DrawScope.drawFluff(body: Color, cx: Float, cy: Float, w: Float, h: Float) {
    val puff = lerp(body, Color.White, 0.25f)
    for (i in 0 until 14) {
        val a = i / 14f * TAU
        drawCircle(puff, w * 0.13f, Offset(cx + cos(a) * w * 0.47f, cy + sin(a) * h * 0.47f))
    }
}

private fun DrawScope.drawSpikes(color: Color, cx: Float, cy: Float, w: Float, h: Float, big: Boolean) {
    val count = if (big) 5 else 2
    val length = if (big) h * 0.32f else h * 0.2f
    for (i in 0 until count) {
        val a = (if (big) 200f + i * 35f else 250f + i * 40f) * PI.toFloat() / 180f
        val base = Offset(cx + cos(a) * w * 0.42f, cy + sin(a) * h * 0.42f)
        val tip = Offset(cx + cos(a) * (w * 0.5f + length), cy + sin(a) * (h * 0.5f + length))
        val side = Offset(-sin(a), cos(a)) * (w * 0.09f)
        val spike = Path().apply {
            moveTo(base.x + side.x, base.y + side.y)
            lineTo(tip.x, tip.y)
            lineTo(base.x - side.x, base.y - side.y)
            close()
        }
        drawPath(spike, color)
    }
}

private fun DrawScope.drawDroopyEars(color: Color, cx: Float, cy: Float, w: Float, h: Float) {
    listOf(-1f, 1f).forEach { side ->
        rotate(side * 35f, pivot = Offset(cx + side * w * 0.38f, cy - h * 0.25f)) {
            drawOval(
                color = color,
                topLeft = Offset(cx + side * w * 0.38f - w * 0.09f, cy - h * 0.3f),
                size = Size(w * 0.18f, h * 0.5f),
            )
        }
    }
}

private fun DrawScope.drawHorns(color: Color, glow: Color, cx: Float, cy: Float, w: Float, h: Float, t: Float) {
    listOf(-1f, 1f).forEach { side ->
        val baseX = cx + side * w * 0.2f
        val horn = Path().apply {
            moveTo(baseX - w * 0.06f, cy - h * 0.4f)
            lineTo(baseX + side * w * 0.05f, cy - h * 0.72f)
            lineTo(baseX + w * 0.06f, cy - h * 0.4f)
            close()
        }
        drawPath(horn, color)
    }
    val orb = Offset(cx, cy - h * 0.78f)
    drawLine(color, Offset(cx, cy - h * 0.48f), orb, w * 0.02f)
    val pulse = 0.8f + 0.2f * sin(t * 3f)
    drawCircle(
        brush = Brush.radialGradient(listOf(glow.copy(alpha = 0.6f), Color.Transparent), orb, w * 0.16f * pulse),
        radius = w * 0.16f * pulse,
        center = orb,
    )
    drawCircle(glow, w * 0.05f, orb)
}

private fun DrawScope.drawSparkles(color: Color, cx: Float, cy: Float, w: Float, t: Float) {
    for (i in 0 until 3) {
        val a = t * 0.9f + i * TAU / 3
        val p = Offset(cx + cos(a) * w * 0.7f, cy + sin(a) * w * 0.35f)
        val arm = w * 0.05f * (0.6f + 0.4f * sin(t * 4f + i))
        drawLine(color, p - Offset(arm, 0f), p + Offset(arm, 0f), w * 0.018f, StrokeCap.Round)
        drawLine(color, p - Offset(0f, arm), p + Offset(0f, arm), w * 0.018f, StrokeCap.Round)
    }
}

private fun ghostPath(cx: Float, cy: Float, w: Float, h: Float, t: Float): Path = Path().apply {
    val top = cy - h / 2
    val bottom = cy + h / 2
    moveTo(cx - w / 2, cy)
    cubicTo(cx - w / 2, top - h * 0.1f, cx + w / 2, top - h * 0.1f, cx + w / 2, cy)
    lineTo(cx + w / 2, bottom)
    val waves = 4
    for (i in 0 until waves) {
        val x0 = cx + w / 2 - w * i / waves
        val x1 = x0 - w / waves
        val dip = h * 0.1f * (1f + 0.3f * sin(t * 3f + i))
        quadraticTo((x0 + x1) / 2, bottom - dip, x1, bottom)
    }
    close()
}

private fun DrawScope.drawGhostTail(color: Color, x: Float, y: Float, w: Float, t: Float) {
    val tail = Path().apply {
        moveTo(x, y)
        quadraticTo(x + w * 0.2f, y + sin(t * 2f) * w * 0.08f, x + w * 0.12f, y + w * 0.2f)
        quadraticTo(x + w * 0.02f, y + w * 0.1f, x - w * 0.02f, y + w * 0.12f)
        close()
    }
    drawPath(tail, color.copy(alpha = 0.85f))
}

private fun DrawScope.drawSprout(cx: Float, top: Float) {
    val s = minOf(size.width, size.height)
    val green = Color(0xFF6CCB6A)
    drawLine(green, Offset(cx, top), Offset(cx, top - s * 0.06f), s * 0.012f, StrokeCap.Round)
    listOf(-1f, 1f).forEach { side ->
        rotate(side * 30f, pivot = Offset(cx, top - s * 0.06f)) {
            drawOval(
                color = green,
                topLeft = Offset(cx + (if (side > 0) 0f else -s * 0.07f), top - s * 0.085f),
                size = Size(s * 0.07f, s * 0.035f),
            )
        }
    }
}

private fun DrawScope.drawOutfit(outfit: EgglingOutfit, cx: Float, cy: Float, w: Float, h: Float) {
    val head = cy - h / 2
    when (outfit) {
        EgglingOutfit.BOW -> {
            val c = Color(0xFFFF5C8A)
            val knot = Offset(cx + w * 0.22f, head + h * 0.08f)
            listOf(-1f, 1f).forEach { side ->
                val wing = Path().apply {
                    moveTo(knot.x, knot.y)
                    lineTo(knot.x + side * w * 0.14f, knot.y - h * 0.09f)
                    lineTo(knot.x + side * w * 0.14f, knot.y + h * 0.09f)
                    close()
                }
                drawPath(wing, c)
            }
            drawCircle(lerp(c, Color.Black, 0.2f), w * 0.035f, knot)
        }
        EgglingOutfit.SCARF -> {
            val c = Color(0xFFE5484D)
            drawRoundRect(
                color = c,
                topLeft = Offset(cx - w * 0.42f, cy + h * 0.16f),
                size = Size(w * 0.84f, h * 0.12f),
                cornerRadius = CornerRadius(h * 0.06f),
            )
            drawRoundRect(
                color = lerp(c, Color.Black, 0.15f),
                topLeft = Offset(cx + w * 0.14f, cy + h * 0.22f),
                size = Size(w * 0.11f, h * 0.24f),
                cornerRadius = CornerRadius(w * 0.04f),
            )
        }
        EgglingOutfit.HEADPHONES -> {
            val c = Color(0xFF2B2B33)
            drawArc(
                color = c,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.48f, head - h * 0.12f),
                size = Size(w * 0.96f, h * 0.9f),
                style = Stroke(w * 0.05f),
            )
            listOf(-1f, 1f).forEach { side ->
                drawRoundRect(
                    color = c,
                    topLeft = Offset(cx + side * w * 0.48f - w * 0.07f, cy - h * 0.18f),
                    size = Size(w * 0.14f, h * 0.24f),
                    cornerRadius = CornerRadius(w * 0.05f),
                )
            }
        }
        EgglingOutfit.WIZARD_HAT -> {
            val c = Color(0xFF6A4FD8)
            val hat = Path().apply {
                moveTo(cx - w * 0.24f, head + h * 0.08f)
                lineTo(cx + w * 0.05f, head - h * 0.62f)
                lineTo(cx + w * 0.24f, head + h * 0.08f)
                close()
            }
            drawPath(hat, c)
            drawOval(c, topLeft = Offset(cx - w * 0.36f, head + h * 0.02f), size = Size(w * 0.72f, h * 0.12f))
            drawStar(Color(0xFFFFD54A), Offset(cx + w * 0.02f, head - h * 0.22f), w * 0.06f)
        }
        EgglingOutfit.CROWN -> {
            val c = Color(0xFFFFC83D)
            val crown = Path().apply {
                moveTo(cx - w * 0.22f, head + h * 0.06f)
                lineTo(cx - w * 0.24f, head - h * 0.18f)
                lineTo(cx - w * 0.11f, head - h * 0.05f)
                lineTo(cx, head - h * 0.24f)
                lineTo(cx + w * 0.11f, head - h * 0.05f)
                lineTo(cx + w * 0.24f, head - h * 0.18f)
                lineTo(cx + w * 0.22f, head + h * 0.06f)
                close()
            }
            drawPath(crown, c)
            drawCircle(Color(0xFFE5484D), w * 0.03f, Offset(cx, head - h * 0.02f))
        }
    }
}

private fun DrawScope.drawProp(prop: EgglingProp, cx: Float, cy: Float, w: Float, h: Float, t: Float) {
    val head = cy - h / 2
    when (prop) {
        EgglingProp.BEANIE -> {
            val c = Color(0xFF4F8EF7)
            drawArc(
                color = c,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - w * 0.36f, head - h * 0.08f),
                size = Size(w * 0.72f, h * 0.5f),
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(cx - w * 0.38f, head + h * 0.1f),
                size = Size(w * 0.76f, h * 0.09f),
                cornerRadius = CornerRadius(h * 0.045f),
            )
            drawCircle(Color.White, w * 0.07f, Offset(cx, head - h * 0.1f))
        }
        EgglingProp.LANTERN -> {
            val hand = Offset(cx + w * 0.5f, cy)
            val swing = sin(t * 1.8f) * 8f
            rotate(swing, pivot = hand) {
                drawLine(Ink, hand, hand + Offset(0f, h * 0.12f), w * 0.015f)
                val glow = hand + Offset(0f, h * 0.27f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x88FF6A5A), Color.Transparent), glow, w * 0.26f),
                    radius = w * 0.26f,
                    center = glow,
                )
                drawRoundRect(
                    color = Color(0xFFFF6A5A),
                    topLeft = Offset(hand.x - w * 0.08f, hand.y + h * 0.12f),
                    size = Size(w * 0.16f, h * 0.3f),
                    cornerRadius = CornerRadius(w * 0.07f),
                )
            }
        }
        EgglingProp.SUNGLASSES -> {
            val eyeY = cy - h * 0.06f
            listOf(-1f, 1f).forEach { side ->
                drawRoundRect(
                    color = Color(0xFF15151A),
                    topLeft = Offset(cx + side * w * 0.17f - w * 0.11f, eyeY - h * 0.07f),
                    size = Size(w * 0.22f, h * 0.14f),
                    cornerRadius = CornerRadius(w * 0.05f),
                )
            }
            drawLine(Color(0xFF15151A), Offset(cx - w * 0.06f, eyeY), Offset(cx + w * 0.06f, eyeY), w * 0.025f)
            drawLine(
                color = Color.White.copy(alpha = 0.5f),
                start = Offset(cx - w * 0.24f, eyeY - h * 0.03f),
                end = Offset(cx - w * 0.18f, eyeY - h * 0.05f),
                strokeWidth = w * 0.015f,
            )
        }
        EgglingProp.UMBRELLA -> {
            val top = Offset(cx - w * 0.05f, head - h * 0.35f)
            drawArc(
                color = Color(0xFF5C6BC0),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(top.x - w * 0.62f, top.y - h * 0.25f),
                size = Size(w * 1.24f, h * 0.5f),
            )
            drawLine(Ink, top, Offset(top.x, cy - h * 0.1f), w * 0.02f, StrokeCap.Round)
        }
        EgglingProp.BLOSSOM -> {
            val center = Offset(cx + w * 0.24f, head + h * 0.06f)
            for (i in 0 until 5) {
                val a = i / 5f * TAU
                drawCircle(Color(0xFFFFA8C8), w * 0.055f, center + Offset(cos(a), sin(a)) * (w * 0.06f))
            }
            drawCircle(Color(0xFFFFE08F), w * 0.035f, center)
        }
        EgglingProp.FOX_EARS -> {
            listOf(-1f, 1f).forEach { side ->
                val baseX = cx + side * w * 0.24f
                val ear = Path().apply {
                    moveTo(baseX - w * 0.12f, head + h * 0.12f)
                    lineTo(baseX + side * w * 0.04f, head - h * 0.32f)
                    lineTo(baseX + w * 0.12f, head + h * 0.12f)
                    close()
                }
                drawPath(ear, Color(0xFFFF8A4C))
                val inner = Path().apply {
                    moveTo(baseX - w * 0.05f, head + h * 0.08f)
                    lineTo(baseX + side * w * 0.03f, head - h * 0.16f)
                    lineTo(baseX + w * 0.05f, head + h * 0.08f)
                    close()
                }
                drawPath(inner, Color(0xFFFFF1E6))
            }
        }
        EgglingProp.HEADBAND -> {
            val y = cy - h * 0.3f
            drawRect(Color(0xFF1B1B22), topLeft = Offset(cx - w * 0.47f, y), size = Size(w * 0.94f, h * 0.09f))
            drawRoundRect(
                color = Color(0xFFB8BEC8),
                topLeft = Offset(cx - w * 0.12f, y - h * 0.01f),
                size = Size(w * 0.24f, h * 0.11f),
                cornerRadius = CornerRadius(w * 0.02f),
            )
            drawLine(
                color = Color(0xFF1B1B22),
                start = Offset(cx + w * 0.45f, y + h * 0.04f),
                end = Offset(cx + w * 0.62f, y + h * 0.16f),
                strokeWidth = w * 0.03f,
                cap = StrokeCap.Round,
            )
        }
        EgglingProp.BUBBLES -> {
            for (i in 0 until 3) {
                val rise = ((t * 0.35f + i / 3f) - floor(t * 0.35f + i / 3f))
                val p = Offset(cx + w * (0.35f + 0.08f * i), cy - h * rise)
                drawCircle(
                    color = Color(0xFF8FD9F0).copy(alpha = 1f - rise),
                    radius = w * (0.03f + 0.015f * i),
                    center = p,
                    style = Stroke(w * 0.012f),
                )
            }
        }
    }
}

private fun DrawScope.drawStar(color: Color, center: Offset, r: Float) {
    val star = Path()
    for (i in 0 until 10) {
        val a = -PI.toFloat() / 2 + i * PI.toFloat() / 5
        val rr = if (i % 2 == 0) r else r * 0.45f
        val p = center + Offset(cos(a), sin(a)) * rr
        if (i == 0) star.moveTo(p.x, p.y) else star.lineTo(p.x, p.y)
    }
    star.close()
    drawPath(star, color)
}

private fun DrawScope.drawSleepyZs(x: Float, y: Float, s: Float, t: Float) {
    for (i in 0 until 3) {
        val p = ((t * 0.4f + i / 3f) - floor(t * 0.4f + i / 3f))
        val size = s * (0.03f + 0.025f * p)
        val at = Offset(x + s * 0.05f * p, y - s * 0.18f * p)
        val z = Path().apply {
            moveTo(at.x, at.y)
            lineTo(at.x + size, at.y)
            lineTo(at.x, at.y + size)
            lineTo(at.x + size, at.y + size)
        }
        drawPath(z, Ink.copy(alpha = 0.7f * (1f - p)), style = Stroke(s * 0.01f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawHearts(progress: Float) {
    val s = minOf(size.width, size.height)
    for (i in 0 until 4) {
        val x = size.width / 2 + (i - 1.5f) * s * 0.12f
        val y = size.height / 2 - s * 0.2f - progress * s * 0.25f - (i % 2) * s * 0.05f
        val r = s * 0.035f
        translate(x, y) {
            val heart = Path().apply {
                moveTo(0f, r * 0.9f)
                cubicTo(-r * 1.6f, -r * 0.2f, -r * 0.6f, -r * 1.4f, 0f, -r * 0.4f)
                cubicTo(r * 0.6f, -r * 1.4f, r * 1.6f, -r * 0.2f, 0f, r * 0.9f)
                close()
            }
            drawPath(heart, Color(0xFFFF5C8A).copy(alpha = 1f - progress))
        }
    }
}
// KMK <--
