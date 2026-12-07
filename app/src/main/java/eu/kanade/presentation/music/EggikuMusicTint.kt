package eu.kanade.presentation.music

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.palette.graphics.Palette
import eu.kanade.tachiyomi.data.music.EggikuMusicPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->
/**
 * Eggiku: the music players' colour, taken from the album art (a lively colour from it, made
 * readable on this theme). Without art it uses [fallback]. Changes fade over half a second.
 */
@Composable
fun rememberMusicTint(art: Bitmap?, fallback: Color? = null): Color {
    val preferences = remember { Injekt.get<EggikuMusicPreferences>() }
    val enabled by preferences.artTint().collectPrefAsState()
    val primary = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.surface
    val fromArt by produceState<Color?>(null, art, enabled) {
        value = if (!enabled || art == null || art.isRecycled) {
            null
        } else {
            withContext(Dispatchers.Default) {
                runCatching {
                    val palette = Palette.from(art).maximumColorCount(16).generate()
                    val rgb = palette.vibrantSwatch?.rgb
                        ?: palette.lightVibrantSwatch?.rgb
                        ?: palette.mutedSwatch?.rgb
                        ?: palette.dominantSwatch?.rgb
                    rgb?.let { Color(it) }
                }.getOrNull()
            }
        }
    }
    val target = readable(fromArt ?: fallback ?: primary, background)
    val tint by animateColorAsState(target, tween(500), label = "musicTint")
    return tint
}

/** Nudges a colour lighter on dark themes and darker on light ones until it stands out */
private fun readable(color: Color, background: Color): Color {
    val dark = background.luminance() < 0.5f
    var c = color
    repeat(6) {
        val diff = c.luminance() - background.luminance()
        if (dark && diff > 0.25f) return c
        if (!dark && diff < -0.3f) return c
        c = lerp(c, if (dark) Color.White else Color.Black, 0.18f)
    }
    return c
}

/** Black or white, whichever reads better on [color] */
fun onTint(color: Color): Color = if (color.luminance() > 0.45f) Color(0xFF111111) else Color.White
// KMK <--
