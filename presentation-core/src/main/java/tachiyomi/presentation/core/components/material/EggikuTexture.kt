package tachiyomi.presentation.core.components.material

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs
import kotlin.random.Random

// KMK -->

/** Eggiku: the surface texture matte themes can have (Theme customizer > Style) */
enum class EggikuTextureKind { OFF, FINE_GRAIN, BRUSHED, FELT, STONE }

/** The texture to draw, and how strong (0..1) */
@Immutable
data class EggikuTexture(val kind: EggikuTextureKind, val strength: Float) {
    val visible: Boolean get() = kind != EggikuTextureKind.OFF && strength > 0f
}

/** Whether the theme in use is a matte one */
val LocalEggikuMatte = staticCompositionLocalOf { false }

/** Set only for matte themes with a texture picked */
val LocalEggikuTexture = staticCompositionLocalOf<EggikuTexture?> { null }

/**
 * Draws the texture as one still, tiled picture: made once, no blur and nothing moving, so it costs
 * next to nothing while scrolling. Light specks and dark specks so it works on light and dark themes.
 */
@Composable
fun EggikuTextureLayer(texture: EggikuTexture, modifier: Modifier = Modifier) {
    val tile = remember(texture.kind) { textureTile(texture.kind) } ?: return
    val brush = remember(tile) { ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)) }
    Canvas(modifier) {
        drawRect(brush = brush, alpha = (texture.strength * MAX_ALPHA).coerceIn(0f, 1f))
    }
}

private const val MAX_ALPHA = 0.9f
private const val TILE = 256

private val tiles = mutableMapOf<EggikuTextureKind, ImageBitmap>()

private fun textureTile(kind: EggikuTextureKind): ImageBitmap? {
    if (kind == EggikuTextureKind.OFF) return null
    return synchronized(tiles) {
        tiles.getOrPut(kind) {
            val values = when (kind) {
                EggikuTextureKind.FINE_GRAIN -> grain(Random(11))
                EggikuTextureKind.BRUSHED -> brushed(Random(23))
                EggikuTextureKind.FELT -> felt(Random(37))
                EggikuTextureKind.STONE -> stone(Random(41))
                EggikuTextureKind.OFF -> FloatArray(TILE * TILE) { 0.5f }
            }
            toBitmap(values).asImageBitmap()
        }
    }
}

/** 0.5 = nothing; above lightens, below darkens */
private fun toBitmap(values: FloatArray): Bitmap {
    val pixels = IntArray(values.size) { i ->
        val v = values[i].coerceIn(0f, 1f) - 0.5f
        val alpha = (abs(v) * 2f * 255f).toInt().coerceIn(0, 255)
        val rgb = if (v >= 0f) 0xFFFFFF else 0x000000
        (alpha shl 24) or rgb
    }
    return Bitmap.createBitmap(pixels, TILE, TILE, Bitmap.Config.ARGB_8888)
}

private fun grain(random: Random) = FloatArray(TILE * TILE) { 0.5f + (random.nextFloat() - 0.5f) * 0.28f }

/** Fine sideways streaks */
private fun brushed(random: Random): FloatArray {
    val rows = FloatArray(TILE) { (random.nextFloat() - 0.5f) * 0.22f }
    return FloatArray(TILE * TILE) { i ->
        val y = i / TILE
        0.5f + rows[y] + (random.nextFloat() - 0.5f) * 0.06f
    }
}

/** Soft fuzz: blurry blotches with fine fibres on top */
private fun felt(random: Random): FloatArray {
    val soft = valueNoise(random, 32)
    return FloatArray(TILE * TILE) { i -> 0.5f + (soft[i] - 0.5f) * 0.18f + (random.nextFloat() - 0.5f) * 0.14f }
}

/** Larger patches, like slate or concrete */
private fun stone(random: Random): FloatArray {
    val big = valueNoise(random, 8)
    val mid = valueNoise(random, 16)
    val small = valueNoise(random, 64)
    return FloatArray(TILE * TILE) { i ->
        val n = big[i] * 0.5f + mid[i] * 0.3f + small[i] * 0.2f
        0.5f + (n - 0.5f) * 0.32f + (random.nextFloat() - 0.5f) * 0.05f
    }
}

/** Smooth noise from a [cells]x[cells] grid of random values, wrapping so the tile repeats seamlessly */
private fun valueNoise(random: Random, cells: Int): FloatArray {
    val grid = FloatArray(cells * cells) { random.nextFloat() }
    val step = TILE.toFloat() / cells
    return FloatArray(TILE * TILE) { i ->
        val x = (i % TILE) / step
        val y = (i / TILE) / step
        val x0 = x.toInt() % cells
        val y0 = y.toInt() % cells
        val x1 = (x0 + 1) % cells
        val y1 = (y0 + 1) % cells
        val fx = smooth(x - x.toInt())
        val fy = smooth(y - y.toInt())
        val top = lerp(grid[y0 * cells + x0], grid[y0 * cells + x1], fx)
        val bottom = lerp(grid[y1 * cells + x0], grid[y1 * cells + x1], fx)
        lerp(top, bottom, fy)
    }
}

private fun smooth(t: Float) = t * t * (3f - 2f * t)

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
// KMK <--
