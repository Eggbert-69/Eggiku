package tachiyomi.presentation.core.components.material

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// KMK -->

/*
 * Eggiku painted effects: a few small painted things (petals, embers, talismans...) drifting over the
 * theme's plain background. Deliberately simple: one or two pictures per theme, few of them, and faint.
 */

/** What drifts over a theme */
internal class EggikuSprites(
    /** Picture names in assets/eggiku_fx */
    val names: List<String>,
    /** How many on Normal strength */
    val count: Int,
    /** Up like embers and bubbles, instead of down like petals */
    val rises: Boolean = false,
    /** Drawn in the theme's text color: for ink, which would vanish on a dark theme */
    val inked: Boolean = false,
    /** Flames and jellyfish sway upright instead of tumbling */
    val tumbles: Boolean = !rises,
)

/** The painted things of this effect, or null when it's drawn in code */
internal fun EggikuEffect.sprites(): EggikuSprites? = when (this) {
    EggikuEffect.SAKURA_DRIFT -> EggikuSprites(listOf("petal"), count = 14)
    EggikuEffect.FROSTBITE -> EggikuSprites(listOf("snowflake"), count = 16)
    EggikuEffect.AUTUMN_ORCHARD -> EggikuSprites(listOf("leaf"), count = 10)
    EggikuEffect.CHERRY_COLA -> EggikuSprites(listOf("bubble", "bubble", "cherry"), count = 12, rises = true)
    EggikuEffect.ESPRESSO -> EggikuSprites(listOf("bean"), count = 8)
    EggikuEffect.EGG_CARTON -> EggikuSprites(listOf("shell"), count = 8)
    EggikuEffect.DEEP_SEA -> EggikuSprites(listOf("jellyfish", "bubble"), count = 10, rises = true)
    EggikuEffect.MANGA_INK -> EggikuSprites(listOf("ink", "halftone"), count = 8, inked = true)
    EggikuEffect.ESTATE_MOGUL -> EggikuSprites(listOf("coin"), count = 8)
    EggikuEffect.OCCULT_OVERDRIVE -> EggikuSprites(listOf("talisman", "wisp"), count = 10)
    EggikuEffect.FORGE_GLOW -> EggikuSprites(listOf("ember"), count = 14, rises = true)
    EggikuEffect.GO_VIRAL -> EggikuSprites(listOf("feather"), count = 9)
    EggikuEffect.SHADOW_MONARCH -> EggikuSprites(listOf("flame"), count = 11, rises = true)
    else -> null
}

/** Decoded pictures: they're tiny (128 px), and only the current theme's are kept */
private object SpriteCache {
    private val images = HashMap<String, ImageBitmap>()

    @Synchronized
    fun peek(names: List<String>): List<ImageBitmap>? = names.map { images[it] ?: return null }

    @Synchronized
    fun load(context: Context, names: List<String>): List<ImageBitmap>? {
        images.keys.retainAll(names.toSet())
        return names.map { name ->
            images[name] ?: run {
                val bitmap = context.assets.open("eggiku_fx/$name.webp").use { BitmapFactory.decodeStream(it) }
                    ?: return null
                bitmap.asImageBitmap().also { images[name] = it }
            }
        }
    }
}

/** The pictures of [sprites]: empty while loading, null when there are none (the code-drawn effect is used) */
@Composable
internal fun rememberSpriteImages(sprites: EggikuSprites?): List<ImageBitmap>? {
    val names = sprites?.names
    val context = LocalContext.current.applicationContext
    val images by produceState(names?.let { SpriteCache.peek(it) ?: emptyList() }, names) {
        value = names?.let {
            withContext(Dispatchers.IO) { runCatching { SpriteCache.load(context, it) }.getOrNull() }
        }
    }
    return images
}

/** Fixed random values for one drifting thing */
internal class SpriteSeed(val x: Float, val speed: Float, val phase: Float, val size: Float, val turn: Float)

internal fun spriteSeeds(count: Int, seed: Int): List<SpriteSeed> {
    val r = Random(seed)
    return List(count) { SpriteSeed(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) }
}

/** Draws the pictures drifting slowly down (or up). [tint] recolors them, or null for their painted colors. */
internal fun DrawScope.drawSprites(
    t: Float,
    sprites: EggikuSprites,
    images: List<ImageBitmap>,
    seeds: List<SpriteSeed>,
    tint: Color?,
    strength: Float,
) {
    if (images.isEmpty()) return
    val margin = 40.dp.toPx()
    val filter = tint?.let { ColorFilter.tint(it) }
    seeds.forEachIndexed { i, s ->
        val image = images[i % images.size]
        val travel = t * (0.018f + 0.022f * s.speed) + s.phase
        val along = travel - floor(travel)
        val y = -margin + (if (sprites.rises) 1f - along else along) * (size.height + margin * 2)
        val wave = sin(t * (0.35f + 0.4f * s.speed) + s.phase * FULL_TURN)
        val x = s.x * size.width + wave * (14f + 16f * s.size).dp.toPx()
        val side = (14f + 14f * s.size).dp.toPx().roundToInt()
        val angle = if (sprites.tumbles) {
            s.phase * 360f + t * (8f + 18f * s.speed) * (if (s.turn > 0.5f) 1f else -1f)
        } else {
            wave * 9f
        }
        // Fades in and out at the edges of the screen
        val edge = (minOf(along, 1f - along) * 6f).coerceIn(0f, 1f)
        translate(x - side / 2f, y - side / 2f) {
            rotate(angle, pivot = Offset(side / 2f, side / 2f)) {
                drawImage(
                    image = image,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(side, side),
                    alpha = ((0.3f + 0.2f * s.size) * strength * edge).coerceIn(0f, 0.8f),
                    colorFilter = filter,
                )
            }
        }
    }
}

private const val FULL_TURN = (2 * PI).toFloat()
// KMK <--
