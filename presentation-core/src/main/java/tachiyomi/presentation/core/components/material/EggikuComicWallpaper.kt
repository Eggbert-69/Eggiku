package tachiyomi.presentation.core.components.material

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// KMK -->

/*
 * Eggiku comic wallpapers: ten Comic Universe themes have a painted wallpaper that sits under the theme's
 * own effect (and under the glass). Each comes in a tall picture (phones, the Fold's cover screen) and a
 * wide one (the Fold opened up, landscape); the one that fits the screen's shape is picked on the fly, so
 * folding and unfolding swaps it straight away.
 */

/** The themes that have a wallpaper, and how much the theme's background colour darkens each one */
private val WALLPAPER_DIM = mapOf(
    "WEAPON_X" to 0.2f,
    "GOTHAM_PROTOCOL" to 0.25f,
    "SOLAR_SENTINEL" to 0.3f,
    "AMAZONIAN_LEGACY" to 0.3f,
    "LAST_LAUGH" to 0.35f,
    "AZARATH" to 0.25f,
    // The busiest one: red and white streaks right up the sides
    "VILTRUM_PRIME" to 0.5f,
    "ATOMIC_BLOOM" to 0.35f,
    "COALITION_SCOUT" to 0.2f,
    "WARBORN" to 0.3f,
)

/** Names of the themes that have a comic wallpaper */
val EGGIKU_COMIC_WALLPAPER_THEMES: Set<String> = WALLPAPER_DIM.keys

@Immutable
class EggikuComicWallpaper(val theme: String) {
    val dim: Float = WALLPAPER_DIM[theme] ?: 0.3f

    fun asset(tall: Boolean): String = "eggiku_wallpapers/${theme.lowercase()}_${if (tall) "tall" else "wide"}.webp"

    companion object {
        /** The wallpaper for the theme called [themeName], or null if it has none */
        fun forTheme(themeName: String): EggikuComicWallpaper? =
            themeName.takeIf { it in WALLPAPER_DIM }?.let { EggikuComicWallpaper(it) }
    }
}

/** The current theme's comic wallpaper, or null when it has none or it's turned off */
val LocalEggikuComicWallpaper = staticCompositionLocalOf<EggikuComicWallpaper?> { null }

/** Decoded wallpapers: the tall and wide one of the current theme, so folding never waits on a decode */
private object WallpaperCache {
    private val images = LinkedHashMap<String, ImageBitmap>()

    @Synchronized
    fun peek(asset: String): ImageBitmap? = images[asset]

    @Synchronized
    fun load(context: Context, asset: String): ImageBitmap? {
        images[asset]?.let { return it }
        val bitmap = context.assets.open(asset).use { BitmapFactory.decodeStream(it) } ?: return null
        bitmap.prepareToDraw()
        val image = bitmap.asImageBitmap()
        // Only the current theme's pair is kept
        val prefix = asset.substringBeforeLast('_')
        images.keys.filterNot { it.startsWith(prefix) }.forEach { images.remove(it) }
        images[asset] = image
        return image
    }
}

/** Taller than this (height / width) gets the tall picture */
private const val TALL_RATIO = 1.35f

/** The theme's wallpaper, filling the screen behind its effect, darkened a little so text stays easy to read */
@Composable
fun EggikuComicWallpaperLayer(wallpaper: EggikuComicWallpaper, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val tall = maxHeight.value > maxWidth.value * TALL_RATIO
        val asset = wallpaper.asset(tall)
        val context = LocalContext.current.applicationContext
        val image by produceState(WallpaperCache.peek(asset), asset) {
            value = withContext(Dispatchers.IO) { runCatching { WallpaperCache.load(context, asset) }.getOrNull() }
        }
        val bitmap = image ?: return@BoxWithConstraints
        val shade = MaterialTheme.colorScheme.background
        val scrim = remember(shade, wallpaper.dim) {
            // Darker through the middle, where the lists and text are; the edges keep their colour
            Brush.verticalGradient(
                0f to shade.copy(alpha = wallpaper.dim * 0.6f),
                0.5f to shade.copy(alpha = wallpaper.dim + 0.15f),
                1f to shade.copy(alpha = wallpaper.dim * 0.6f),
            )
        }
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().background(scrim))
    }
}

/** Small, downsampled wallpapers for theme tiles and previews, so the full-size cache stays one theme */
private object WallpaperThumbs {
    private val images = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 12
    }

    @Synchronized
    fun peek(asset: String): ImageBitmap? = images[asset]

    fun load(context: Context, asset: String): ImageBitmap? {
        peek(asset)?.let { return it }
        val options = BitmapFactory.Options().apply { inSampleSize = 8 }
        val bitmap = context.assets.open(asset).use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val image = bitmap.asImageBitmap()
        synchronized(this) { images[asset] = image }
        return image
    }
}

/** The tall wallpaper, decoded small: for a theme tile or a preview, darkened like the real one */
@Composable
fun EggikuComicWallpaperThumb(wallpaper: EggikuComicWallpaper, modifier: Modifier = Modifier) {
    val asset = wallpaper.asset(tall = true)
    val context = LocalContext.current.applicationContext
    val image by produceState(WallpaperThumbs.peek(asset), asset) {
        value = withContext(Dispatchers.IO) { runCatching { WallpaperThumbs.load(context, asset) }.getOrNull() }
    }
    val bitmap = image ?: return
    Box(modifier.fillMaxSize()) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = wallpaper.dim + 0.1f)))
    }
}
// KMK <--
