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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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

/** Each look has its own pastel body; a plain Eggling stays cream whatever the theme */
private fun bodyColor(primary: EgglingTrait?): Color = traitBody(primary)

fun EgglingState.look(scheme: ColorScheme, effect: EggikuEffect?, withMood: EgglingMood? = null): EgglingLook =
    EgglingLook(
        stage = stage,
        primary = primary,
        secondary = secondary,
        mood = withMood ?: mood(),
        warmth = warmth,
        outfit = outfit,
        prop = if (save.themeOutfits) effect.egglingProp() else null,
        body = bodyColor(primary),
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
        body = bodyColor(first),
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

/** The soft brown outline every Eggling part is drawn with (sticker style) */
private val Outline = Color(0xFF4A3426)
private val Ink = Color(0xFF2B1D14)
private val Cream = Color(0xFFF7ECD9)
private val EggSpot = Color(0xFFE6C194)
private val Blush = Color(0xFFF49A9A)
private val Mouth = Color(0xFFD9605A)
private val Leaf = Color(0xFF8CC63F)
private val Stem = Color(0xFF5F9A35)
private val Gold = Color(0xFFFFD36E)
private val GoldDeep = Color(0xFFFFC23D)
private val Gem = Color(0xFFE0475A)

/** Pastel body colours for each look; a plain Eggling (no strong genre yet) stays cream */
internal fun traitBody(trait: EgglingTrait?): Color = when (trait) {
    EgglingTrait.SPOOKY -> Color(0xFFC9B8FF)
    EgglingTrait.FLUFFY -> Color(0xFFFFBFD6)
    EgglingTrait.SPIKY -> Color(0xFFFFB07A)
    EgglingTrait.SLEEPY -> Color(0xFFA9E6CB)
    EgglingTrait.MAGIC -> Color(0xFFA3C7FF)
    null -> Cream
}

private fun oval(cx: Float, cy: Float, w: Float, h: Float): Path =
    Path().apply { addOval(Rect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)) }

/** Fills a shape and draws the brown outline round it */
private fun DrawScope.sticker(path: Path, fill: Color, line: Float) {
    drawPath(path, fill)
    drawPath(path, Outline, style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/**
 * Draws an Eggling filling this area (size-relative, so the same art works in the app and as a picture
 * for the widget). [t] is seconds, for bobbing and blinking; [hop] is 0..1 through a hop, or below 0.
 */
fun DrawScope.drawEggling(look: EgglingLook, t: Float, hop: Float = -1f) {
    val s = minOf(size.width, size.height)
    val cx = size.width / 2
    val ground = size.height / 2 + s * 0.42f
    if (look.stage == EgglingStage.EGG) {
        drawShadow(cx, ground, s, 1f)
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
    val sleepy = look.primary == EgglingTrait.SLEEPY
    val float = if (ghost) s * 0.05f + sin(t * 1.6f) * s * 0.02f else 0f
    val w = s * 0.56f * scale * (if (sleepy) 1.1f else 1f)
    val h = s * 0.52f * scale * squash * (if (sleepy) 0.88f else 1f)
    val cy = ground - h / 2 - jump - float - h * 0.08f
    val body = look.body
    val line = s * 0.022f * (0.75f + 0.25f * scale)

    drawShadow(cx, ground, s, if (ghost) 0.7f else scale)
    scale(1f - bob, 1f + bob, pivot = Offset(cx, ground)) {
        // Behind the body
        if (look.primary == EgglingTrait.FLUFFY) drawFluff(body, cx, cy, w, h, line)
        if (look.primary == EgglingTrait.SPIKY || look.secondary == EgglingTrait.SPIKY) {
            drawSpikes(cx, cy, w, h, line, big = look.primary == EgglingTrait.SPIKY)
        }
        if (sleepy) drawDroopyEars(body, cx, cy, w, h, line)
        if (look.primary == EgglingTrait.MAGIC) drawHorns(look.accent, cx, cy, w, h, line, t)

        drawArms(body, look.mood == EgglingMood.CHEERING, cx, cy, w, h, line, t)
        if (!ghost) {
            listOf(-1f, 1f).forEach { side ->
                sticker(oval(cx + side * w * 0.21f, cy + h * 0.47f, w * 0.3f, h * 0.2f), body, line)
            }
        }

        // Body: a round sticker with a glossy highlight
        val shape = if (ghost) ghostPath(cx, cy, w, h, t) else oval(cx, cy, w, h)
        if (look.primary == EgglingTrait.FLUFFY) drawPath(shape, body) else sticker(shape, body, line)
        drawOval(
            color = Color.White.copy(alpha = 0.6f),
            topLeft = Offset(cx - w * 0.3f, cy - h * 0.38f),
            size = Size(w * 0.28f, h * 0.15f),
        )
        if (look.primary == null) drawSprout(cx, cy - h / 2, w, line)
        if (look.secondary == EgglingTrait.SPOOKY) drawGhostTail(body, cx + w * 0.42f, cy + h * 0.15f, w, line, t)
        if (look.primary == EgglingTrait.MAGIC || look.secondary == EgglingTrait.MAGIC) {
            drawSparkles(cx, cy, w, t)
        }

        drawFace(look, t, cx, cy, w, h, line)

        // Outfit, then the theme's extra (which wins the head if both want it)
        val prop = look.prop
        val outfit = look.outfit?.takeUnless { prop != null && prop.onHead && it.onHead }
        outfit?.let { drawOutfit(it, cx, cy, w, h, line) }
        prop?.let { drawProp(it, cx, cy, w, h, line, t) }
    }

    if (look.mood == EgglingMood.SLEEPING) drawSleepyZs(cx + s * 0.22f, cy - s * 0.2f, s, t)
}

private fun DrawScope.drawShadow(cx: Float, ground: Float, s: Float, scale: Float) {
    drawOval(
        color = Color.Black.copy(alpha = 0.13f),
        topLeft = Offset(cx - s * 0.22f * scale, ground - s * 0.03f),
        size = Size(s * 0.44f * scale, s * 0.06f),
    )
}

private val EggSpots = listOf(Triple(-0.2f, 0.42f, 0.11f), Triple(0.18f, 0.66f, 0.08f), Triple(0.12f, 0.24f, 0.07f))

private fun DrawScope.drawEgg(look: EgglingLook, t: Float, s: Float, cx: Float, ground: Float) {
    val w = s * 0.46f
    val h = s * 0.6f
    val line = s * 0.022f
    val warmth = look.warmth
    val wobble = sin(t * (2f + 6f * warmth)) * warmth * 8f
    rotate(wobble, pivot = Offset(cx, ground)) {
        if (warmth > 0f) {
            val center = Offset(cx, ground - h / 2)
            drawCircle(
                brush = Brush.radialGradient(listOf(Gold.copy(alpha = 0.4f * warmth), Color.Transparent), center, w * 1.1f),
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
        drawPath(egg, Color(0xFFF6E6CC))
        EggSpots.forEach { (x, y, r) ->
            drawCircle(EggSpot, w * r, Offset(cx + w * x, ground - h * y))
        }
        drawOval(
            color = Color.White.copy(alpha = 0.6f),
            topLeft = Offset(cx - w * 0.3f, ground - h * 0.86f),
            size = Size(w * 0.24f, h * 0.14f),
        )
        drawPath(egg, Outline, style = Stroke(line))
        if (warmth > 0.3f) {
            // A crack that zigzags further round the egg the warmer it gets
            val crack = Path()
            val y = ground - h * 0.62f
            val span = w * 0.8f * ((warmth - 0.3f) / 0.7f)
            var x = cx - span / 2
            crack.moveTo(x, y)
            var up = true
            while (x < cx + span / 2) {
                x += w * 0.09f
                crack.lineTo(x, y + if (up) -h * 0.05f else h * 0.05f)
                up = !up
            }
            drawPath(crack, Outline, style = Stroke(line * 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

private fun DrawScope.drawArms(
    body: Color,
    cheering: Boolean,
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    line: Float,
    t: Float,
) {
    listOf(-1f, 1f).forEach { side ->
        val wave = if (cheering) sin(t * 9f + side) * 10f else 0f
        val pivot = Offset(cx + side * w * 0.44f, cy + h * 0.05f)
        rotate(side * (if (cheering) -40f else 18f) + wave, pivot = pivot) {
            sticker(oval(pivot.x + side * w * 0.05f, pivot.y + h * 0.04f, w * 0.17f, h * 0.27f), body, line)
        }
    }
}

private fun DrawScope.drawFace(look: EgglingLook, t: Float, cx: Float, cy: Float, w: Float, h: Float, line: Float) {
    val eyeY = cy - h * 0.02f
    val eyeDx = w * 0.17f
    val rx = w * 0.062f
    val ry = rx * 1.3f
    val blink = (t % 3.7f) < 0.14f
    val pen = Stroke(line * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val sleepyLids = look.primary == EgglingTrait.SLEEPY || look.secondary == EgglingTrait.SLEEPY
    val closedHappy = look.mood == EgglingMood.CHEERING
    listOf(-1f, 1f).forEach { side ->
        val eye = Offset(cx + side * eyeDx, eyeY)
        when {
            // Peaceful closed eyes, curving down
            look.mood == EgglingMood.SLEEPING -> drawArc(
                color = Ink,
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(eye.x - rx * 1.2f, eye.y - ry * 0.9f),
                size = Size(rx * 2.4f, ry * 1.4f),
                style = pen,
            )
            // Squeezed-shut happy eyes: ^ ^
            closedHappy -> drawArc(
                color = Ink,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(eye.x - rx * 1.2f, eye.y - ry * 0.5f),
                size = Size(rx * 2.4f, ry * 1.6f),
                style = pen,
            )
            blink -> drawLine(Ink, eye - Offset(rx, 0f), eye + Offset(rx, 0f), line * 1.05f, StrokeCap.Round)
            else -> {
                drawOval(Ink, topLeft = Offset(eye.x - rx, eye.y - ry), size = Size(rx * 2, ry * 2))
                drawCircle(Color.White, rx * 0.42f, eye + Offset(rx * 0.3f, -ry * 0.4f))
                if (look.mood == EgglingMood.HUNGRY) {
                    // Starry, hopeful eyes
                    drawCircle(Color.White, rx * 0.22f, eye + Offset(-rx * 0.35f, ry * 0.35f))
                }
                if (sleepyLids) {
                    drawRect(
                        color = look.body,
                        topLeft = Offset(eye.x - rx * 1.3f, eye.y - ry * 1.3f),
                        size = Size(rx * 2.6f, ry * 1.1f),
                    )
                    drawLine(
                        color = Ink,
                        start = Offset(eye.x - rx * 1.1f, eye.y - ry * 0.2f),
                        end = Offset(eye.x + rx * 1.1f, eye.y - ry * 0.2f),
                        strokeWidth = line,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        if (look.mood == EgglingMood.GRUMPY) {
            drawLine(
                color = Ink,
                start = Offset(eye.x + side * rx * 1.4f, eye.y - ry * 2.0f),
                end = Offset(eye.x - side * rx * 0.9f, eye.y - ry * 1.3f),
                strokeWidth = line * 1.05f,
                cap = StrokeCap.Round,
            )
        }
    }
    // Rosy cheeks, always
    listOf(-1f, 1f).forEach { side ->
        drawOval(
            color = Blush.copy(alpha = if (closedHappy) 0.75f else 0.55f),
            topLeft = Offset(cx + side * w * 0.3f - w * 0.075f, eyeY + h * 0.1f),
            size = Size(w * 0.15f, h * 0.08f),
        )
    }
    // Mouth
    val mouthY = cy + h * 0.13f
    val mw = w * 0.15f
    when (look.mood) {
        EgglingMood.CHEERING, EgglingMood.HAPPY -> {
            val open = Path().apply {
                moveTo(cx - mw / 2, mouthY - h * 0.02f)
                cubicTo(cx - mw / 2, mouthY + h * 0.13f, cx + mw / 2, mouthY + h * 0.13f, cx + mw / 2, mouthY - h * 0.02f)
                close()
            }
            drawPath(open, Mouth)
            drawPath(open, Ink, style = Stroke(line * 0.8f, join = StrokeJoin.Round))
        }
        EgglingMood.HUNGRY -> {
            drawOval(Ink, topLeft = Offset(cx - w * 0.035f, mouthY - h * 0.01f), size = Size(w * 0.07f, h * 0.08f))
            // A little drool drop
            val drop = Offset(cx + w * 0.05f, mouthY + h * 0.1f)
            val tear = Path().apply {
                moveTo(drop.x, drop.y - h * 0.06f)
                cubicTo(drop.x + w * 0.035f, drop.y, drop.x + w * 0.03f, drop.y + h * 0.03f, drop.x, drop.y + h * 0.03f)
                cubicTo(drop.x - w * 0.03f, drop.y + h * 0.03f, drop.x - w * 0.035f, drop.y, drop.x, drop.y - h * 0.06f)
                close()
            }
            drawPath(tear, Color(0xFF8FD3F4))
        }
        EgglingMood.GRUMPY -> drawArc(
            color = Ink,
            startAngle = 205f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(cx - mw / 2, mouthY),
            size = Size(mw, h * 0.11f),
            style = pen,
        )
        EgglingMood.SLEEPING -> drawOval(Ink, topLeft = Offset(cx - w * 0.025f, mouthY), size = Size(w * 0.05f, h * 0.04f))
        else -> drawArc(
            color = Ink,
            startAngle = 25f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(cx - mw / 2, mouthY - h * 0.07f),
            size = Size(mw, h * 0.1f),
            style = pen,
        )
    }
}

private fun DrawScope.drawFluff(body: Color, cx: Float, cy: Float, w: Float, h: Float, line: Float) {
    val puff = lerp(body, Color.White, 0.12f)
    for (i in 0 until 14) {
        val a = i / 14f * TAU
        sticker(oval(cx + cos(a) * w * 0.47f, cy + sin(a) * h * 0.47f, w * 0.26f, w * 0.26f), puff, line)
    }
}

private fun DrawScope.drawSpikes(cx: Float, cy: Float, w: Float, h: Float, line: Float, big: Boolean) {
    val color = Color(0xFFF0803A)
    val count = if (big) 5 else 2
    val length = if (big) h * 0.26f else h * 0.18f
    for (i in 0 until count) {
        val a = (if (big) 200f + i * 35f else 250f + i * 40f) * PI.toFloat() / 180f
        val base = Offset(cx + cos(a) * w * 0.4f, cy + sin(a) * h * 0.4f)
        val tip = Offset(cx + cos(a) * (w * 0.5f + length), cy + sin(a) * (h * 0.5f + length))
        val side = Offset(-sin(a), cos(a)) * (w * 0.1f)
        val spike = Path().apply {
            moveTo(base.x + side.x, base.y + side.y)
            lineTo(tip.x, tip.y)
            lineTo(base.x - side.x, base.y - side.y)
            close()
        }
        sticker(spike, color, line)
    }
}

private fun DrawScope.drawDroopyEars(body: Color, cx: Float, cy: Float, w: Float, h: Float, line: Float) {
    val ear = lerp(body, Color.Black, 0.1f)
    listOf(-1f, 1f).forEach { side ->
        val pivot = Offset(cx + side * w * 0.36f, cy - h * 0.2f)
        rotate(side * -22f, pivot = pivot) {
            sticker(oval(pivot.x + side * w * 0.06f, pivot.y + h * 0.28f, w * 0.2f, h * 0.62f), ear, line)
        }
    }
}

private fun DrawScope.drawHorns(glow: Color, cx: Float, cy: Float, w: Float, h: Float, line: Float, t: Float) {
    val pulse = 0.8f + 0.2f * sin(t * 3f)
    listOf(-1f, 1f).forEach { side ->
        val baseX = cx + side * w * 0.24f
        val top = cy - h * 0.42f
        val tip = Offset(baseX + side * w * 0.02f, top - h * 0.36f)
        val horn = Path().apply {
            moveTo(baseX - w * 0.08f, top + h * 0.06f)
            quadraticTo(baseX - side * w * 0.1f - w * 0.02f, top - h * 0.18f, tip.x, tip.y)
            quadraticTo(baseX + side * w * 0.02f, top - h * 0.12f, baseX + w * 0.08f, top + h * 0.06f)
            close()
        }
        drawCircle(
            brush = Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), Color.Transparent), tip, w * 0.13f * pulse),
            radius = w * 0.13f * pulse,
            center = tip,
        )
        sticker(horn, Gold, line)
        drawCircle(Color(0xFFFFF6C2), w * 0.035f * pulse, tip)
    }
}

/** A four-point twinkle */
private fun DrawScope.drawTwinkle(color: Color, center: Offset, r: Float) {
    val star = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x, center.y, center.x + r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + r)
        quadraticTo(center.x, center.y, center.x - r, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - r)
        close()
    }
    drawPath(star, color)
}

private fun DrawScope.drawSparkles(cx: Float, cy: Float, w: Float, t: Float) {
    for (i in 0 until 3) {
        val a = t * 0.9f + i * TAU / 3
        val p = Offset(cx + cos(a) * w * 0.72f, cy + sin(a) * w * 0.38f)
        drawTwinkle(Gold, p, w * 0.075f * (0.6f + 0.4f * sin(t * 4f + i)))
    }
}

private fun ghostPath(cx: Float, cy: Float, w: Float, h: Float, t: Float): Path = Path().apply {
    val top = cy - h / 2
    val bottom = cy + h * 0.58f
    moveTo(cx - w / 2, cy)
    cubicTo(cx - w / 2, top - h * 0.1f, cx + w / 2, top - h * 0.1f, cx + w / 2, cy)
    lineTo(cx + w / 2, bottom)
    val waves = 4
    for (i in 0 until waves) {
        val x0 = cx + w / 2 - w * i / waves
        val x1 = x0 - w / waves
        val dip = h * 0.12f * (1f + 0.3f * sin(t * 3f + i))
        quadraticTo((x0 + x1) / 2, bottom - dip, x1, bottom)
    }
    close()
}

private fun DrawScope.drawGhostTail(color: Color, x: Float, y: Float, w: Float, line: Float, t: Float) {
    val tail = Path().apply {
        moveTo(x, y)
        quadraticTo(x + w * 0.2f, y + sin(t * 2f) * w * 0.08f, x + w * 0.12f, y + w * 0.2f)
        quadraticTo(x + w * 0.02f, y + w * 0.1f, x - w * 0.02f, y + w * 0.12f)
        close()
    }
    sticker(tail, color, line)
}

private fun DrawScope.drawSprout(cx: Float, top: Float, w: Float, line: Float) {
    drawLine(Stem, Offset(cx, top + w * 0.02f), Offset(cx, top - w * 0.12f), line * 1.3f, StrokeCap.Round)
    listOf(-1f, 1f).forEach { side ->
        val pivot = Offset(cx, top - w * 0.12f)
        rotate(side * -25f, pivot = pivot) {
            sticker(oval(pivot.x + side * w * 0.11f, pivot.y - w * 0.02f, w * 0.22f, w * 0.12f), Leaf, line * 0.85f)
        }
    }
}

private fun DrawScope.drawOutfit(outfit: EgglingOutfit, cx: Float, cy: Float, w: Float, h: Float, line: Float) {
    val head = cy - h / 2
    when (outfit) {
        EgglingOutfit.BOW -> {
            val c = Color(0xFFF2707F)
            val knot = Offset(cx + w * 0.22f, head + h * 0.08f)
            listOf(-1f, 1f).forEach { side ->
                val wing = Path().apply {
                    moveTo(knot.x, knot.y)
                    cubicTo(
                        knot.x + side * w * 0.08f,
                        knot.y - h * 0.16f,
                        knot.x + side * w * 0.18f,
                        knot.y - h * 0.1f,
                        knot.x + side * w * 0.16f,
                        knot.y,
                    )
                    cubicTo(
                        knot.x + side * w * 0.18f,
                        knot.y + h * 0.1f,
                        knot.x + side * w * 0.08f,
                        knot.y + h * 0.16f,
                        knot.x,
                        knot.y,
                    )
                    close()
                }
                sticker(wing, c, line)
            }
            sticker(oval(knot.x, knot.y, w * 0.08f, w * 0.08f), lerp(c, Color.Black, 0.12f), line)
        }
        EgglingOutfit.SCARF -> {
            val c = Color(0xFFE5484D)
            val band = Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(cx - w * 0.44f, cy + h * 0.16f, cx + w * 0.44f, cy + h * 0.3f),
                        CornerRadius(h * 0.07f),
                    ),
                )
            }
            val tail = Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(cx - w * 0.3f, cy + h * 0.22f, cx - w * 0.17f, cy + h * 0.52f),
                        CornerRadius(w * 0.04f),
                    ),
                )
            }
            sticker(tail, lerp(c, Color.Black, 0.1f), line)
            sticker(band, c, line)
        }
        EgglingOutfit.HEADPHONES -> {
            val c = Color(0xFF8A78E0)
            val arc = Rect(cx - w * 0.46f, head - h * 0.12f, cx + w * 0.46f, head + h * 0.78f)
            drawArc(Outline, 185f, 170f, false, arc.topLeft, arc.size, style = Stroke(w * 0.08f, cap = StrokeCap.Round))
            drawArc(c, 185f, 170f, false, arc.topLeft, arc.size, style = Stroke(w * 0.08f - line * 2, cap = StrokeCap.Round))
            listOf(-1f, 1f).forEach { side ->
                sticker(oval(cx + side * w * 0.47f, cy - h * 0.04f, w * 0.18f, h * 0.3f), c, line)
            }
        }
        EgglingOutfit.WIZARD_HAT -> {
            val c = Color(0xFF7C5CD6)
            val hat = Path().apply {
                moveTo(cx - w * 0.26f, head + h * 0.1f)
                quadraticTo(cx - w * 0.05f, head - h * 0.3f, cx + w * 0.02f, head - h * 0.62f)
                quadraticTo(cx + w * 0.16f, head - h * 0.6f, cx + w * 0.22f, head - h * 0.5f)
                quadraticTo(cx + w * 0.12f, head - h * 0.4f, cx + w * 0.26f, head + h * 0.1f)
                close()
            }
            sticker(hat, c, line)
            sticker(oval(cx, head + h * 0.1f, w * 0.8f, h * 0.15f), c, line)
            drawRect(Gold, topLeft = Offset(cx - w * 0.22f, head - h * 0.02f), size = Size(w * 0.44f, h * 0.07f))
            drawStar(Gold, Offset(cx + w * 0.22f, head - h * 0.5f), w * 0.07f, line * 0.7f)
        }
        EgglingOutfit.CROWN -> {
            val crown = Path().apply {
                moveTo(cx - w * 0.22f, head + h * 0.06f)
                lineTo(cx - w * 0.25f, head - h * 0.2f)
                lineTo(cx - w * 0.11f, head - h * 0.06f)
                lineTo(cx, head - h * 0.26f)
                lineTo(cx + w * 0.11f, head - h * 0.06f)
                lineTo(cx + w * 0.25f, head - h * 0.2f)
                lineTo(cx + w * 0.22f, head + h * 0.06f)
                close()
            }
            sticker(crown, GoldDeep, line)
            sticker(oval(cx, head - h * 0.02f, w * 0.07f, w * 0.09f), Gem, line * 0.7f)
        }
    }
}

private fun DrawScope.drawProp(prop: EgglingProp, cx: Float, cy: Float, w: Float, h: Float, line: Float, t: Float) {
    val head = cy - h / 2
    when (prop) {
        EgglingProp.BEANIE -> {
            val c = Color(0xFF9B86E0)
            val cap = Path().apply {
                moveTo(cx - w * 0.4f, head + h * 0.2f)
                cubicTo(cx - w * 0.4f, head - h * 0.32f, cx + w * 0.4f, head - h * 0.32f, cx + w * 0.4f, head + h * 0.2f)
                close()
            }
            sticker(cap, c, line)
            val cuff = Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(cx - w * 0.43f, head + h * 0.1f, cx + w * 0.43f, head + h * 0.24f),
                        CornerRadius(h * 0.07f),
                    ),
                )
            }
            sticker(cuff, lerp(c, Color.Black, 0.1f), line)
            sticker(oval(cx, head - h * 0.2f, w * 0.16f, w * 0.16f), Color(0xFFE9B8E8), line)
        }
        EgglingProp.LANTERN -> {
            val hand = Offset(cx + w * 0.52f, cy + h * 0.12f)
            val swing = sin(t * 1.8f) * 8f
            rotate(swing, pivot = hand) {
                drawLine(Outline, hand, hand + Offset(0f, h * 0.1f), line, StrokeCap.Round)
                val glow = hand + Offset(0f, h * 0.25f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x88FFC75A), Color.Transparent), glow, w * 0.26f),
                    radius = w * 0.26f,
                    center = glow,
                )
                val body = Path().apply {
                    addRoundRect(
                        RoundRect(
                            Rect(hand.x - w * 0.08f, hand.y + h * 0.1f, hand.x + w * 0.08f, hand.y + h * 0.38f),
                            CornerRadius(w * 0.04f),
                        ),
                    )
                }
                sticker(body, Color(0xFFFFD98A), line)
                drawRect(Color(0xFF5A4636), topLeft = Offset(hand.x - w * 0.09f, hand.y + h * 0.08f), size = Size(w * 0.18f, h * 0.05f))
            }
        }
        EgglingProp.SUNGLASSES -> {
            val eyeY = cy - h * 0.02f
            val shades = Color(0xFF1B1B22)
            listOf(-1f, 1f).forEach { side ->
                val lens = Path().apply {
                    addRoundRect(
                        RoundRect(
                            Rect(cx + side * w * 0.17f - w * 0.12f, eyeY - h * 0.08f, cx + side * w * 0.17f + w * 0.12f, eyeY + h * 0.08f),
                            CornerRadius(w * 0.05f),
                        ),
                    )
                }
                drawPath(lens, shades)
            }
            drawLine(shades, Offset(cx - w * 0.06f, eyeY - h * 0.03f), Offset(cx + w * 0.06f, eyeY - h * 0.03f), line * 1.2f)
            drawLine(
                color = Color.White.copy(alpha = 0.55f),
                start = Offset(cx - w * 0.25f, eyeY - h * 0.03f),
                end = Offset(cx - w * 0.19f, eyeY - h * 0.055f),
                strokeWidth = line * 0.8f,
                cap = StrokeCap.Round,
            )
        }
        EgglingProp.UMBRELLA -> {
            val top = Offset(cx - w * 0.05f, head - h * 0.32f)
            drawLine(Outline, top, Offset(top.x, cy - h * 0.05f), line * 1.2f, StrokeCap.Round)
            val canopy = Path().apply {
                moveTo(top.x - w * 0.6f, top.y + h * 0.04f)
                cubicTo(top.x - w * 0.6f, top.y - h * 0.38f, top.x + w * 0.6f, top.y - h * 0.38f, top.x + w * 0.6f, top.y + h * 0.04f)
                quadraticTo(top.x + w * 0.4f, top.y - h * 0.05f, top.x + w * 0.2f, top.y + h * 0.04f)
                quadraticTo(top.x, top.y - h * 0.05f, top.x - w * 0.2f, top.y + h * 0.04f)
                quadraticTo(top.x - w * 0.4f, top.y - h * 0.05f, top.x - w * 0.6f, top.y + h * 0.04f)
                close()
            }
            sticker(canopy, Color(0xFF8E7BE0), line)
        }
        EgglingProp.BLOSSOM -> {
            val center = Offset(cx - w * 0.22f, head + h * 0.08f)
            for (i in 0 until 5) {
                val a = i / 5f * TAU - PI.toFloat() / 2
                sticker(
                    oval(center.x + cos(a) * w * 0.065f, center.y + sin(a) * w * 0.065f, w * 0.1f, w * 0.1f),
                    Color(0xFFFFB3CF),
                    line * 0.7f,
                )
            }
            drawCircle(Color(0xFFFFD36E), w * 0.035f, center)
        }
        EgglingProp.FOX_EARS -> {
            listOf(-1f, 1f).forEach { side ->
                val baseX = cx + side * w * 0.24f
                val ear = Path().apply {
                    moveTo(baseX - w * 0.13f, head + h * 0.14f)
                    lineTo(baseX + side * w * 0.05f, head - h * 0.32f)
                    lineTo(baseX + w * 0.13f, head + h * 0.14f)
                    close()
                }
                sticker(ear, Color(0xFFFF9A55), line)
                val inner = Path().apply {
                    moveTo(baseX - w * 0.055f, head + h * 0.08f)
                    lineTo(baseX + side * w * 0.035f, head - h * 0.16f)
                    lineTo(baseX + w * 0.055f, head + h * 0.08f)
                    close()
                }
                drawPath(inner, Color(0xFFFFF1E6))
            }
        }
        EgglingProp.HEADBAND -> {
            val y = cy - h * 0.34f
            val band = Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(cx - w * 0.46f, y, cx + w * 0.46f, y + h * 0.1f),
                        CornerRadius(h * 0.03f),
                    ),
                )
            }
            sticker(band, Color(0xFFF7F3EE), line)
            listOf(-1f, 1f).forEach { side ->
                sticker(oval(cx + w * 0.42f + side * w * 0.06f, y - h * 0.02f, w * 0.12f, h * 0.1f), Color(0xFFF7F3EE), line * 0.8f)
            }
            drawCircle(Gem, w * 0.035f, Offset(cx, y + h * 0.05f))
        }
        EgglingProp.BUBBLES -> {
            for (i in 0 until 3) {
                val rise = ((t * 0.35f + i / 3f) - floor(t * 0.35f + i / 3f))
                val p = Offset(cx + w * (0.4f + 0.1f * i), cy - h * rise)
                val r = w * (0.04f + 0.02f * i)
                drawCircle(Color(0xFFD9F1FF).copy(alpha = 0.6f * (1f - rise)), r, p)
                drawCircle(Color(0xFF8FB8F0).copy(alpha = 1f - rise), r, p, style = Stroke(line * 0.6f))
                drawCircle(Color.White.copy(alpha = 1f - rise), r * 0.25f, p + Offset(-r * 0.35f, -r * 0.35f))
            }
        }
    }
}

private fun DrawScope.drawStar(color: Color, center: Offset, r: Float, line: Float) {
    val star = Path()
    for (i in 0 until 10) {
        val a = -PI.toFloat() / 2 + i * PI.toFloat() / 5
        val rr = if (i % 2 == 0) r else r * 0.48f
        val p = center + Offset(cos(a), sin(a)) * rr
        if (i == 0) star.moveTo(p.x, p.y) else star.lineTo(p.x, p.y)
    }
    star.close()
    sticker(star, color, line)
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
        drawPath(
            z,
            Color(0xFF7C6CD6).copy(alpha = 0.85f * (1f - p)),
            style = Stroke(s * 0.012f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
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
            drawPath(heart, Color(0xFFF2707F).copy(alpha = 1f - progress))
            drawPath(heart, Outline.copy(alpha = 1f - progress), style = Stroke(s * 0.008f))
        }
    }
}
// KMK <--
