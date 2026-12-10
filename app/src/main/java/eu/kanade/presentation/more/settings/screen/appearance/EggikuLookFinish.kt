package eu.kanade.presentation.more.settings.screen.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.isMatte
import tachiyomi.presentation.core.components.material.EggikuComicWallpaper
import tachiyomi.presentation.core.components.material.EggikuComicWallpaperThumb
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.EggikuEffectBackdrop
import tachiyomi.presentation.core.components.material.EggikuTexture
import tachiyomi.presentation.core.components.material.EggikuTextureKind
import tachiyomi.presentation.core.components.material.EggikuTextureLayer
import tachiyomi.presentation.core.components.material.LocalEggikuBackdropOwner
import tachiyomi.presentation.core.components.material.LocalEggikuComicWallpaper
import tachiyomi.presentation.core.components.material.LocalEggikuEffect
import tachiyomi.presentation.core.components.material.LocalEggikuEffectMotion
import tachiyomi.presentation.core.components.material.LocalEggikuMatte
import tachiyomi.presentation.core.components.material.LocalEggikuTexture
import tachiyomi.presentation.core.components.material.LocalGlassEnabled
import tachiyomi.presentation.core.components.material.LocalGlassHazeState
import tachiyomi.presentation.core.components.material.glass

// KMK -->
/** The texture matte themes show in previews */
private val PreviewTexture = EggikuTexture(EggikuTextureKind.FINE_GRAIN, 0.5f)

/**
 * Wraps a theme preview in that theme's real finish: glass (or flat matte with its texture), the comic
 * metal, satin or arcane sheen, and its effect. The effect only moves when [animate] is true; otherwise it
 * shows one still frame.
 */
@Composable
internal fun LookFinish(theme: AppTheme, animate: Boolean, content: @Composable () -> Unit) {
    val matte = theme.isMatte
    val effect = EggikuEffect.entries.firstOrNull { it.name == theme.name }
    CompositionLocalProvider(
        LocalGlassEnabled provides !matte,
        LocalGlassHazeState provides null,
        LocalEggikuEffect provides effect,
        LocalEggikuEffectMotion provides (animate && LocalEggikuEffectMotion.current),
        LocalEggikuMatte provides matte,
        LocalEggikuTexture provides PreviewTexture.takeIf { matte },
        LocalEggikuComicWallpaper provides null,
        LocalEggikuBackdropOwner provides null,
        content = content,
    )
}

/** What's behind a preview: background, painted wallpaper, the effect and the matte texture */
@Composable
internal fun LookThemeLayers(theme: AppTheme, scheme: ColorScheme, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(scheme.background)) {
        EggikuComicWallpaper.forTheme(theme.name)?.let { EggikuComicWallpaperThumb(it) }
        EggikuEffectBackdrop()
        LocalEggikuTexture.current?.let { EggikuTextureLayer(it, Modifier.fillMaxSize()) }
    }
}

/** A theme tile: a tiny Library with a top bar, covers, a button and a tab bar, in the theme's finish */
@Composable
internal fun LookMiniScreen(theme: AppTheme, scheme: ColorScheme, animate: Boolean, modifier: Modifier = Modifier) {
    MaterialTheme(colorScheme = scheme) {
        LookFinish(theme, animate) {
            Box(modifier.fillMaxSize()) {
                LookThemeLayers(theme, scheme)
                MiniLibrary(scheme)
            }
        }
    }
}

@Composable
private fun BoxScope.MiniLibrary(scheme: ColorScheme) {
    Column(Modifier.fillMaxSize()) {
        // Top bar
        Box(
            Modifier
                .fillMaxWidth()
                .height(11.dp)
                .glass(RectangleShape, outlined = false, tint = scheme.surfaceContainer),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 5.dp)
                    .size(18.dp, 3.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurface.copy(alpha = 0.8f)),
            )
        }
        // Covers
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(start = 5.dp, end = 5.dp, top = 5.dp),
        ) {
            listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer).forEach {
                Box(
                    Modifier
                        .weight(1f)
                        .height(17.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(it),
                )
            }
        }
        // A button
        Box(
            Modifier
                .padding(start = 5.dp, top = 4.dp)
                .size(22.dp, 6.dp)
                .clip(CircleShape)
                .background(scheme.primary),
        )
    }
    // Tab bar, with the selected tab marked
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(3.dp)
            .fillMaxWidth()
            .height(10.dp)
            .glass(CircleShape, tint = scheme.surfaceContainerHighest),
    ) {
        Box(
            Modifier
                .size(9.dp, 5.dp)
                .clip(CircleShape)
                .background(scheme.secondaryContainer),
        )
        repeat(3) {
            Box(
                Modifier
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.7f)),
            )
        }
    }
}
// KMK <--
