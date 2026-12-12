package tachiyomi.presentation.core.components.material

import android.graphics.BitmapFactory
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// KMK -->

/** How strong theme effects are: how bright, and how many things move */
enum class EggikuEffectStrength(val alpha: Float, val amount: Float) {
    SUBTLE(0.55f, 0.5f),
    NORMAL(1f, 1f),
    BOLD(1.5f, 1.7f),
}

val LocalEggikuEffectStrength = staticCompositionLocalOf { EggikuEffectStrength.NORMAL }

/** Which colors effects use: the theme's, a slow rainbow, or plain white (black on light themes) */
enum class EggikuEffectColors { THEME, RAINBOW, MONO }

val LocalEggikuEffectColors = staticCompositionLocalOf { EggikuEffectColors.THEME }

/** What's behind every screen, under the effect */
enum class EggikuBackgroundStyle { PLAIN, MESH, PICTURE }

@Immutable
class EggikuBackground(
    val style: EggikuBackgroundStyle,
    /** The picture, for [EggikuBackgroundStyle.PICTURE] */
    val imagePath: String?,
    /** 0..100 */
    val blur: Int,
    /** 0..100: how much the theme's background color covers the picture */
    val dim: Int,
) {
    val visible: Boolean
        get() = when (style) {
            EggikuBackgroundStyle.PLAIN -> false
            EggikuBackgroundStyle.MESH -> true
            EggikuBackgroundStyle.PICTURE -> imagePath != null
        }
}

val LocalEggikuBackground = staticCompositionLocalOf<EggikuBackground?> { null }

/**
 * The [Scaffold] drawing the effect behind this content. A Scaffold inside it (same window, same
 * background) stays see-through so there's one effect behind the whole screen, not one per Scaffold.
 */
class EggikuBackdropOwner(val view: View, val color: Color)

val LocalEggikuBackdropOwner = staticCompositionLocalOf<EggikuBackdropOwner?> { null }

/** How solid list and settings cards are: see-through on Bold, so the effect shows through them */
@Composable
@ReadOnlyComposable
fun eggikuCardAlpha(): Float {
    if (LocalEggikuBackdropOwner.current == null) return 1f
    return when {
        LocalEggikuEffect.current != null && LocalEggikuEffectStrength.current == EggikuEffectStrength.BOLD ->
            BOLD_CARD_ALPHA
        LocalEggikuBackground.current?.visible == true -> BACKGROUND_CARD_ALPHA
        // KMK -->
        LocalEggikuComicWallpaper.current != null -> BACKGROUND_CARD_ALPHA
        // KMK <--
        else -> 1f
    }
}

/**
 * Section headers, tab rows and search bars sitting on a background picture or effect: see-through
 * instead of solid bars, so the backdrop carries on behind them
 */
@Composable
fun eggikuHeaderColor(base: Color = MaterialTheme.colorScheme.background): Color {
    if (LocalEggikuBackdropOwner.current == null) return base
    // KMK -->
    val wallpaper = LocalEggikuComicWallpaper.current != null
    // KMK <--
    val showing = LocalEggikuEffect.current != null || LocalEggikuBackground.current?.visible == true ||
        /* KMK --> */wallpaper/* KMK <-- */
    return if (showing) base.copy(alpha = HEADER_ALPHA) else base
}

private const val HEADER_ALPHA = 0.45f
private const val BOLD_CARD_ALPHA = 0.72f
private const val BACKGROUND_CARD_ALPHA = 0.8f

/** Seconds since the effect started; stands still while effects are paused */
@Composable
private fun rememberEffectClock(): FloatState {
    val motion = LocalEggikuEffectMotion.current
    val time = remember { mutableFloatStateOf(STILL_TIME) }
    LaunchedEffect(motion) {
        if (!motion) return@LaunchedEffect
        val offset = (time.floatValue * NANOS).toLong()
        val start = withFrameNanos { it } - offset
        // KMK -->
        // Backgrounds drift slowly, so ~30 fps is plenty: on the Fold's 120 Hz screen this redraws (and
        // re-blurs the glass on top) a quarter as often, while scrolling and taps stay at full speed
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - last >= FRAME_NANOS) {
                    last = now
                    time.floatValue = (now - start) / NANOS
                }
            }
        }
        // KMK <--
    }
    return time
}

private const val STILL_TIME = 7.3f
private const val NANOS = 1_000_000_000f

// KMK -->
private const val RAINBOW_STEPS_PER_SECOND = 15f

/** 26 ms lands on every 2nd frame at 60 Hz and every 4th at 120 Hz */
private const val FRAME_NANOS = 26_000_000L
// KMK <--
private const val TAU = 6.2831855f

/** Fixed random values for each moving thing */
private class Particle(
    val x: Float,
    val y: Float,
    val speed: Float,
    val phase: Float,
    val size: Float,
    val pick: Float,
)

private fun particles(count: Int, seed: Int): List<Particle> {
    val r = Random(seed)
    return List(count) {
        Particle(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat())
    }
}

private fun EggikuEffect.baseCount(): Int = when (this) {
    EggikuEffect.FROSTBITE -> 60
    EggikuEffect.TOKYO_NIGHT -> 70
    EggikuEffect.DEEP_SPACE_STATION -> 60
    EggikuEffect.THUNDERSTORM -> 70
    EggikuEffect.RAINY_WINDOW -> 45
    EggikuEffect.OLD_ARCADE -> 40
    EggikuEffect.CAMPFIRE -> 34
    EggikuEffect.CHERRY_COLA -> 30
    EggikuEffect.GOLDEN_HOUR -> 28
    EggikuEffect.SAKURA_DRIFT -> 24
    EggikuEffect.VOLCANIC -> 24
    EggikuEffect.EVERFOREST -> 22
    EggikuEffect.AUTUMN_ORCHARD -> 18
    EggikuEffect.LIBRARY_AT_MIDNIGHT -> 18
    EggikuEffect.BUBBLE_TEA -> 16
    EggikuEffect.PARCHMENT_QUILL -> 14
    EggikuEffect.PAPER_LANTERN -> 7
    EggikuEffect.SEA_GLASS -> 6
    EggikuEffect.RAMEN_NIGHT, EggikuEffect.ESPRESSO -> 5
    EggikuEffect.KOI_POND -> 3
    EggikuEffect.DEEP_SEA -> 30
    EggikuEffect.CLOUD_NINE -> 16
    EggikuEffect.KITSUNE -> 8
    EggikuEffect.MANGA_INK -> 10
    EggikuEffect.GILDED_GLASS -> 14
    EggikuEffect.OBSIDIAN_JADE -> 6
    EggikuEffect.ESTATE_MOGUL -> 10
    EggikuEffect.OCCULT_OVERDRIVE -> 12
    EggikuEffect.SECOND_BODY -> 4
    EggikuEffect.FORGE_GLOW -> 30
    EggikuEffect.GO_VIRAL -> 6
    EggikuEffect.SHADOW_MONARCH -> 22
    // KMK -->
    else -> when (material()) {
        EggikuMaterialKind.ARCANE -> 18
        EggikuMaterialKind.METAL, EggikuMaterialKind.SATIN -> 6
        null -> 8
    }
    // KMK <--
}

private class FxColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val ink: Color,
    val background: Color,
) {
    val dark = background.luminance() < 0.5f

    /** White on dark themes, a deep accent on light ones */
    val light: Color = if (dark) Color.White else lerp(ink, primary, 0.35f)

    // KMK -->
    /** The same colours, for the hero scenes (drawn on the Android canvas) */
    val heroPalette: EggikuHeroPalette by lazy(LazyThreadSafetyMode.NONE) {
        EggikuHeroPalette(primary.toArgb(), secondary.toArgb(), tertiary.toArgb(), light.toArgb(), background.toArgb())
    }

    private var rainbowCache: FxColors? = null
    private var rainbowStep = -1
    // KMK <--

    /** The same, in the colors picked under Effect colors */
    fun recolor(mode: EggikuEffectColors, t: Float): FxColors = when (mode) {
        EggikuEffectColors.THEME -> this
        EggikuEffectColors.MONO -> FxColors(light, light, light, ink, background)
        EggikuEffectColors.RAINBOW -> {
            // KMK -->
            // Hues only shift a few degrees a second, so the colours are reused between small steps
            val step = (t * RAINBOW_STEPS_PER_SECOND).toInt()
            rainbowCache?.takeIf { rainbowStep == step } ?: run {
                val value = if (dark) 1f else 0.7f
                val hsv = floatArrayOf(0f, 0.6f, value)
                val base = step / RAINBOW_STEPS_PER_SECOND * 24f
                fun hue(offset: Float): Color {
                    hsv[0] = ((base + offset) % 360f + 360f) % 360f
                    return Color(android.graphics.Color.HSVToColor(hsv))
                }
                FxColors(hue(0f), hue(120f), hue(240f), ink, background).also {
                    rainbowCache = it
                    rainbowStep = step
                }
            }
            // KMK <--
        }
    }
}

/**
 * Eggiku: the current theme's effect, filling the whole screen behind everything (drawn by [Scaffold],
 * empty and loading screens). Covers and text always stay on top.
 */
@Composable
fun EggikuEffectBackdrop(modifier: Modifier = Modifier) {
    val effect = LocalEggikuEffect.current ?: return
    val strength = LocalEggikuEffectStrength.current
    val scheme = MaterialTheme.colorScheme
    val colors = remember(scheme) {
        FxColors(scheme.primary, scheme.secondary, scheme.tertiary, scheme.onBackground, scheme.background)
    }
    val parts = remember(effect, strength) {
        particles((effect.baseCount() * strength.amount).roundToInt().coerceAtLeast(1), effect.ordinal * 7919 + 17)
    }
    val glyphs = if (effect == EggikuEffect.MATRIX) rememberGlyphs() else emptyList()
    val colorMode = LocalEggikuEffectColors.current
    val clock = rememberEffectClock()
    // KMK -->
    val heroScene = effect.heroScene()
    val heroWall = remember(heroScene) { heroScene?.let { EggikuHeroWall() } }
    val sprites = remember(effect) { effect.sprites() }
    val spriteImages = rememberSpriteImages(sprites)
    val drifting = remember(sprites, strength) {
        spriteSeeds(((sprites?.count ?: 0) * strength.amount).roundToInt(), effect.ordinal * 7919 + 17)
    }
    // KMK <--
    Canvas(modifier.fillMaxSize()) {
        val t = clock.floatValue
        val a = strength.alpha

        @Suppress("NAME_SHADOWING")
        val colors = colors.recolor(colorMode, t)
        // KMK -->
        // Painted effects keep it simple: only the drifting things, nothing else on top
        if (sprites != null && spriteImages != null) {
            val tint = when {
                colorMode != EggikuEffectColors.THEME -> colors.primary
                sprites.inked -> colors.ink
                else -> null
            }
            drawSprites(t, sprites, spriteImages, drifting, tint, a)
            return@Canvas
        }
        // KMK <--
        when (effect) {
            EggikuEffect.MANGA_INK -> drawMangaInk(t, colors, a)
            EggikuEffect.DEEP_SEA -> {
                drawStars(t, parts, colors, a * 0.7f, drift = 0f, square = false)
                drawJellyfish(t, parts, colors, a)
            }
            EggikuEffect.CLOUD_NINE -> drawClouds(t, parts, colors, a)
            EggikuEffect.KITSUNE -> drawFoxfire(t, parts, colors, a)
            EggikuEffect.GILDED_GLASS -> drawGildedGlass(t, parts, colors, a)
            EggikuEffect.SAKURA_DRIFT -> drawFalling(t, parts, colors, a, leaves = false)
            EggikuEffect.AUTUMN_ORCHARD -> drawFalling(t, parts, colors, a, leaves = true)
            EggikuEffect.FROSTBITE -> drawSnow(t, parts, colors, a)
            EggikuEffect.THUNDERSTORM -> {
                drawRain(t, parts, colors.secondary, a, heavy = true)
                drawLightning(t, colors, a)
            }
            EggikuEffect.RAINY_WINDOW -> {
                drawRain(t, parts, colors.secondary, a * 0.8f, heavy = false)
                drawDroplets(t, parts, colors, a)
            }
            EggikuEffect.CAMPFIRE -> drawEmbers(t, parts, colors, a, glow = 0.16f)
            EggikuEffect.VOLCANIC -> drawEmbers(t, parts, colors, a, glow = 0f)
            EggikuEffect.AURORA -> drawAurora(t, colors, a, strength.amount)
            EggikuEffect.BUBBLE_TEA -> drawBoba(t, parts, colors, a)
            EggikuEffect.CHERRY_COLA -> drawFizz(t, parts, colors, a)
            EggikuEffect.RAMEN_NIGHT, EggikuEffect.ESPRESSO -> drawSteam(t, parts, colors, a)
            EggikuEffect.MATRIX -> drawCode(t, glyphs, colors, a, strength.amount)
            EggikuEffect.MIDNIGHT_ARCADE -> drawNeonGrid(t, colors, a)
            EggikuEffect.GOLDEN_HOUR -> drawSunRays(t, parts, colors, a)
            EggikuEffect.EVERFOREST -> drawFireflies(t, parts, colors, a)
            EggikuEffect.TOKYO_NIGHT -> {
                drawStars(t, parts, colors, a, drift = 0f, square = false)
                drawShootingStar(t, colors, a)
            }
            EggikuEffect.DEEP_SPACE_STATION -> {
                drawStars(t, parts, colors, a, drift = 6f, square = false)
                drawShootingStar(t + 4f, colors, a * 0.7f)
            }
            EggikuEffect.OLD_ARCADE -> drawStars(t, parts, colors, a, drift = 0f, square = true)
            EggikuEffect.KOI_POND -> drawKoiSchool(t, parts, colors, a)
            EggikuEffect.LIGHTHOUSE -> drawLighthouse(t, colors, a)
            EggikuEffect.DESERT_DUSK -> drawHeatShimmer(t, colors, a, strength.amount)
            EggikuEffect.PAPER_LANTERN -> drawLanterns(t, parts, colors, a)
            EggikuEffect.PORCELAIN -> drawPorcelain(t, colors, a)
            EggikuEffect.LIBRARY_AT_MIDNIGHT -> drawLampGlow(t, parts, colors, a)
            EggikuEffect.SEA_GLASS -> drawCaustics(t, parts, colors, a)
            EggikuEffect.EGG_CARTON -> drawCartonDimples(colors, a)
            EggikuEffect.PARCHMENT_QUILL -> drawInkSpecks(t, parts, colors, a)
            EggikuEffect.OBSIDIAN_JADE -> drawJadeClouds(t, parts, colors, a)
            EggikuEffect.ESTATE_MOGUL -> drawBlueprint(t, parts, colors, a)
            EggikuEffect.OCCULT_OVERDRIVE -> drawOccult(t, parts, colors, a)
            EggikuEffect.SECOND_BODY -> drawStreetShine(t, colors, a)
            EggikuEffect.FORGE_GLOW -> drawEmbers(t, parts, colors, a, glow = 0.2f)
            EggikuEffect.GO_VIRAL -> drawLivePulse(t, parts, colors, a)
            EggikuEffect.SHADOW_MONARCH -> drawQuestGrid(t, parts, colors, a)
            // KMK -->
            else -> if (heroScene != null && heroWall != null) {
                drawIntoCanvas {
                    heroWall.draw(
                        it.nativeCanvas,
                        heroScene,
                        t,
                        size.width,
                        size.height,
                        density,
                        a,
                        colors.heroPalette,
                    )
                }
            } else {
                when (effect.material()) {
                    EggikuMaterialKind.ARCANE -> drawArcaneMotes(t, parts, colors, a)
                    EggikuMaterialKind.METAL -> drawMetalSheen(t, parts, colors, a, glints = true)
                    EggikuMaterialKind.SATIN -> drawMetalSheen(t, parts, colors, a, glints = false)
                    null -> Unit
                }
            }
            // KMK <--
        }
    }
}

private fun Float.fract(): Float = this - floor(this)

private fun wrap(value: Float, max: Float): Float = ((value % max) + max) % max

private fun Color.tint(alpha: Float, cap: Float = 1f): Color = copy(alpha = min(cap, alpha.coerceAtLeast(0f)))

// ---------- Falling things ----------

/** Cherry blossom petals, or autumn leaves */
private fun DrawScope.drawFalling(t: Float, parts: List<Particle>, c: FxColors, a: Float, leaves: Boolean) {
    val w = size.width
    val h = size.height
    val margin = 30.dp.toPx()
    parts.forEach { p ->
        val fall = (if (leaves) 0.045f else 0.035f) + p.speed * 0.05f
        val y = -margin + (t * fall + p.phase).fract() * (h + margin * 2)
        val sway = sin(t * (0.6f + p.speed) + p.phase * TAU) * (22f + 22f * p.size).dp.toPx()
        val x = wrap(p.x * w + sway + t * 8.dp.toPx(), w + margin * 2) - margin
        val len = ((if (leaves) 12f else 9f) + 8f * p.size).dp.toPx()
        val color = when {
            leaves && p.pick < 0.33f -> c.primary
            leaves && p.pick < 0.66f -> c.secondary
            leaves -> c.tertiary
            p.pick > 0.75f -> c.tertiary
            else -> c.primary
        }
        val spin = t * (40f + 90f * p.speed) * (if (p.pick > 0.5f) 1f else -1f) + p.phase * 360f
        rotate(spin, pivot = Offset(x, y)) {
            drawOval(
                color = color.tint((0.32f + 0.25f * p.size) * a, 0.9f),
                topLeft = Offset(x - len / 2, y - len * 0.3f),
                size = Size(len, len * (if (leaves) 0.5f else 0.62f)),
            )
            if (leaves) {
                drawLine(color.tint(0.5f * a, 0.9f), Offset(x - len / 2, y), Offset(x + len / 2, y), 1.dp.toPx())
            }
        }
    }
}

private fun DrawScope.drawSnow(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    parts.forEach { p ->
        val fall = 0.03f + p.speed * 0.06f
        val y = ((t * fall + p.phase).fract() * 1.1f - 0.05f) * h
        val x = wrap(p.x * w + sin(t * (0.5f + p.speed) + p.phase * 9f) * 14.dp.toPx(), w)
        val r = (1.2f + 2.8f * p.size).dp.toPx()
        drawCircle(c.light.tint((0.3f + 0.45f * p.size) * a, 0.95f), r, Offset(x, y))
    }
}

private fun DrawScope.drawRain(t: Float, parts: List<Particle>, color: Color, a: Float, heavy: Boolean) {
    val w = size.width
    val h = size.height
    val len = (if (heavy) 24f else 15f).dp.toPx()
    val slant = (if (heavy) 7f else 4f).dp.toPx()
    parts.forEach { p ->
        val speed = 0.9f + p.speed * 0.9f
        val y = ((t * speed + p.phase).fract() * 1.15f - 0.1f) * h
        val x = p.x * w
        drawLine(
            color = color.tint((0.16f + 0.22f * p.size) * a, 0.85f),
            start = Offset(x, y),
            end = Offset(x - slant, y + len),
            strokeWidth = (1f + p.size).dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** Raindrops slowly sliding down the window */
private fun DrawScope.drawDroplets(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    parts.take(10).forEach { p ->
        val x = p.x * w
        val y = (t * (0.02f + 0.03f * p.speed) + p.phase).fract() * h
        val r = (2.5f + 3f * p.size).dp.toPx()
        drawLine(c.light.tint(0.1f * a, 0.4f), Offset(x, y - 34.dp.toPx()), Offset(x, y), r * 0.6f, StrokeCap.Round)
        drawCircle(c.light.tint(0.28f * a, 0.7f), r, Offset(x, y))
    }
}

private fun DrawScope.drawLightning(t: Float, c: FxColors, a: Float) {
    val period = 8.5f
    val k = floor(t / period).toInt()
    val r = Random(k * 31 + 5)
    val local = t - k * period - r.nextFloat() * 3f
    if (local < 0f || local > 0.6f) return
    val flash = when {
        local < 0.08f -> 1f
        local < 0.16f -> 0.25f
        local < 0.26f -> 0.85f
        else -> (0.6f - local) / 0.34f * 0.4f
    }
    val light = if (c.dark) Color.White else c.primary
    drawRect(light.tint(0.12f * flash * a, 0.3f))
    val w = size.width
    val h = size.height
    val bolt = Path().apply {
        var x = w * (0.2f + r.nextFloat() * 0.6f)
        var y = 0f
        moveTo(x, y)
        while (y < h * 0.55f) {
            y += h * 0.06f
            x += (r.nextFloat() - 0.5f) * 56.dp.toPx()
            lineTo(x, y)
        }
    }
    drawPath(bolt, light.tint(0.18f * flash * a, 0.5f), style = Stroke(12.dp.toPx(), cap = StrokeCap.Round))
    drawPath(
        bolt,
        light.tint(0.75f * flash * a),
        style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

// ---------- Rising things ----------

private fun DrawScope.drawEmbers(t: Float, parts: List<Particle>, c: FxColors, a: Float, glow: Float) {
    val w = size.width
    val h = size.height
    if (glow > 0f) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, c.primary.tint(glow * a, 0.4f)),
                startY = h * 0.6f,
                endY = h,
            ),
            topLeft = Offset(0f, h * 0.6f),
            size = Size(w, h * 0.4f),
        )
    }
    parts.forEach { p ->
        val prog = (t * (0.06f + p.speed * 0.1f) + p.phase).fract()
        val y = h * (1.02f - prog * 0.95f)
        val x = wrap(p.x * w + sin(t * 1.7f + p.phase * 12f) * (10f + 14f * prog).dp.toPx(), w)
        val fade = (1f - prog) * (if (prog < 0.08f) prog / 0.08f else 1f)
        val color = lerp(c.primary, c.tertiary, p.pick)
        val r = (1.2f + 2.2f * p.size).dp.toPx()
        drawCircle(color.tint(0.22f * fade * a, 0.5f), r * 3f, Offset(x, y))
        drawCircle(color.tint(0.85f * fade * a), r, Offset(x, y))
    }
}

private fun DrawScope.drawBoba(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val pearl = lerp(c.secondary, Color.Black, if (c.dark) 0.35f else 0.55f)
    parts.forEach { p ->
        val y = h * (1.08f - (t * (0.02f + 0.03f * p.speed) + p.phase).fract() * 1.16f)
        val x = wrap(p.x * w + sin(t * 0.9f + p.phase * 8f) * 12.dp.toPx(), w)
        val r = (6f + 6f * p.size).dp.toPx()
        drawCircle(pearl.tint(0.5f * a, 0.9f), r, Offset(x, y))
        drawCircle(Color.White.tint(0.22f * a, 0.6f), r * 0.3f, Offset(x - r * 0.35f, y - r * 0.35f))
    }
}

private fun DrawScope.drawFizz(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    parts.forEach { p ->
        val prog = (t * (0.12f + 0.2f * p.speed) + p.phase).fract()
        val y = h * (1.02f - prog * 1.05f)
        val x = wrap(p.x * w + sin(t * 3f + p.phase * 10f) * 4.dp.toPx(), w)
        val r = (1.5f + 3.5f * p.size).dp.toPx()
        drawCircle(c.tertiary.tint(0.5f * a * (1f - prog * 0.6f), 0.9f), r, Offset(x, y), style = Stroke(1.2.dp.toPx()))
    }
}

/** Curls of steam rising from the bottom of the screen */
private fun DrawScope.drawSteam(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val steam = if (c.dark) Color.White else c.ink
    val step = 14.dp.toPx()
    parts.forEach { p ->
        val baseX = w * (0.1f + 0.8f * p.x)
        val top = h * (0.22f + 0.22f * p.size)
        val path = Path()
        var y = h + 10.dp.toPx()
        path.moveTo(baseX, y)
        while (y > top) {
            y -= step
            val k = (h - y) / (h - top)
            val x = baseX + sin(y / h * 9f - t * (1.1f + 0.5f * p.speed) + p.phase * TAU) * (8f + 30f * k).dp.toPx()
            path.lineTo(x, y)
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, steam.tint(0.1f * a, 0.35f)),
                startY = top,
                endY = h,
            ),
            style = Stroke((14f + 12f * p.size).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

// ---------- Skies ----------

private fun DrawScope.drawAurora(t: Float, c: FxColors, a: Float, amount: Float) {
    val w = size.width
    val h = size.height
    val bands = listOf(c.primary, c.tertiary, c.secondary)
    val count = if (amount < 0.8f) 2 else 3
    val step = 16.dp.toPx()
    val edge = 40.dp.toPx()
    for (i in 0 until count) {
        val base = h * (0.16f + 0.11f * i)
        val path = Path()
        var x = -edge
        while (x <= w + edge) {
            val y = base +
                sin(x / w * 2.4f * PI.toFloat() + t * (0.25f + 0.07f * i) + i * 1.7f) * 36.dp.toPx() +
                sin(x / w * 5.1f * PI.toFloat() - t * 0.4f + i) * 12.dp.toPx()
            if (x == -edge) path.moveTo(x, y) else path.lineTo(x, y)
            x += step
        }
        drawPath(path, bands[i].tint(0.09f * a, 0.4f), style = Stroke(90.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, bands[i].tint(0.13f * a, 0.5f), style = Stroke(40.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, bands[i].tint(0.22f * a, 0.7f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawStars(t: Float, parts: List<Particle>, c: FxColors, a: Float, drift: Float, square: Boolean) {
    val w = size.width
    val h = size.height
    parts.forEach { p ->
        val x = wrap(p.x * w - t * drift * (0.4f + p.size) * density, w)
        val y = p.y * h * 0.9f
        val twinkle = 0.3f + 0.7f * ((sin(t * (0.7f + 1.6f * p.speed) + p.phase * TAU) + 1f) / 2f)
        val r = (0.7f + 1.5f * p.size).dp.toPx()
        val color = (if (p.pick > 0.85f) c.tertiary else c.light).tint(0.65f * twinkle * a)
        if (square) {
            drawRect(color, topLeft = Offset(x - r, y - r), size = Size(r * 2, r * 2))
        } else {
            drawCircle(color, r, Offset(x, y))
        }
    }
}

private fun DrawScope.drawShootingStar(t: Float, c: FxColors, a: Float) {
    val period = 9f
    val k = floor(t / period).toInt()
    val r = Random(k * 13 + 3)
    val local = (t - k * period - r.nextFloat() * 5f) / 0.9f
    if (local < 0f || local > 1f) return
    val w = size.width
    val h = size.height
    val start = Offset(w * (0.35f + r.nextFloat() * 0.65f), h * (0.05f + r.nextFloat() * 0.3f))
    val length = sqrt(1f + 0.45f * 0.45f)
    val dir = Offset(-1f / length, 0.45f / length)
    val head = start + dir * (local * w * 0.6f)
    val tail = head - dir * 90.dp.toPx()
    drawLine(
        brush = Brush.linearGradient(
            listOf(Color.Transparent, c.light.tint(0.9f * (1f - local) * a)),
            start = tail,
            end = head,
        ),
        start = tail,
        end = head,
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

/** Synthwave: a neon grid running toward you under a striped sun */
private fun DrawScope.drawNeonGrid(t: Float, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.62f
    val sunR = w * 0.22f
    drawArc(
        brush = Brush.verticalGradient(
            listOf(c.tertiary.tint(0.32f * a, 0.8f), c.primary.tint(0.32f * a, 0.8f)),
            startY = horizon - sunR,
            endY = horizon,
        ),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(w / 2 - sunR, horizon - sunR),
        size = Size(sunR * 2, sunR * 2),
    )
    for (i in 1..4) {
        val y = horizon - sunR * (0.12f * i)
        drawLine(c.background, Offset(w / 2 - sunR, y), Offset(w / 2 + sunR, y), (1f + i * 0.8f).dp.toPx())
    }
    val glowHeight = 40.dp.toPx()
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, c.tertiary.tint(0.2f * a, 0.6f), Color.Transparent),
            startY = horizon - glowHeight,
            endY = horizon + glowHeight,
        ),
        topLeft = Offset(0f, horizon - glowHeight),
        size = Size(w, glowHeight * 2),
    )
    val rows = 12
    val move = (t * 0.6f).fract()
    for (i in 0 until rows) {
        val z = (i + move) / rows
        val y = horizon + (h - horizon) * z * z
        drawLine(c.primary.tint(0.05f + 0.45f * a * z, 0.9f), Offset(0f, y), Offset(w, y), (1f + z).dp.toPx())
    }
    val columns = 14
    for (j in -columns..columns) {
        drawLine(
            color = c.primary.tint(0.28f * a, 0.8f),
            start = Offset(w / 2 + j * (w / columns) * 0.08f, horizon),
            end = Offset(w / 2 + j * (w / columns) * 1.2f, h),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

private fun DrawScope.drawSunRays(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val origin = Offset(w * 0.95f, -h * 0.05f)
    val sway = sin(t * 0.15f) * 4f
    val reach = h * 1.6f
    for (i in 0 until 6) {
        val half = (18f * (1 + i % 2)).dp.toPx()
        rotate(100f + i * 14f + sway, pivot = origin) {
            val ray = Path().apply {
                moveTo(origin.x, origin.y)
                lineTo(origin.x + reach, origin.y - half)
                lineTo(origin.x + reach, origin.y + half)
                close()
            }
            drawPath(
                ray,
                Brush.horizontalGradient(
                    listOf(c.primary.tint(0.14f * a, 0.5f), Color.Transparent),
                    startX = origin.x,
                    endX = origin.x + reach * 0.85f,
                ),
            )
        }
    }
    drawMotes(t, parts, c.primary, a)
}

/** Dust drifting and twinkling in the light */
private fun DrawScope.drawMotes(t: Float, parts: List<Particle>, color: Color, a: Float) {
    val w = size.width
    val h = size.height
    parts.forEach { p ->
        val x = wrap(p.x * w + t * (4f + 6f * p.speed).dp.toPx(), w)
        val y = wrap(p.y * h + sin(t * 0.4f + p.phase * 7f) * 16.dp.toPx() - t * (2f + 3f * p.speed).dp.toPx(), h)
        val twinkle = 0.5f + 0.5f * sin(t * (1f + p.speed * 2f) + p.phase * TAU)
        drawCircle(color.tint((0.15f + 0.5f * twinkle) * a), (1f + 1.8f * p.size).dp.toPx(), Offset(x, y))
    }
}

private fun DrawScope.drawFireflies(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val glow = lerp(c.tertiary, Color(0xFFE8F57A), 0.5f)
    val radius = 14.dp.toPx()
    parts.forEach { p ->
        val x = p.x * w + sin(t * (0.2f + 0.25f * p.speed) + p.phase * TAU) * 46.dp.toPx() +
            sin(t * 0.9f + p.phase * 3f) * 8.dp.toPx()
        val y = (0.2f + 0.75f * p.y) * h + cos(t * (0.17f + 0.2f * p.size) + p.phase * 4f) * 34.dp.toPx()
        val blink = ((sin(t * (0.8f + p.speed) + p.phase * 12f) + 1f) / 2f).pow(3)
        if (blink < 0.02f) return@forEach
        val center = Offset(x, y)
        drawCircle(
            brush = Brush.radialGradient(listOf(glow.tint(0.35f * blink * a, 0.8f), Color.Transparent), center, radius),
            radius = radius,
            center = center,
        )
        drawCircle(glow.tint(0.95f * blink * min(a, 1f)), 2.2.dp.toPx(), center)
    }
}

// ---------- The originals, now everywhere and bigger ----------

private fun DrawScope.drawKoiSchool(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    parts.forEachIndexed { i, p ->
        val cx = w * (0.25f + 0.5f * p.x)
        val cy = h * (0.25f + 0.5f * p.y)
        val rx = w * (0.22f + 0.15f * p.size)
        val ry = h * (0.12f + 0.1f * p.speed)
        val turn = if (p.pick > 0.5f) 1f else -1f
        val angle = (t * (0.05f + 0.04f * p.speed) * turn + p.phase) * TAU
        val x = cx + rx * cos(angle)
        val y = cy + ry * sin(angle)
        val heading = Math.toDegrees(atan2(ry * cos(angle) * turn, -rx * sin(angle) * turn).toDouble()).toFloat() + 90f
        val body = if (i % 2 == 0) c.primary else c.secondary
        val len = (36f + 18f * p.size).dp.toPx()
        val wid = len * 0.38f
        rotate(heading, pivot = Offset(x, y)) {
            val fish = Path().apply {
                moveTo(x, y - len / 2)
                cubicTo(x + wid, y - len / 4, x + wid * 0.6f, y + len / 4, x, y + len / 2)
                cubicTo(x - wid * 0.6f, y + len / 4, x - wid, y - len / 4, x, y - len / 2)
                close()
            }
            drawPath(fish, body.tint(0.42f * a, 0.85f))
            drawCircle(c.tertiary.tint(0.4f * a, 0.8f), wid * 0.22f, Offset(x + wid * 0.15f, y - len * 0.1f))
            rotate(sin(t * 6f + p.phase * 10f) * 18f, pivot = Offset(x, y + len / 2)) {
                val tail = Path().apply {
                    moveTo(x, y + len / 2 - 2f)
                    lineTo(x - wid * 0.6f, y + len / 2 + wid * 0.9f)
                    lineTo(x + wid * 0.6f, y + len / 2 + wid * 0.9f)
                    close()
                }
                drawPath(tail, body.tint(0.34f * a, 0.8f))
            }
        }
    }
}

private fun DrawScope.drawLighthouse(t: Float, c: FxColors, a: Float) {
    val origin = Offset(size.width * 0.08f, size.height * 0.2f)
    val sweep = sin(t / 9f * TAU) * 34f
    rotate(sweep, pivot = origin) {
        val beam = Path().apply {
            moveTo(origin.x, origin.y)
            lineTo(size.width * 1.5f, origin.y - size.height * 0.16f)
            lineTo(size.width * 1.5f, origin.y + size.height * 0.16f)
            close()
        }
        drawPath(beam, Brush.horizontalGradient(listOf(c.primary.tint(0.3f * a, 0.6f), Color.Transparent)))
    }
    drawCircle(c.primary.tint(0.25f * a, 0.5f), 18.dp.toPx(), origin)
    drawCircle(c.primary.tint(0.8f * a), 6.dp.toPx(), origin)
}

private fun DrawScope.drawHeatShimmer(t: Float, c: FxColors, a: Float, amount: Float) {
    val lines = (8 * amount).roundToInt().coerceAtLeast(4)
    val step = 12.dp.toPx()
    for (i in 0 until lines) {
        val y = size.height * (0.4f + i * 0.55f / lines)
        val path = Path()
        var x = 0f
        path.moveTo(0f, y)
        while (x <= size.width) {
            path.lineTo(x, y + sin((x / size.width) * 8 * PI + t / 5f * TAU + i).toFloat() * 4.dp.toPx())
            x += step
        }
        drawPath(path, c.tertiary.tint((0.24f - i * 0.12f / lines) * a, 0.6f), style = Stroke(1.8.dp.toPx()))
    }
}

private fun DrawScope.drawLanterns(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    listOf(0.1f to 0f, 0.9f to 0.5f).forEach { (fx, phase) ->
        val top = Offset(w * fx, 0f)
        rotate(sin((t / 4.2f + phase) * TAU) * 6f, pivot = top) {
            val len = 34.dp.toPx()
            drawLine(c.tertiary.tint(0.6f * a, 0.9f), top, top.copy(y = len), 1.dp.toPx())
            drawCircle(c.primary.tint(0.2f * a, 0.5f), 30.dp.toPx(), top.copy(y = len + 17.dp.toPx()))
            drawRoundRect(
                color = c.primary.tint(0.8f * a),
                topLeft = Offset(top.x - 12.dp.toPx(), len),
                size = Size(24.dp.toPx(), 34.dp.toPx()),
                cornerRadius = CornerRadius(12.dp.toPx()),
            )
        }
    }
    // Sky lanterns drifting up
    parts.forEach { p ->
        val prog = (t * (0.015f + 0.02f * p.speed) + p.phase).fract()
        val y = h * (1.05f - prog * 1.1f)
        val x = wrap(p.x * w + sin(t * 0.5f + p.phase * 6f) * 10.dp.toPx(), w)
        val s = (10f + 8f * p.size).dp.toPx()
        val fade = 1f - prog * 0.6f
        val center = Offset(x, y)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(c.primary.tint(0.3f * a * fade, 0.6f), Color.Transparent),
                center,
                s * 2f,
            ),
            radius = s * 2f,
            center = center,
        )
        drawRoundRect(
            color = c.primary.tint(0.7f * a * fade),
            topLeft = Offset(x - s * 0.4f, y - s / 2),
            size = Size(s * 0.8f, s),
            cornerRadius = CornerRadius(s * 0.3f),
        )
    }
}

private fun DrawScope.drawPorcelain(t: Float, c: FxColors, a: Float) {
    val ink = c.primary.tint(0.24f * a, 0.6f)
    val stroke = Stroke(2.dp.toPx())
    listOf(Offset(0f, 0f) to 1f, Offset(size.width, size.height) to -1f).forEach { (corner, dir) ->
        for (i in 1..5) {
            val r = (18 * i).dp.toPx()
            drawArc(
                color = ink,
                startAngle = if (dir > 0) 0f else 180f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(corner.x - r, corner.y - r),
                size = Size(r * 2, r * 2),
                style = stroke,
            )
        }
    }
    // A slowly turning medallion
    val center = Offset(size.width * 0.5f, size.height * 0.72f)
    rotate(t * 3f, pivot = center) {
        listOf(40f, 62f, 84f).forEach { drawCircle(ink, it.dp.toPx(), center, style = stroke) }
        for (k in 0 until 8) {
            rotate(k * 45f, pivot = center) {
                drawOval(
                    color = ink,
                    topLeft = Offset(center.x - 7.dp.toPx(), center.y - 80.dp.toPx()),
                    size = Size(14.dp.toPx(), 30.dp.toPx()),
                    style = stroke,
                )
            }
        }
    }
}

private fun DrawScope.drawLampGlow(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val center = Offset(size.width * 0.85f, 0f)
    val radius = size.width * 0.8f
    val flicker = 1f + 0.06f * sin(t * 2.3f) + 0.03f * sin(t * 7.1f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(c.primary.tint(0.24f * a * flicker, 0.5f), Color.Transparent),
            center,
            radius,
        ),
        radius = radius,
        center = center,
    )
    drawMotes(t, parts, c.primary, a * 0.8f)
}

private fun DrawScope.drawCaustics(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    parts.forEachIndexed { i, p ->
        val center = Offset(
            p.x * size.width + sin(t * 0.12f + p.phase * 6f) * 60.dp.toPx(),
            p.y * size.height + cos(t * 0.1f + p.phase * 4f) * 60.dp.toPx(),
        )
        val radius = (90f + 80f * p.size).dp.toPx()
        val color = if (i % 2 == 0) c.primary else c.tertiary
        drawCircle(
            brush = Brush.radialGradient(listOf(color.tint(0.14f * a, 0.4f), Color.Transparent), center, radius),
            radius = radius,
            center = center,
        )
    }
}

private fun DrawScope.drawCartonDimples(c: FxColors, a: Float) {
    val spacing = 64.dp.toPx()
    val r = 20.dp.toPx()
    val shade = c.ink.tint(0.06f * a, 0.2f)
    var y = spacing / 2
    var row = 0
    while (y < size.height + r) {
        var x = if (row % 2 == 0) spacing / 2 else spacing
        while (x < size.width + r) {
            drawCircle(shade, r, Offset(x, y))
            drawCircle(c.primary.tint(0.08f * a, 0.25f), r, Offset(x, y), style = Stroke(1.5.dp.toPx()))
            x += spacing
        }
        y += spacing * 0.87f
        row++
    }
}

private fun DrawScope.drawInkSpecks(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    parts.forEach { p ->
        val show = (sin(t * 0.3f * (0.5f + p.speed) + p.phase * TAU) + 1f) / 2f
        drawCircle(
            color = c.ink.tint(0.12f * show * a, 0.3f),
            radius = (2f + 5f * p.size).dp.toPx(),
            center = Offset(p.x * size.width, p.y * size.height),
        )
    }
}

// ---------- Wave six ----------

/** Screentone dots fading in from the corners, and speed lines that flash now and then */
private fun DrawScope.drawMangaInk(t: Float, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val step = 11.dp.toPx()
    val maxR = step * 0.42f
    val ink = c.ink.tint(0.16f * a, 0.4f)
    // Halftone in the bottom-right corner, dots shrinking toward the middle
    var y = h * 0.55f
    while (y < h + step) {
        var x = w * 0.35f
        while (x < w + step) {
            val reach = ((x - w * 0.35f) / (w * 0.65f) + (y - h * 0.55f) / (h * 0.45f)) / 2f
            val r = maxR * reach.coerceIn(0f, 1f)
            if (r > 0.6f) drawCircle(ink, r, Offset(x, y))
            x += step
        }
        y += step
    }
    // Speed lines toward a point, for a moment every few seconds
    val period = 6.5f
    val k = floor(t / period).toInt()
    val local = t - k * period
    if (local < 0.7f) {
        val r = Random(k * 17 + 11)
        val focus = Offset(w * (0.3f + r.nextFloat() * 0.4f), h * (0.25f + r.nextFloat() * 0.4f))
        val fade = if (local < 0.15f) local / 0.15f else (0.7f - local) / 0.55f
        val reach = sqrt(w * w + h * h)
        repeat(36) { i ->
            val angle = i / 36f * TAU + r.nextFloat() * 0.08f
            val dir = Offset(cos(angle), sin(angle))
            val inner = reach * (0.18f + r.nextFloat() * 0.12f)
            drawLine(
                color = c.ink.tint(0.22f * fade * a, 0.5f),
                start = focus + dir * inner,
                end = focus + dir * reach,
                strokeWidth = (1f + r.nextFloat() * 2.5f).dp.toPx(),
            )
        }
    }
}

/** Glowing jellyfish pulsing their way up */
private fun DrawScope.drawJellyfish(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    parts.take(5).forEachIndexed { i, p ->
        val prog = (t * (0.012f + 0.012f * p.speed) + p.phase).fract()
        val pulse = (sin(t * (1.6f + p.speed) + p.phase * TAU) + 1f) / 2f
        val cx = wrap(p.x * w + sin(t * 0.3f + p.phase * 5f) * 24.dp.toPx(), w)
        val cy = h * (1.15f - prog * 1.3f)
        val bell = (22f + 16f * p.size).dp.toPx() * (1f + 0.08f * pulse)
        val color = if (i % 2 == 0) c.primary else c.secondary
        val center = Offset(cx, cy)
        drawCircle(
            brush = Brush.radialGradient(listOf(color.tint(0.22f * a, 0.5f), Color.Transparent), center, bell * 2.2f),
            radius = bell * 2.2f,
            center = center,
        )
        drawArc(
            color = color.tint(0.45f * a, 0.85f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(cx - bell, cy - bell * (0.85f - 0.1f * pulse)),
            size = Size(bell * 2, bell * (1.7f - 0.2f * pulse)),
        )
        for (k in 0 until 4) {
            val baseX = cx - bell * 0.7f + k * bell * 0.47f
            val tentacle = Path()
            tentacle.moveTo(baseX, cy)
            var ty = cy
            while (ty < cy + bell * 2.4f) {
                ty += 6.dp.toPx()
                tentacle.lineTo(baseX + sin(ty / bell * 2.2f - t * 2.4f + k) * bell * 0.18f, ty)
            }
            drawPath(tentacle, color.tint(0.3f * a, 0.7f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** Soft pastel clouds drifting across, with the odd sparkle */
private fun DrawScope.drawClouds(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val margin = 160.dp.toPx()
    parts.take(7).forEachIndexed { i, p ->
        val x = wrap(p.x * (w + margin * 2) + t * (5f + 9f * p.speed).dp.toPx(), w + margin * 2) - margin
        val y = h * (0.08f + 0.84f * p.y)
        val s = (34f + 30f * p.size).dp.toPx()
        val color = when (i % 3) {
            0 -> c.primary
            1 -> c.secondary
            else -> c.tertiary
        }.tint(0.16f * a, 0.45f)
        drawCircle(color, s, Offset(x, y))
        drawCircle(color, s * 0.75f, Offset(x - s * 0.95f, y + s * 0.25f))
        drawCircle(color, s * 0.8f, Offset(x + s * 0.95f, y + s * 0.2f))
        drawCircle(color, s * 0.6f, Offset(x + s * 0.3f, y - s * 0.55f))
    }
    parts.drop(7).forEach { p ->
        val twinkle = ((sin(t * (1.2f + p.speed * 2f) + p.phase * TAU) + 1f) / 2f).pow(2)
        val center = Offset(p.x * w, p.y * h)
        val arm = (3f + 4f * p.size).dp.toPx() * twinkle
        val color = c.light.tint(0.6f * twinkle * a)
        drawLine(color, center - Offset(arm, 0f), center + Offset(arm, 0f), 1.4.dp.toPx(), StrokeCap.Round)
        drawLine(color, center - Offset(0f, arm), center + Offset(0f, arm), 1.4.dp.toPx(), StrokeCap.Round)
    }
}

/**
 * Gilded Glass: a deep red glow in one corner and a blue one in the other, slowly drifting, a band of
 * light that sweeps across now and then like a reflection on glass, and a few gold glints
 */
private fun DrawScope.drawGildedGlass(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val warm = if (c.dark) Color(0xFF8A1C33) else c.secondary
    val cool = if (c.dark) Color(0xFF24456E) else c.tertiary
    val drift = sin(t * 0.07f)
    val red = Offset(w * (0.05f + 0.08f * drift), h * (0.06f + 0.04f * cos(t * 0.05f)))
    drawCircle(
        brush = Brush.radialGradient(listOf(warm.tint(0.55f * a, 0.6f), Color.Transparent), red, w * 1.1f),
        radius = w * 1.1f,
        center = red,
    )
    val blue = Offset(w * (0.95f - 0.08f * drift), h * (0.38f + 0.05f * sin(t * 0.06f)))
    drawCircle(
        brush = Brush.radialGradient(listOf(cool.tint(0.5f * a, 0.55f), Color.Transparent), blue, w * 0.95f),
        radius = w * 0.95f,
        center = blue,
    )
    // The reflection: a soft diagonal band crossing the screen every few seconds
    val cycle = (t % SHEEN_SECONDS) / SHEEN_SECONDS
    if (cycle < SHEEN_PART) {
        val p = cycle / SHEEN_PART
        val across = -w + p * (w + h) * 1.4f
        val band = w * 0.35f
        val shine = c.light.tint(0.09f * a * sin(p * PI.toFloat()), 0.12f)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, shine, Color.Transparent),
                start = Offset(across, 0f),
                end = Offset(across + band, band),
            ),
        )
    }
    // Gold glints that twinkle in place
    parts.forEach { pt ->
        val twinkle = sin(t * (1.2f + pt.speed) + pt.phase * TAU)
        if (twinkle < 0.6f) return@forEach
        val glow = (twinkle - 0.6f) / 0.4f
        val center = Offset(w * pt.x, h * pt.y)
        val r = (2f + 3f * pt.size).dp.toPx() * glow
        val gold = c.primary.tint(0.7f * a * glow, 0.8f)
        val reach = r * 2.2f
        drawLine(gold, center - Offset(reach, 0f), center + Offset(reach, 0f), 1.2f)
        drawLine(gold, center - Offset(0f, reach), center + Offset(0f, reach), 1.2f)
        drawCircle(Color.White.tint(0.8f * a * glow, 0.9f), r * 0.45f, center)
    }
}

private const val SHEEN_SECONDS = 9f
private const val SHEEN_PART = 0.35f

/** Blue fox fire: flickering flames floating in slow circles */
private fun DrawScope.drawFoxfire(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    parts.forEach { p ->
        val orbit = (40f + 50f * p.size).dp.toPx()
        val angle = t * (0.15f + 0.1f * p.speed) * (if (p.pick > 0.5f) 1f else -1f) + p.phase * TAU
        val x = w * (0.15f + 0.7f * p.x) + cos(angle) * orbit
        val y = h * (0.2f + 0.65f * p.y) + sin(angle) * orbit * 0.6f
        val flicker = 0.75f + 0.25f * sin(t * (7f + 5f * p.speed) + p.phase * 20f)
        val r = (9f + 6f * p.size).dp.toPx() * flicker
        val center = Offset(x, y)
        drawCircle(
            brush = Brush.radialGradient(listOf(c.primary.tint(0.35f * a, 0.7f), Color.Transparent), center, r * 3.2f),
            radius = r * 3.2f,
            center = center,
        )
        val flame = Path().apply {
            moveTo(x, y - r * 2f)
            cubicTo(x + r * 0.9f, y - r * 0.8f, x + r, y + r * 0.6f, x, y + r)
            cubicTo(x - r, y + r * 0.6f, x - r * 0.9f, y - r * 0.8f, x, y - r * 2f)
            close()
        }
        drawPath(flame, c.primary.tint(0.6f * a, 0.9f))
        drawCircle(Color.White.tint(0.55f * a * flicker, 0.9f), r * 0.35f, Offset(x, y + r * 0.2f))
    }
}

// ---------- Backgrounds ----------

/** A picture, or the theme's colors slowly moving, behind every screen (drawn by [Scaffold]) */
@Composable
fun EggikuBackgroundLayer(background: EggikuBackground, modifier: Modifier = Modifier) {
    when (background.style) {
        EggikuBackgroundStyle.PLAIN -> Unit
        EggikuBackgroundStyle.MESH -> MeshBackground(modifier)
        EggikuBackgroundStyle.PICTURE -> PictureBackground(background, modifier)
    }
}

@Composable
private fun MeshBackground(modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val clock = rememberEffectClock()
    Canvas(modifier.fillMaxSize()) {
        val t = clock.floatValue
        val blobs = listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.primary)
        blobs.forEachIndexed { i, color ->
            val center = Offset(
                size.width * (0.5f + 0.45f * sin(t * 0.07f * (1f + i * 0.3f) + i * 1.9f)),
                size.height * (0.5f + 0.45f * cos(t * 0.05f * (1f + i * 0.25f) + i * 2.6f)),
            )
            val radius = size.maxDimension * (if (i % 2 == 0) 0.55f else 0.45f)
            drawCircle(
                brush = Brush.radialGradient(listOf(color.copy(alpha = 0.3f), Color.Transparent), center, radius),
                radius = radius,
                center = center,
            )
        }
    }
}

/** One decoded copy of the background picture, shared by every screen */
private object PictureCache {
    var key: String? = null
    var image: ImageBitmap? = null

    fun load(path: String): ImageBitmap? {
        val file = File(path)
        val key = path + ":" + file.lastModified()
        if (key == this.key) return image
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_PICTURE_SIDE) {
            sample *= 2
        }
        val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        image = bitmap?.asImageBitmap()
        this.key = key
        return image
    }
}

private const val MAX_PICTURE_SIDE = 1600

@Composable
private fun PictureBackground(background: EggikuBackground, modifier: Modifier) {
    val path = background.imagePath ?: return
    val image by produceState(PictureCache.image.takeIf { PictureCache.key?.startsWith(path) == true }, path) {
        value = withContext(Dispatchers.IO) { runCatching { PictureCache.load(path) }.getOrNull() }
    }
    val bitmap = image ?: return
    val dim = MaterialTheme.colorScheme.background.copy(alpha = background.dim / 100f)
    Box(modifier) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .blur((background.blur * 0.3f).dp),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(dim),
        )
    }
}

// ---------- Code rain ----------

private const val GLYPHS = "ｱｲｳｴｵｶｷｸｹｺｻｼｽｾｿﾀﾁﾂﾃﾄﾅﾆﾇﾈﾉ0123456789"

@Composable
private fun rememberGlyphs(): List<TextLayoutResult> {
    val measurer = rememberTextMeasurer()
    return remember(measurer) {
        val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        GLYPHS.map { measurer.measure(it.toString(), style) }
    }
}

/** A fixed random number from 0 to 1 for [i] */
private fun noise(i: Int): Float {
    var x = i * 374761393 + 668265263
    x = (x xor (x ushr 13)) * 1274126177
    return ((x xor (x ushr 16)) and 0xFFFFFF) / 16777216f
}

private fun DrawScope.drawCode(t: Float, glyphs: List<TextLayoutResult>, c: FxColors, a: Float, amount: Float) {
    if (glyphs.isEmpty()) return
    val columnWidth = 16.dp.toPx()
    val rowHeight = 17.dp.toPx()
    val columns = (size.width / columnWidth).toInt() + 1
    val trail = 14
    val head = lerp(c.primary, c.light, 0.6f)
    for (col in 0 until columns) {
        if (noise(col * 3) > 0.6f * amount) continue
        val speed = 0.18f + noise(col * 3 + 1) * 0.25f
        val fall = (t * speed + noise(col * 3 + 2)).fract() * (size.height + trail * rowHeight)
        val headRow = (fall / rowHeight).toInt()
        for (k in 0 until trail) {
            val row = headRow - k
            val y = row * rowHeight
            if (y < -rowHeight || y > size.height) continue
            val flicker = if (k == 0) (t * 6f).toInt() else 0
            val glyph = glyphs[((col * 31 + row * 17 + flicker) and 0x7FFFFFFF) % glyphs.size]
            val alpha = if (k == 0) 0.85f else 0.5f * (1f - k / trail.toFloat())
            drawText(
                textLayoutResult = glyph,
                color = if (k == 0) head else c.primary,
                topLeft = Offset(col * columnWidth, y),
                alpha = min(1f, alpha * a * 0.7f),
            )
        }
    }
}

// ---------- Taps ----------

private enum class BurstShape { DOT, PETAL, RING, SPARKLE, SQUARE }

private class BurstStyle(val shape: BurstShape, val gravity: Float, val color: (FxColors) -> Color)

private fun EggikuEffect.burst(): BurstStyle? = when (this) {
    EggikuEffect.SAKURA_DRIFT -> BurstStyle(BurstShape.PETAL, 0.5f) { it.primary }
    EggikuEffect.AUTUMN_ORCHARD -> BurstStyle(BurstShape.PETAL, 0.8f) { it.secondary }
    EggikuEffect.FROSTBITE -> BurstStyle(BurstShape.DOT, 0.3f) { it.light }
    EggikuEffect.CAMPFIRE, EggikuEffect.VOLCANIC -> BurstStyle(BurstShape.DOT, -0.8f) { it.primary }
    EggikuEffect.EVERFOREST -> BurstStyle(BurstShape.DOT, -0.2f) { lerp(it.tertiary, Color(0xFFE8F57A), 0.5f) }
    EggikuEffect.PAPER_LANTERN, EggikuEffect.LIBRARY_AT_MIDNIGHT -> BurstStyle(BurstShape.DOT, -0.3f) { it.primary }
    EggikuEffect.TOKYO_NIGHT, EggikuEffect.DEEP_SPACE_STATION, EggikuEffect.AURORA, EggikuEffect.GOLDEN_HOUR ->
        BurstStyle(BurstShape.SPARKLE, 0f) { it.light }
    EggikuEffect.THUNDERSTORM -> BurstStyle(BurstShape.SPARKLE, 0f) { it.secondary }
    EggikuEffect.BUBBLE_TEA, EggikuEffect.CHERRY_COLA -> BurstStyle(BurstShape.RING, -0.6f) { it.tertiary }
    EggikuEffect.MATRIX, EggikuEffect.OLD_ARCADE, EggikuEffect.MIDNIGHT_ARCADE ->
        BurstStyle(BurstShape.SQUARE, 0f) { it.primary }
    EggikuEffect.RAMEN_NIGHT, EggikuEffect.ESPRESSO -> BurstStyle(BurstShape.RING, -0.4f) { it.light }
    EggikuEffect.MANGA_INK -> BurstStyle(BurstShape.SPARKLE, 0f) { it.ink }
    EggikuEffect.DEEP_SEA -> BurstStyle(BurstShape.RING, -0.5f) { it.primary }
    EggikuEffect.CLOUD_NINE -> BurstStyle(BurstShape.SPARKLE, -0.2f) { it.primary }
    EggikuEffect.KITSUNE -> BurstStyle(BurstShape.DOT, -0.6f) { it.primary }
    else -> null
}

private class Burst(val at: Offset, val start: Long, val seed: Int)

/** A little burst where you tap: petals, sparks, snow, bubbles… (drawn on top, for a moment) */
@Composable
internal fun EggikuTapBursts(effect: EggikuEffect, modifier: Modifier = Modifier) {
    val style = effect.burst() ?: return
    val strength = LocalEggikuEffectStrength.current
    val scheme = MaterialTheme.colorScheme
    val colors = remember(scheme) {
        FxColors(scheme.primary, scheme.secondary, scheme.tertiary, scheme.onBackground, scheme.background)
    }
    val bursts = remember { mutableStateListOf<Burst>() }
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        EggikuEffectEvents.taps.collect { bursts += Burst(it, withFrameMillis { ms -> ms }, Random.nextInt()) }
    }
    // Only ticks while there are bursts to draw
    LaunchedEffect(bursts.size) {
        while (bursts.isNotEmpty()) {
            now = withFrameMillis { it }
            bursts.removeAll { now - it.start > BURST_MS }
        }
    }
    if (bursts.isEmpty()) return
    val colorMode = LocalEggikuEffectColors.current
    Canvas(modifier.fillMaxSize()) {
        val color = style.color(colors.recolor(colorMode, now / 1000f))
        val count = (9 * strength.amount).roundToInt().coerceAtLeast(5)
        bursts.forEach { burst ->
            val p = ((now - burst.start).coerceAtLeast(0L) / BURST_MS.toFloat()).coerceIn(0f, 1f)
            val ease = 1f - (1f - p) * (1f - p)
            val r = Random(burst.seed)
            repeat(count) { i ->
                val angle = (i / count.toFloat() + r.nextFloat() * 0.15f) * TAU
                val distance = (18f + 36f * r.nextFloat()).dp.toPx() * ease
                val pos = burst.at +
                    Offset(cos(angle), sin(angle)) * distance +
                    Offset(0f, style.gravity * p * p * 40.dp.toPx())
                val tint = color.tint((1f - p) * 0.9f)
                val s = (2.5f + 2.5f * r.nextFloat()).dp.toPx()
                when (style.shape) {
                    BurstShape.DOT -> drawCircle(tint, s * 0.7f, pos)
                    BurstShape.RING -> drawCircle(tint, s, pos, style = Stroke(1.2.dp.toPx()))
                    BurstShape.SQUARE -> drawRect(tint, topLeft = pos - Offset(s / 2, s / 2), size = Size(s, s))
                    BurstShape.PETAL -> rotate(angle * 57.3f + p * 180f, pivot = pos) {
                        drawOval(tint, topLeft = pos - Offset(s, s * 0.6f), size = Size(s * 2, s * 1.2f))
                    }
                    BurstShape.SPARKLE -> {
                        val arm = s * 1.4f
                        drawLine(tint, pos - Offset(arm, 0f), pos + Offset(arm, 0f), 1.2.dp.toPx(), StrokeCap.Round)
                        drawLine(tint, pos - Offset(0f, arm), pos + Offset(0f, arm), 1.2.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        }
    }
}

private const val BURST_MS = 800L
// KMK <--

// KMK -->
// ---------- Comic Universe finishes ----------

/** Arcane: tiny motes of light that drift up and fade, in the theme's three colours */
private fun DrawScope.drawArcaneMotes(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    parts.forEach { p ->
        val life = (t * (0.05f + p.speed * 0.05f) + p.phase).fract()
        // Each mote rises a little way, glowing in then out
        val fade = sin(life * PI.toFloat())
        val center = Offset(w * p.x, h * p.y - life * 70.dp.toPx())
        val color = when {
            p.pick < 0.45f -> c.primary
            p.pick < 0.8f -> c.secondary
            else -> c.tertiary
        }
        val r = (1.2f + 1.6f * p.size).dp.toPx()
        drawCircle(color.tint(0.16f * a * fade, 0.2f), r * 3.2f, center)
        drawCircle(color.tint(0.75f * a * fade, 0.85f), r, center)
    }
}

/** Metal and satin: a soft band of light that sweeps across now and then; metal also catches glints */
private fun DrawScope.drawMetalSheen(t: Float, parts: List<Particle>, c: FxColors, a: Float, glints: Boolean) {
    val w = size.width
    val h = size.height
    val cycle = (t % SHEEN_SECONDS) / SHEEN_SECONDS
    if (cycle < SHEEN_PART) {
        val p = cycle / SHEEN_PART
        val across = -w + p * (w + h) * 1.4f
        val band = w * 0.3f
        val shine = c.light.tint(0.07f * a * sin(p * PI.toFloat()), 0.1f)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, shine, Color.Transparent),
                start = Offset(across, 0f),
                end = Offset(across + band, band),
            ),
        )
    }
    if (!glints) return
    parts.forEach { pt ->
        val twinkle = sin(t * (0.9f + pt.speed) + pt.phase * TAU)
        if (twinkle < 0.75f) return@forEach
        val glow = (twinkle - 0.75f) / 0.25f
        val center = Offset(w * pt.x, h * pt.y)
        val reach = (5f + 5f * pt.size).dp.toPx() * glow
        val spark = c.primary.tint(0.55f * a * glow, 0.6f)
        drawLine(spark, center - Offset(reach, 0f), center + Offset(reach, 0f), 1.2f)
        drawLine(spark, center - Offset(0f, reach * 0.6f), center + Offset(0f, reach * 0.6f), 1.2f)
        drawCircle(c.light.tint(0.7f * a * glow, 0.8f), 1.4.dp.toPx(), center)
    }
}

// ---------- Manga and manhwa themes, and Imperial Jade ----------

/** Imperial Jade: a jade glow at the edges and slow auspicious cloud swirls */
private fun DrawScope.drawJadeClouds(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val edge = c.primary.tint(0.16f * a, 0.3f)
    drawRect(Brush.verticalGradient(listOf(edge, Color.Transparent), endY = h * 0.18f))
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, edge), startY = h * 0.82f, endY = h))
    drawRect(Brush.horizontalGradient(listOf(edge, Color.Transparent), endX = w * 0.14f))
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, edge), startX = w * 0.86f, endX = w))
    val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
    parts.forEach { p ->
        val unit = (26f + 22f * p.size).dp.toPx()
        val x = wrap(p.x * w + t * (5f + 6f * p.speed).dp.toPx(), w + unit * 6) - unit * 3
        val y = h * (0.1f + 0.8f * p.y) + sin(t * 0.2f + p.phase * TAU) * 10.dp.toPx()
        val color = (if (p.pick > 0.7f) c.secondary else c.primary).tint(0.2f * a, 0.4f)
        // A xiangyun cloud: three curls on a long tail
        val path = Path().apply {
            moveTo(x - unit * 2.2f, y + unit * 0.5f)
            lineTo(x + unit * 1.6f, y + unit * 0.5f)
        }
        drawPath(path, color, style = stroke)
        listOf(-1.1f to 0.62f, 0f to 0.8f, 1.05f to 0.58f).forEach { (dx, r) ->
            val cx = x + unit * dx
            val cy = y + unit * (0.5f - r)
            drawArc(color, 180f, 270f, false, Offset(cx - unit * r, cy - unit * r), Size(unit * r * 2, unit * r * 2), style = stroke)
            drawArc(
                color,
                90f,
                270f,
                false,
                Offset(cx - unit * r * 0.4f, cy - unit * r * 0.4f),
                Size(unit * r * 0.8f, unit * r * 0.8f),
                style = stroke,
            )
        }
    }
}

/** Estate Mogul: a blueprint grid drawing itself, with the odd coin glint */
private fun DrawScope.drawBlueprint(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val step = 36.dp.toPx()
    val line = c.tertiary.tint(0.1f * a, 0.25f)
    val cycle = (t * 0.05f).fract()
    val drawn = ease01(cycle * 1.6f)
    var x = 0f
    var i = 0
    while (x < w) {
        val len = h * ease01(drawn * 1.4f - (i % 7) * 0.05f)
        drawLine(line, Offset(x, 0f), Offset(x, len), 1.dp.toPx())
        x += step
        i++
    }
    var y = 0f
    i = 0
    while (y < h) {
        val len = w * ease01(drawn * 1.4f - (i % 9) * 0.04f)
        drawLine(line, Offset(0f, y), Offset(len, y), 1.dp.toPx())
        y += step
        i++
    }
    parts.forEach { p ->
        val k = (t * (0.08f + 0.06f * p.speed) + p.phase).fract()
        val glint = (1f - kotlin.math.abs(k - 0.5f) * 2f).let { it * it * it }
        val center = Offset(p.x * w, p.y * h)
        val r = (5f + 4f * p.size).dp.toPx()
        drawCircle(c.secondary.tint(0.25f * glint * a, 0.5f), r, center)
        drawLine(c.light.tint(0.6f * glint * a), center - Offset(r * 1.6f, 0f), center + Offset(r * 1.6f, 0f), 1.dp.toPx())
        drawLine(c.light.tint(0.6f * glint * a), center - Offset(0f, r * 1.6f), center + Offset(0f, r * 1.6f), 1.dp.toPx())
    }
}

/** Occult Overdrive: ghost wisps drifting up and a UFO glint across the top now and then */
private fun DrawScope.drawOccult(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    parts.forEach { p ->
        val prog = (t * (0.025f + 0.03f * p.speed) + p.phase).fract()
        val y = h * (1.1f - prog * 1.2f)
        val x = wrap(p.x * w + sin(t * 0.8f + p.phase * TAU) * 24.dp.toPx(), w)
        val r = (10f + 10f * p.size).dp.toPx()
        val fade = sin(prog * PI.toFloat())
        val color = if (p.pick > 0.5f) c.primary else c.tertiary
        drawCircle(color.tint(0.12f * fade * a, 0.3f), r * 1.8f, Offset(x, y))
        drawOval(color.tint(0.3f * fade * a, 0.5f), Offset(x - r * 0.5f, y - r * 0.7f), Size(r, r * 1.6f))
        drawCircle(c.light.tint(0.5f * fade * a), r * 0.12f, Offset(x - r * 0.15f, y - r * 0.2f))
        drawCircle(c.light.tint(0.5f * fade * a), r * 0.12f, Offset(x + r * 0.15f, y - r * 0.2f))
    }
    val pass = (t / 14f).fract()
    if (pass < 0.35f) {
        val k = pass / 0.35f
        val ux = -60.dp.toPx() + k * (w + 120.dp.toPx())
        val uy = h * 0.12f + sin(k * TAU * 2) * 8.dp.toPx()
        val uw = 46.dp.toPx()
        drawRect(
            Brush.verticalGradient(listOf(c.secondary.tint(0.18f * a, 0.3f), Color.Transparent), startY = uy, endY = uy + h * 0.3f),
            topLeft = Offset(ux - uw * 0.4f, uy),
            size = Size(uw * 0.8f, h * 0.3f),
        )
        drawOval(c.secondary.tint(0.6f * a, 0.8f), Offset(ux - uw / 2, uy - 6.dp.toPx()), Size(uw, 12.dp.toPx()))
        drawOval(c.light.tint(0.55f * a, 0.8f), Offset(ux - uw * 0.2f, uy - 13.dp.toPx()), Size(uw * 0.4f, 12.dp.toPx()))
    }
}

/** Second Body: a glossy street-sign shine sweeping across now and then */
private fun DrawScope.drawStreetShine(t: Float, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, c.primary.tint(0.06f * a, 0.15f)), startY = h * 0.7f, endY = h))
    val k = (t / 9f).fract()
    if (k > 0.4f) return
    val x = -w * 0.5f + (k / 0.4f) * w * 2f
    val band = w * 0.22f
    drawRect(
        Brush.linearGradient(
            listOf(Color.Transparent, Color.White.tint(0.1f * a, 0.2f), Color.Transparent),
            start = Offset(x - band, 0f),
            end = Offset(x + band, h * 0.35f),
        ),
    )
}

/** Go Viral: a "live" dot pulsing in the corner with soft scan lines */
private fun DrawScope.drawLivePulse(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val gap = 4.dp.toPx()
    var y = 0f
    val scan = c.light.tint(0.025f * a, 0.06f)
    while (y < h) {
        drawLine(scan, Offset(0f, y), Offset(w, y), 1f)
        y += gap
    }
    val center = Offset(w - 28.dp.toPx(), h * 0.14f)
    val beat = (t / 1.6f).fract()
    drawCircle(c.primary.tint((1f - beat) * 0.35f * a, 0.5f), (6f + 26f * beat).dp.toPx(), center, style = Stroke(1.5.dp.toPx()))
    drawCircle(c.primary.tint(0.75f * a, 0.9f), 5.dp.toPx(), center)
    parts.forEach { p ->
        val prog = (t * (0.05f + 0.04f * p.speed) + p.phase).fract()
        val px = p.x * w
        val py = h * (1.05f - prog * 0.5f)
        drawCircle(c.primary.tint(0.3f * (1f - prog) * a, 0.5f), (2f + 2f * p.size).dp.toPx(), Offset(px, py))
    }
}

/** Shadow Monarch: a glowing quest-window grid with shadows rising off the bottom */
private fun DrawScope.drawQuestGrid(t: Float, parts: List<Particle>, c: FxColors, a: Float) {
    val w = size.width
    val h = size.height
    val step = 48.dp.toPx()
    val sweep = (t * 0.08f).fract() * (h + step * 4) - step * 2
    var y = 0f
    while (y < h) {
        val near = (1f - kotlin.math.abs(y - sweep) / (step * 2)).coerceIn(0f, 1f)
        drawLine(c.primary.tint((0.05f + 0.25f * near) * a, 0.4f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
        y += step
    }
    var x = 0f
    while (x < w) {
        drawLine(c.primary.tint(0.05f * a, 0.15f), Offset(x, 0f), Offset(x, h), 1.dp.toPx())
        x += step
    }
    parts.forEach { p ->
        val prog = (t * (0.04f + 0.05f * p.speed) + p.phase).fract()
        val px = wrap(p.x * w + sin(t * 0.7f + p.phase * TAU) * 10.dp.toPx(), w)
        val py = h * (1.02f - prog * 0.6f)
        val r = (3f + 6f * p.size).dp.toPx()
        drawCircle(c.secondary.tint(0.35f * (1f - prog) * a, 0.5f), r, Offset(px, py))
    }
}

private fun ease01(x: Float): Float {
    val p = x.coerceIn(0f, 1f)
    return p * p * (3 - 2 * p)
}
// KMK <--
