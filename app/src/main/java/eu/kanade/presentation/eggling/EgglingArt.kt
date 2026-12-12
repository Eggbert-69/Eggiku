package eu.kanade.presentation.eggling

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.eggling.EgglingForm
import eu.kanade.tachiyomi.data.eggling.EgglingMood
import eu.kanade.tachiyomi.data.eggling.EgglingSpecies
import eu.kanade.tachiyomi.data.eggling.EgglingStage
import eu.kanade.tachiyomi.data.eggling.EgglingState
import eu.kanade.tachiyomi.data.eggling.EgglingVisitor
import kotlinx.coroutines.delay
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

// KMK -->

/** Everything needed to draw an Eggling */
@Immutable
data class EgglingLook(
    val species: EgglingSpecies,
    val stage: EgglingStage,
    val form: EgglingForm?,
    val mood: EgglingMood,
    /** 0..1, how close the egg is to hatching */
    val warmth: Float,
) {
    @get:DrawableRes
    val art: Int get() = form?.art() ?: species.art(stage)
}

fun EgglingState.look(withMood: EgglingMood? = null): EgglingLook =
    EgglingLook(species = species, stage = stage, form = form, mood = withMood ?: mood(), warmth = warmth)

fun EgglingVisitor.look(): EgglingLook {
    val stage = EgglingStage.of(level)
    return EgglingLook(
        species = kind,
        stage = stage,
        form = EgglingForm.named(form).takeIf { stage == EgglingStage.ADULT },
        mood = EgglingMood.HAPPY,
        warmth = 0.5f,
    )
}

/** The painting of a species at a stage. Every painting is square with the ground at [GROUND] */
@DrawableRes
fun EgglingSpecies.art(stage: EgglingStage): Int {
    val stages = when (this) {
        EgglingSpecies.CHICK -> intArrayOf(
            R.drawable.eggling_chick_1,
            R.drawable.eggling_chick_2,
            R.drawable.eggling_chick_3,
            R.drawable.eggling_chick_4,
        )
        EgglingSpecies.OWLET -> intArrayOf(
            R.drawable.eggling_owlet_1,
            R.drawable.eggling_owlet_2,
            R.drawable.eggling_owlet_3,
            R.drawable.eggling_owlet_4,
        )
        EgglingSpecies.ALIEN -> intArrayOf(
            R.drawable.eggling_alien_1,
            R.drawable.eggling_alien_2,
            R.drawable.eggling_alien_3,
            R.drawable.eggling_alien_4,
        )
        EgglingSpecies.TURTLE -> intArrayOf(
            R.drawable.eggling_turtle_1,
            R.drawable.eggling_turtle_2,
            R.drawable.eggling_turtle_3,
            R.drawable.eggling_turtle_4,
        )
        EgglingSpecies.LADYBUG -> intArrayOf(
            R.drawable.eggling_ladybug_1,
            R.drawable.eggling_ladybug_2,
            R.drawable.eggling_ladybug_3,
            R.drawable.eggling_ladybug_4,
        )
        EgglingSpecies.DRAGON -> intArrayOf(
            R.drawable.eggling_dragon_1,
            R.drawable.eggling_dragon_2,
            R.drawable.eggling_dragon_3,
            R.drawable.eggling_dragon_4,
        )
    }
    return stages[stage.ordinal]
}

@DrawableRes
fun EgglingForm.art(): Int = when (this) {
    EgglingForm.HORROR -> R.drawable.eggling_form_horror
    EgglingForm.MYSTERY -> R.drawable.eggling_form_mystery
    EgglingForm.PSYCHOLOGICAL -> R.drawable.eggling_form_psychological
    EgglingForm.SCIFI -> R.drawable.eggling_form_scifi
    EgglingForm.SPORTS -> R.drawable.eggling_form_sports
    EgglingForm.HISTORICAL -> R.drawable.eggling_form_historical
    EgglingForm.SUPERNATURAL -> R.drawable.eggling_form_supernatural
    EgglingForm.SLICE_OF_LIFE -> R.drawable.eggling_form_slice_of_life
    EgglingForm.ROMANCE -> R.drawable.eggling_form_romance
    EgglingForm.COMEDY -> R.drawable.eggling_form_comedy
    EgglingForm.FANTASY -> R.drawable.eggling_form_fantasy
    EgglingForm.MARTIAL_ARTS -> R.drawable.eggling_form_martial_arts
    EgglingForm.BACK_AFTER_BREAK -> R.drawable.eggling_form_back_after_break
    EgglingForm.BINGE_READER -> R.drawable.eggling_form_binge_reader
    EgglingForm.SERIES_HOPPER -> R.drawable.eggling_form_series_hopper
    EgglingForm.RE_READER -> R.drawable.eggling_form_re_reader
    EgglingForm.STREAK_KEEPER -> R.drawable.eggling_form_streak_keeper
    EgglingForm.NIGHT_READER -> R.drawable.eggling_form_night_reader
    EgglingForm.EARLY_BIRD -> R.drawable.eggling_form_early_bird
    EgglingForm.WEEKEND_READER -> R.drawable.eggling_form_weekend_reader
    EgglingForm.SLOW_READER -> R.drawable.eggling_form_slow_reader
    EgglingForm.CLIFFHANGER -> R.drawable.eggling_form_cliffhanger
    EgglingForm.COMPLETIONIST -> R.drawable.eggling_form_completionist
    EgglingForm.HOARDER -> R.drawable.eggling_form_hoarder
}

/**
 * An Eggling that breathes, and hops (with hearts) when you pet it. With Motion > Eggling moves on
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
    val image = ImageBitmap.imageResource(look.art)
    val clock = remember { mutableFloatStateOf(STILL_AT) }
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
        val wiggle = if (lively && !still && look.mood != EgglingMood.SLEEPING) {
            val local = t % WIGGLE_EVERY_SECONDS
            if (local < WIGGLE_SECONDS) sin(local * TAU * 3f) * WIGGLE_DEGREES * (1f - local / WIGGLE_SECONDS) else 0f
        } else {
            0f
        }
        rotate(degrees = wiggle, pivot = Offset(size.width / 2, size.height / 2 + size.minDimension * (GROUND - 0.5f))) {
            drawEggling(look, image, t, hop)
        }
        if (since in 0f..HEARTS_SECONDS) drawHearts(since / HEARTS_SECONDS)
    }
}

/** A moment with nothing mid-move, for pictures that don't animate */
const val STILL_AT = 1.3f

/** How far down every painting the ground is */
private const val GROUND = 0.879f

private const val HELLO_DELAY_MILLIS = 250L
private const val WIGGLE_EVERY_SECONDS = 7f
private const val WIGGLE_SECONDS = 0.9f
private const val WIGGLE_DEGREES = 5f

private const val HOP_SECONDS = 0.6f
private const val HEARTS_SECONDS = 1.2f
private const val TAU = 6.2831855f

private val Glow = Color(0xFFFFD36E)
private val Heart = Color(0xFFF2707F)
private val HeartLine = Color(0xFF4A3426)

/**
 * Draws an Eggling filling this area (size-relative, so it works in the app and as a picture for the
 * widget). [image] is the look's [EgglingLook.art]; [t] is seconds, for breathing; [hop] is 0..1
 * through a hop, or below 0.
 */
fun DrawScope.drawEggling(look: EgglingLook, image: ImageBitmap, t: Float, hop: Float = -1f) {
    val s = size.minDimension
    val cx = size.width / 2
    val left = cx - s / 2
    val top = size.height / 2 - s / 2
    val ground = top + s * GROUND
    val egg = look.stage == EgglingStage.EGG
    val cheering = look.mood == EgglingMood.CHEERING

    val jump = when {
        hop >= 0f -> sin(hop * PI.toFloat()) * s * 0.1f
        cheering -> abs(sin(t * 5f)) * s * 0.035f
        else -> 0f
    }
    // Slow, deep breaths when asleep; an egg doesn't breathe
    val breath = when {
        egg -> 0f
        look.mood == EgglingMood.SLEEPING -> sin(t * 1.2f) * 0.022f
        else -> sin(t * 2.4f) * 0.014f
    }
    val squash = if (hop >= 0f) 0.07f * sin(hop * PI.toFloat() * 2f).coerceAtLeast(0f) else 0f
    val lean = when {
        // The closer to hatching, the more it rocks
        egg -> sin(t * (2f + 6f * look.warmth)) * look.warmth * 7f
        cheering -> sin(t * 5f) * 3f
        look.mood == EgglingMood.HUNGRY -> sin(t * 1.1f) * 3f
        // A grumpy shiver every few seconds
        look.mood == EgglingMood.GRUMPY && t % 4f < 0.4f -> sin(t * 45f) * 1.2f
        else -> 0f
    }

    drawShadow(cx, ground, s * (1f - jump / s * 2f))
    if (egg && look.warmth > 0f) {
        val center = Offset(cx, ground - s * 0.36f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Glow.copy(alpha = 0.5f * look.warmth), Color.Transparent),
                center,
                s * 0.48f,
            ),
            radius = s * 0.48f,
            center = center,
        )
    }
    translate(top = -jump) {
        rotate(lean, pivot = Offset(cx, ground)) {
            scale(1f - breath + squash, 1f + breath - squash, pivot = Offset(cx, ground)) {
                drawImage(
                    image = image,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(s.roundToInt(), s.roundToInt()),
                )
            }
        }
    }
    if (look.mood == EgglingMood.SLEEPING) drawSleepyZs(cx + s * 0.24f, top + s * 0.26f, s, t)
}

private fun DrawScope.drawShadow(cx: Float, ground: Float, s: Float) {
    drawOval(
        color = Color.Black.copy(alpha = 0.13f),
        topLeft = Offset(cx - s * 0.25f, ground - s * 0.025f),
        size = Size(s * 0.5f, s * 0.06f),
    )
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
    val s = size.minDimension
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
            drawPath(heart, Heart.copy(alpha = 1f - progress))
            drawPath(heart, HeartLine.copy(alpha = 1f - progress), style = Stroke(s * 0.008f))
        }
    }
}
// KMK <--
