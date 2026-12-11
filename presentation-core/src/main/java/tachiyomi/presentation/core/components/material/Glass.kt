package tachiyomi.presentation.core.components.material

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect

// KMK -->

/**
 * Eggiku glass look: translucent, blurred surfaces tinted with the active theme's colors.
 */
val LocalGlassEnabled = staticCompositionLocalOf { false }

/**
 * Blur source of the nearest [Scaffold]; its content is what glass surfaces blur.
 */
val LocalGlassHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Extra space at the bottom that a [Scaffold] must keep clear, e.g. for a floating navigation bar
 * drawn on top of it by a parent.
 */
val LocalScaffoldExtraBottomInset = compositionLocalOf { 0.dp }

/** Eggiku: how round cards, bars and sheets are (Theme customizer > Style) */
enum class EggikuCorners(val card: Dp, val bar: Dp) {
    SHARP(8.dp, 14.dp),
    SOFT(14.dp, 24.dp),
    BUBBLY(18.dp, 32.dp),
}

val LocalEggikuCorners = staticCompositionLocalOf { EggikuCorners.BUBBLY }

/** 0..1: how see-through glass surfaces are. 0.5 is the standard look */
val LocalGlassStrength = staticCompositionLocalOf { 0.5f }

/** A flat, full-width tab bar instead of the floating capsule */
val LocalEggikuFlatTabBar = staticCompositionLocalOf { false }

/** Less space between list cards */
val LocalEggikuCompactLists = staticCompositionLocalOf { false }

/** 0..1: how much of the accent color tints glass surfaces */
val LocalGlassTint = staticCompositionLocalOf { 0f }

/** 0..1: the fine grain in frosted glass. 0 is perfectly smooth */
val LocalGlassGrain = staticCompositionLocalOf { DEFAULT_GLASS_GRAIN }

/** Grain frosted glass has unless you change it (the blur library's own amount) */
const val DEFAULT_GLASS_GRAIN = 0.15f

/** Eggiku: how the bar at the top of screens looks (Theme customizer > Style) */
enum class EggikuTopBarStyle {
    /** Frosted glass, or the theme's bar color with the glass look off */
    FROSTED,

    /** No bar: the screen fades out under the title */
    FADE,

    /** A solid bar in the theme's card color */
    SOLID,

    /** A solid bar in the accent color */
    ACCENT,
}

val LocalEggikuTopBar = staticCompositionLocalOf { EggikuTopBarStyle.FROSTED }

object GlassDefaults {
    val BarShape: RoundedCornerShape
        @Composable
        @ReadOnlyComposable
        get() = RoundedCornerShape(LocalEggikuCorners.current.bar)
    val BlurRadius: Dp = 24.dp
}

/**
 * Draws a glass surface behind the content: blurred backdrop, theme tint, soft sheen and a light edge.
 * Falls back to a plain tinted background when glass is turned off.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun Modifier.glass(
    shape: Shape = RectangleShape,
    outlined: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.surfaceContainer,
): Modifier {
    if (!LocalGlassEnabled.current) {
        return this.background(tint, shape)
    }

    val hazeState = LocalGlassHazeState.current
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    // Sea Glass leans hardest into the look: more frost, more blur
    val seaGlass = LocalEggikuEffect.current == EggikuEffect.SEA_GLASS
    // KMK -->
    val jade = LocalEggikuEffect.current == EggikuEffect.OBSIDIAN_JADE
    // KMK <--
    // The glass slider: below the middle is more solid, above is more see-through
    val strength = LocalGlassStrength.current - 0.5f
    val tintAlpha = ((if (seaGlass) 0.62f else 0.8f) - strength * 0.3f).coerceIn(0.35f, 0.97f)
    val blur = GlassDefaults.BlurRadius * (if (seaGlass) 1.5f else 1f) * (1f + strength)
    // Glass color: from neutral to tinted with the accent
    val glassTint = LocalGlassTint.current
    val tinted = if (glassTint > 0f) lerp(tint, scheme.primary, glassTint * 0.35f) else tint

    val backdrop = if (hazeState != null) {
        this
            .clip(shape)
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = scheme.background,
                    tint = HazeDefaults.tint(tinted.copy(alpha = tintAlpha)),
                    blurRadius = blur,
                    noiseFactor = LocalGlassGrain.current,
                ),
            ) {
                // Blur a half-size copy of what's behind: looks the same under heavy blur, costs far less
                // GPU time per frame, which keeps scrolling smooth at 120Hz
                inputScale = HazeInputScale.Fixed(0.5f)
            }
    } else {
        this
            .clip(shape)
            .background(tinted.copy(alpha = (0.92f - strength * 0.2f).coerceIn(0.6f, 0.98f)))
    }

    val sheen = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = (if (isDark) 0.08f else 0.30f) * (if (seaGlass) 1.8f else 1f)),
            Color.Transparent,
        ),
    )
    val edgeTop = Color.White.copy(alpha = if (isDark) 0.26f else 0.70f)
    val edgeBottom = scheme.outline.copy(alpha = 0.20f)

    // Comic Universe themes give the glass a finish: metal, satin or arcane
    val material = currentMaterial
    return if (outlined && material != null) {
        backdrop
            .background(sheen)
            .eggikuMaterialFinish(material, shape)
    } else if (outlined) {
        backdrop
            .background(sheen)
            .border(0.75.dp, Brush.verticalGradient(listOf(edgeTop, edgeBottom)), shape)
            // KMK -->
            // Imperial Jade: a thin gold lattice-window frame inside each card
            .then(if (jade) Modifier.jadeLattice(scheme.secondary) else Modifier)
        // KMK <--
    } else {
        backdrop
            .background(sheen)
            .then(if (material != null) Modifier.eggikuMaterialFinish(material, RectangleShape, edged = false) else Modifier)
            .drawWithContent {
                drawContent()
                val y = size.height - 0.5.dp.toPx()
                drawLine(
                    color = edgeBottom,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }
    }
}
// KMK <--

// KMK -->
/** A thin lattice-window frame: an inset line with stepped corners, like a Chinese window */
private fun Modifier.jadeLattice(gold: Color): Modifier = drawWithContent {
    drawContent()
    val inset = 5.dp.toPx()
    val hook = 7.dp.toPx()
    val stroke = 0.8.dp.toPx()
    val color = gold.copy(alpha = 0.35f)
    val l = inset
    val t = inset
    val r = size.width - inset
    val b = size.height - inset
    if (r - l < hook * 4 || b - t < hook * 4) return@drawWithContent
    drawLine(color, Offset(l + hook, t), Offset(r - hook, t), stroke)
    drawLine(color, Offset(l + hook, b), Offset(r - hook, b), stroke)
    drawLine(color, Offset(l, t + hook), Offset(l, b - hook), stroke)
    drawLine(color, Offset(r, t + hook), Offset(r, b - hook), stroke)
    // Stepped corners
    listOf(
        Offset(l, t) to Offset(1f, 1f),
        Offset(r, t) to Offset(-1f, 1f),
        Offset(l, b) to Offset(1f, -1f),
        Offset(r, b) to Offset(-1f, -1f),
    ).forEach { (corner, dir) ->
        val a = corner + Offset(hook * dir.x, 0f)
        val m = corner + Offset(hook * dir.x, hook * dir.y)
        val c = corner + Offset(0f, hook * dir.y)
        drawLine(color, a, m, stroke)
        drawLine(color, m, c, stroke)
    }
}
// KMK <--

// KMK -->
/**
 * Eggiku: frosts everything behind a dialog or sheet window (Android 12 and newer). Call it from
 * inside the dialog's content; does nothing when the glass look is off.
 */
@Composable
fun EggikuBlurBehind(radiusPx: Int = 60) {
    if (!LocalGlassEnabled.current || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window != null && window.windowManager.isCrossWindowBlurEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = radiusPx }
        }
        onDispose {}
    }
}
// KMK <--

// KMK -->
/**
 * Eggiku: makes a list row its own rounded card (Updates, History, chapters, downloads…).
 * Put it after any item animation modifier and before click handling, so ripples stay inside.
 * Plain rows when the glass look is off.
 */
@Composable
fun Modifier.eggikuListCard(
    shape: Shape = RoundedCornerShape(LocalEggikuCorners.current.card),
    horizontal: Dp = 12.dp,
    vertical: Dp = if (LocalEggikuCompactLists.current) 1.dp else 3.dp,
): Modifier {
    if (!LocalGlassEnabled.current) return this
    return this
        .padding(horizontal = horizontal, vertical = vertical)
        .clip(shape)
        // See-through on Bold effects, so the effect behind shows through
        .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = eggikuCardAlpha()))
}
// KMK <--

// KMK -->
/**
 * The glass look without the live blur, for things repeated down a list (source tiles, chips, cards
 * in a row). Dozens of live blurs on screen at once made flinging stutter; this looks the same at a
 * glance and costs a plain fill.
 */
@Composable
fun Modifier.glassLite(shape: Shape = RectangleShape): Modifier {
    val scheme = MaterialTheme.colorScheme
    if (!LocalGlassEnabled.current) return this.background(scheme.surfaceContainer, shape)
    val isDark = scheme.background.luminance() < 0.5f
    val strength = LocalGlassStrength.current - 0.5f
    val glassTint = LocalGlassTint.current
    val base = scheme.surfaceContainer
    val tinted = if (glassTint > 0f) lerp(base, scheme.primary, glassTint * 0.35f) else base
    val alpha = ((0.86f - strength * 0.3f) * eggikuCardAlpha()).coerceIn(0.4f, 0.97f)
    val edgeTop = Color.White.copy(alpha = if (isDark) 0.22f else 0.6f)
    val edgeBottom = scheme.outline.copy(alpha = 0.18f)
    return this
        .clip(shape)
        .background(tinted.copy(alpha = alpha))
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (isDark) 0.07f else 0.25f), Color.Transparent),
            ),
        )
        .border(0.75.dp, Brush.verticalGradient(listOf(edgeTop, edgeBottom)), shape)
}
// KMK <--
