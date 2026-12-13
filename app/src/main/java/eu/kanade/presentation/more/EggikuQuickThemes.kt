package eu.kanade.presentation.more

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.EggikuCustomTheme
import eu.kanade.presentation.theme.EggikuCustomThemes
import eu.kanade.presentation.theme.EggikuThemePacks
import eu.kanade.presentation.theme.EggikuThemeShuffle
import eu.kanade.presentation.theme.eggikuCustomScheme
import eu.kanade.presentation.theme.eggikuThemeScheme
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/**
 * The Look card on the More tab: your hearted themes (one tap to switch), the theme list, the theme
 * customizer and this week's theme to try
 */
@Composable
internal fun EggikuMoreLook(
    onAllThemes: () -> Unit,
    onMakeYourOwn: () -> Unit,
    // KMK -->
    /** Me tab: a Themes header with All, then just the row of favorites */
    compact: Boolean = false,
    // KMK <--
) {
    val context = LocalContext.current
    val prefs = remember { Injekt.get<UiPreferences>() }
    val names by remember { prefs.favoriteThemes() }.collectAsState()
    val favorites = remember(names) { EggikuThemeShuffle.favorites(prefs) }
    // Your own hearted themes from the theme customizer
    val customFavorites = remember(names) { EggikuCustomThemes.favorites(prefs) }
    val isDark = isSystemInDarkTheme()
    val darkSwatches = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val current = prefs.effectiveTheme(isDark)
    val activeCustom = prefs.customThemeActiveId().get().takeIf { current == AppTheme.CUSTOM }

    fun use(theme: AppTheme) {
        if (theme == current) return
        prefs.setMoreTheme(theme, isDark)
        EggikuThemePacks.apply(context, theme)
        (context as? Activity)?.let { ActivityCompat.recreate(it) }
    }

    fun use(theme: EggikuCustomTheme) {
        if (theme.id == activeCustom) return
        EggikuCustomThemes.apply(prefs, theme)
        prefs.setMoreTheme(AppTheme.CUSTOM, isDark)
        (context as? Activity)?.let { ActivityCompat.recreate(it) }
    }

    // KMK -->
    val shape = RoundedCornerShape(if (compact) 22.dp else 20.dp)
    val currentName = if (activeCustom != null) {
        customFavorites.firstOrNull { it.id == activeCustom }?.name
            ?: EggikuCustomThemes.all(prefs).firstOrNull { it.id == activeCustom }?.name
            ?: stringResource(KMR.strings.me_themes)
    } else {
        current.titleRes?.let { stringResource(it) } ?: current.name
    }
    // KMK <--
    Surface(
        shape = shape,
        color = if (compact) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            // KMK -->
            .then(if (compact) Modifier.glass(shape) else Modifier),
        // KMK <--
    ) {
        Column(
            modifier = Modifier.padding(vertical = if (compact) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp),
        ) {
            // KMK -->
            if (compact) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onAllThemes)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(KMR.strings.me_themes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(KMR.strings.me_themes_current, currentName),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(KMR.strings.me_themes_all),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            // KMK <--
            if (favorites.isEmpty() && customFavorites.isEmpty()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(KMR.strings.quick_themes_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(customFavorites, key = { "custom:" + it.id }) { theme ->
                        val scheme = remember(theme, darkSwatches) { eggikuCustomScheme(theme, darkSwatches) }
                        ThemeChip(
                            name = theme.name,
                            background = scheme.background,
                            accent = scheme.primary,
                            on = theme.id == activeCustom,
                            onClick = { use(theme) },
                        )
                    }
                    items(favorites, key = { it.name }) { theme ->
                        val scheme = remember(theme, darkSwatches) { eggikuThemeScheme(context, theme, darkSwatches) }
                        ThemeChip(
                            name = theme.titleRes?.let { stringResource(it) } ?: theme.name,
                            background = scheme.background,
                            accent = scheme.primary,
                            on = theme == current,
                            onClick = { use(theme) },
                        )
                    }
                }
            }
            // KMK -->
            if (!compact) {
                // KMK <--
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(onClick = onAllThemes, modifier = Modifier.weight(1f)) {
                        Text(stringResource(KMR.strings.more_all_themes), maxLines = 1)
                    }
                    Button(onClick = onMakeYourOwn, modifier = Modifier.weight(1f)) {
                        Text(stringResource(KMR.strings.theme_studio_make_your_own), maxLines = 1)
                    }
                }
                EggikuThemeOfWeekLine(modifier = Modifier.padding(start = 16.dp, end = 6.dp))
                // KMK -->
            }
            // KMK <--
        }
    }
}

internal fun UiPreferences.setMoreTheme(theme: AppTheme, isDark: Boolean) {
    if (isDark && nightThemeOverride() != null) {
        nightTheme().set(theme.name)
    } else {
        appTheme().set(theme)
    }
}

@Composable
private fun ThemeChip(name: String, background: Color, accent: Color, on: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(2.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Swatch(background)
            Swatch(accent)
        }
        Text(text = name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun Swatch(color: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
}
// KMK <--
