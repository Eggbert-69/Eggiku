package tachiyomi.presentation.core.components.material

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

// KMK -->
/**
 * Eggiku theme effects: the little touches some themes have (rain, koi, fizz, beams, lanterns…).
 * Named after the themes they belong to. Only one is ever on, for the theme you're using.
 */
enum class EggikuEffect {
    LIBRARY_AT_MIDNIGHT,
    KOI_POND,
    OLD_ARCADE,
    RAINY_WINDOW,
    PARCHMENT_QUILL,
    DEEP_SPACE_STATION,
    AUTUMN_ORCHARD,
    PORCELAIN,
    VOLCANIC,
    EGG_CARTON,
    DESERT_DUSK,
    LIGHTHOUSE,
    CHERRY_COLA,
    SEA_GLASS,
    PAPER_LANTERN,
}

/** The effect for the current theme, or null when there's none or Theme effects is off */
val LocalEggikuEffect = staticCompositionLocalOf<EggikuEffect?> { null }

/** False while effects are paused (battery saver, phone hot, animations off): static touches stay, motion stops */
val LocalEggikuEffectMotion = staticCompositionLocalOf { true }

/** Things that happen elsewhere that effects react to */
object EggikuEffectEvents {
    private val mutableTaps = MutableSharedFlow<Offset>(extraBufferCapacity = 8)
    val taps: SharedFlow<Offset> = mutableTaps.asSharedFlow()

    private val mutableDocked = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val docked: SharedFlow<Unit> = mutableDocked.asSharedFlow()

    /** A finger touched the screen at [x], [y] (window pixels) */
    fun tap(x: Float, y: Float) {
        mutableTaps.tryEmit(Offset(x, y))
    }

    /** Downloads just finished */
    fun downloadsDone() {
        mutableDocked.tryEmit(Unit)
    }
}

/** True when this effect should animate right now */
@Composable
private fun animating(): Boolean = LocalEggikuEffectMotion.current

@Composable
private fun loop(durationMs: Int, label: String): Float {
    if (!animating()) return 0f
    val transition = rememberInfiniteTransition(label = label)
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMs, easing = LinearEasing)),
        label = label,
    )
    return value
}

// ---------- Behind empty and loading screens ----------

/** Koi swimming (Koi Pond), a lighthouse beam (Lighthouse) or heat shimmer (Desert Dusk) */
@Composable
fun EggikuScreenBackdrop(modifier: Modifier = Modifier) {
    val effect = LocalEggikuEffect.current ?: return
    val scheme = MaterialTheme.colorScheme
    when (effect) {
        EggikuEffect.KOI_POND -> {
            val t = loop(14_000, "koi")
            Canvas(modifier.fillMaxSize()) { drawKoi(t, scheme.primary, scheme.secondary) }
        }
        EggikuEffect.LIGHTHOUSE -> {
            val t = loop(9_000, "beam")
            Canvas(modifier.fillMaxSize()) { drawBeam(t, scheme.primary) }
        }
        EggikuEffect.DESERT_DUSK -> {
            val t = loop(5_000, "shimmer")
            Canvas(modifier.fillMaxSize()) { drawShimmer(t, scheme.tertiary) }
        }
        else -> Unit
    }
}

private fun DrawScope.drawKoi(t: Float, body: Color, spots: Color) {
    val cx = size.width / 2
    val cy = size.height / 2
    val r = minOf(size.width, size.height) * 0.32f
    repeat(2) { i ->
        val a = (t + i * 0.5f) * 2 * PI.toFloat()
        val x = cx + r * kotlin.math.cos(a)
        val y = cy + r * 0.6f * sin(a)
        val heading = Math.toDegrees((a + PI / 2).toDouble()).toFloat()
        rotate(heading, pivot = Offset(x, y)) {
            val len = 34.dp.toPx()
            val wid = 13.dp.toPx()
            val fish = Path().apply {
                moveTo(x, y - len / 2)
                cubicTo(x + wid, y - len / 4, x + wid * 0.6f, y + len / 4, x, y + len / 2)
                cubicTo(x - wid * 0.6f, y + len / 4, x - wid, y - len / 4, x, y - len / 2)
                close()
            }
            drawPath(fish, (if (i == 0) body else spots).copy(alpha = 0.35f))
            val tail = Path().apply {
                moveTo(x, y + len / 2 - 2)
                lineTo(x - wid * 0.6f, y + len / 2 + wid * 0.8f)
                lineTo(x + wid * 0.6f, y + len / 2 + wid * 0.8f)
                close()
            }
            drawPath(tail, (if (i == 0) body else spots).copy(alpha = 0.28f))
        }
    }
}

private fun DrawScope.drawBeam(t: Float, light: Color) {
    val origin = Offset(size.width * 0.08f, size.height * 0.2f)
    val sweep = sin(t * 2 * PI).toFloat() * 30f
    rotate(sweep, pivot = origin) {
        val beam = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(size.width * 1.4f, origin.y - size.height * 0.12f)
            lineTo(size.width * 1.4f, origin.y + size.height * 0.12f)
            close()
        }
        drawPath(beam, Brush.horizontalGradient(listOf(light.copy(alpha = 0.22f), Color.Transparent)))
    }
    drawCircle(light.copy(alpha = 0.5f), radius = 5.dp.toPx(), center = origin)
}

private fun DrawScope.drawShimmer(t: Float, sand: Color) {
    val lines = 6
    for (i in 0 until lines) {
        val y = size.height * (0.55f + i * 0.07f)
        val path = Path()
        var x = 0f
        path.moveTo(0f, y)
        while (x <= size.width) {
            path.lineTo(x, y + sin((x / size.width) * 8 * PI + t * 2 * PI + i).toFloat() * 3.dp.toPx())
            x += 12.dp.toPx()
        }
        drawPath(path, sand.copy(alpha = 0.16f - i * 0.02f), style = Stroke(1.5.dp.toPx()))
    }
}

// ---------- Pull to refresh ----------

/** Leaves (Autumn Orchard) or fizz bubbles (Cherry Cola) while a refresh runs */
@Composable
fun EggikuRefreshDecoration(refreshing: Boolean, modifier: Modifier = Modifier) {
    val effect = LocalEggikuEffect.current ?: return
    if (!refreshing || !animating()) return
    if (effect != EggikuEffect.AUTUMN_ORCHARD && effect != EggikuEffect.CHERRY_COLA) return
    val scheme = MaterialTheme.colorScheme
    val t = loop(2_400, "refresh")
    val seeds = remember { List(9) { Random(it * 31 + 7).let { r -> Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) } } }
    Canvas(modifier.fillMaxSize()) {
        seeds.forEach { (sx, speed, phase) ->
            val p = (t * (0.6f + speed * 0.8f) + phase) % 1f
            if (effect == EggikuEffect.AUTUMN_ORCHARD) {
                val x = size.width * sx + sin((p + phase) * 2 * PI).toFloat() * 18.dp.toPx()
                val y = p * size.height * 0.5f
                rotate(p * 360f, pivot = Offset(x, y)) {
                    drawOval(
                        color = (if (phase > 0.5f) scheme.primary else scheme.secondary).copy(alpha = 0.6f * (1 - p)),
                        topLeft = Offset(x - 6.dp.toPx(), y - 3.dp.toPx()),
                        size = Size(12.dp.toPx(), 6.dp.toPx()),
                    )
                }
            } else {
                val x = size.width * sx
                val y = size.height * 0.5f * (1 - p)
                drawCircle(
                    color = scheme.tertiary.copy(alpha = 0.55f * (1 - p)),
                    radius = (2 + speed * 3).dp.toPx(),
                    center = Offset(x, y),
                    style = Stroke(1.dp.toPx()),
                )
            }
        }
    }
}

// ---------- Behind the More tab header ----------

/** Swaying lanterns (Paper Lantern), cobalt line patterns (Porcelain) or a lamp glow (Library at Midnight) */
@Composable
fun EggikuHeroDecoration(modifier: Modifier = Modifier) {
    val effect = LocalEggikuEffect.current ?: return
    val scheme = MaterialTheme.colorScheme
    when (effect) {
        EggikuEffect.PAPER_LANTERN -> {
            val t = loop(4_200, "lanterns")
            Canvas(modifier.fillMaxSize()) {
                listOf(0.12f to 0f, 0.88f to 0.5f).forEach { (fx, phase) ->
                    val top = Offset(size.width * fx, 0f)
                    val swing = sin((t + phase) * 2 * PI).toFloat() * 6f
                    rotate(swing, pivot = top) {
                        val len = 26.dp.toPx()
                        drawLine(scheme.tertiary.copy(alpha = 0.6f), top, top.copy(y = len), 1.dp.toPx())
                        drawCircle(scheme.primary.copy(alpha = 0.18f), 22.dp.toPx(), top.copy(y = len + 14.dp.toPx()))
                        drawRoundRect(
                            color = scheme.primary.copy(alpha = 0.75f),
                            topLeft = Offset(top.x - 9.dp.toPx(), len),
                            size = Size(18.dp.toPx(), 26.dp.toPx()),
                            cornerRadius = CornerRadius(9.dp.toPx()),
                        )
                    }
                }
            }
        }
        EggikuEffect.PORCELAIN -> Canvas(modifier.fillMaxSize()) {
            val ink = scheme.primary.copy(alpha = 0.22f)
            val w = 2.dp.toPx()
            listOf(Offset(0f, 0f) to 1f, Offset(size.width, size.height) to -1f).forEach { (corner, dir) ->
                for (i in 1..3) {
                    val r = (14 * i).dp.toPx()
                    drawArc(
                        color = ink,
                        startAngle = if (dir > 0) 0f else 180f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(corner.x - r, corner.y - r),
                        size = Size(r * 2, r * 2),
                        style = Stroke(w),
                    )
                }
            }
        }
        EggikuEffect.LIBRARY_AT_MIDNIGHT -> Canvas(modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(scheme.primary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.85f, 0f),
                    radius = size.width * 0.55f,
                ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.85f, 0f),
            )
        }
        else -> Unit
    }
}

// ---------- Over the whole app ----------

/**
 * Drawn over everything and never touchable: rain on the top bar (Rainy Window), scanlines
 * (Old Arcade), paper grain (Parchment & Quill), ripples where you tap (Koi Pond), an ember glow
 * (Volcanic) and a docking ship when downloads finish (Deep Space Station).
 */
@Composable
fun EggikuAmbientOverlay(modifier: Modifier = Modifier) {
    val effect = LocalEggikuEffect.current ?: return
    val scheme = MaterialTheme.colorScheme
    when (effect) {
        EggikuEffect.OLD_ARCADE -> Canvas(modifier.fillMaxSize()) {
            val gap = 3.dp.toPx()
            var y = 0f
            while (y < size.height) {
                drawRect(Color.Black.copy(alpha = 0.06f), topLeft = Offset(0f, y), size = Size(size.width, 1f))
                y += gap
            }
        }
        EggikuEffect.PARCHMENT_QUILL -> {
            val grain = remember { List(900) { Random(it).let { r -> Offset(r.nextFloat(), r.nextFloat()) } } }
            Canvas(modifier.fillMaxSize()) {
                val ink = scheme.onSurface.copy(alpha = 0.035f)
                grain.forEach { drawCircle(ink, 0.9.dp.toPx(), Offset(it.x * size.width, it.y * size.height)) }
            }
        }
        EggikuEffect.VOLCANIC -> Canvas(modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, scheme.primary.copy(alpha = 0.10f)),
                    startY = size.height * 0.75f,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height * 0.75f),
                size = Size(size.width, size.height * 0.25f),
            )
        }
        EggikuEffect.RAINY_WINDOW -> if (animating()) Rain(modifier)
        EggikuEffect.KOI_POND -> if (animating()) Ripples(modifier)
        EggikuEffect.DEEP_SPACE_STATION -> if (animating()) Docking(modifier)
        else -> Unit
    }
}

@Composable
private fun Rain(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.secondary
    val t = loop(1_600, "rain")
    val drops = remember { List(16) { Random(it * 13 + 1).let { r -> Pair(r.nextFloat(), r.nextFloat()) } } }
    Canvas(modifier.fillMaxSize()) {
        // Only over the top bar, like a rainy window
        val band = 120.dp.toPx()
        drops.forEach { (fx, phase) ->
            val p = (t + phase) % 1f
            val x = size.width * fx
            val y = p * band
            drawLine(
                color = color.copy(alpha = 0.35f * (1 - p)),
                start = Offset(x, y),
                end = Offset(x - 2.dp.toPx(), y + 10.dp.toPx()),
                strokeWidth = 1.5.dp.toPx(),
            )
        }
    }
}

private class Ripple(val at: Offset, val start: Long)

@Composable
private fun Ripples(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.tertiary
    val ripples = remember { mutableStateListOf<Ripple>() }
    var now by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        EggikuEffectEvents.taps.collect { ripples += Ripple(it, withFrameMillis { ms -> ms }) }
    }
    // Only ticks while there are ripples to draw
    LaunchedEffect(ripples.size) {
        while (ripples.isNotEmpty()) {
            now = withFrameMillis { it }
            ripples.removeAll { now - it.start > RIPPLE_MS }
        }
    }
    if (ripples.isEmpty()) return
    Canvas(modifier.fillMaxSize()) {
        ripples.forEach { ripple ->
            val p = ((now - ripple.start).coerceAtLeast(0L) / RIPPLE_MS.toFloat()).coerceIn(0f, 1f)
            drawCircle(
                color = color.copy(alpha = 0.45f * (1 - p)),
                radius = 8.dp.toPx() + p * 46.dp.toPx(),
                center = ripple.at,
                style = Stroke(1.5.dp.toPx()),
            )
        }
    }
}

private const val RIPPLE_MS = 700L

@Composable
private fun Docking(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    var startedAt by remember { mutableStateOf(-1L) }
    var now by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        EggikuEffectEvents.docked.collect {
            startedAt = withFrameMillis { it }
            while (true) {
                now = withFrameMillis { it }
                if (now - startedAt > DOCK_MS) break
            }
            startedAt = -1L
        }
    }
    if (startedAt < 0) return
    Canvas(modifier.fillMaxSize()) {
        val p = ((now - startedAt) / DOCK_MS.toFloat()).coerceIn(0f, 1f)
        val dock = Offset(size.width / 2, size.height - 120.dp.toPx())
        // The ship glides in from the right and settles into its bay
        val ease = 1 - (1 - p) * (1 - p)
        val ship = Offset(dock.x + (1 - ease) * size.width * 0.6f, dock.y)
        val fade = if (p > 0.85f) (1 - p) / 0.15f else 1f
        drawRoundRect(
            color = scheme.secondary.copy(alpha = 0.5f * fade),
            topLeft = Offset(dock.x - 26.dp.toPx(), dock.y - 9.dp.toPx()),
            size = Size(52.dp.toPx(), 18.dp.toPx()),
            cornerRadius = CornerRadius(9.dp.toPx()),
            style = Stroke(1.5.dp.toPx()),
        )
        translate(ship.x, ship.y) {
            val hull = Path().apply {
                moveTo(-16.dp.toPx(), -5.dp.toPx())
                lineTo(16.dp.toPx(), 0f)
                lineTo(-16.dp.toPx(), 5.dp.toPx())
                close()
            }
            drawPath(hull, scheme.primary.copy(alpha = fade))
            drawCircle(scheme.secondary.copy(alpha = 0.6f * fade * (1 - ease)), 4.dp.toPx(), Offset(-18.dp.toPx(), 0f))
        }
    }
}

private const val DOCK_MS = 1_600L
// KMK <--
