package eu.kanade.presentation.more

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.more.settings.screen.appearance.EggikuThemePickerScreen
import eu.kanade.presentation.theme.EggikuThemePacks
import eu.kanade.presentation.theme.EggikuThemeShuffle
import eu.kanade.presentation.theme.eggikuThemeScheme
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** Your hearted themes on the More tab: one tap to switch */
@Composable
internal fun EggikuQuickThemes(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val prefs = remember { Injekt.get<UiPreferences>() }
    val names by remember { prefs.favoriteThemes() }.collectAsState()
    val favorites = remember(names) { EggikuThemeShuffle.favorites(prefs) }
    val current = remember { prefs.appTheme().get() }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    fun use(theme: AppTheme) {
        if (theme == current) return
        prefs.appTheme().set(theme)
        EggikuThemePacks.apply(context, theme)
        (context as? Activity)?.let { ActivityCompat.recreate(it) }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(KMR.strings.quick_themes),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(favorites, key = { it.name }) { theme ->
                val scheme = remember(theme, isDark) { eggikuThemeScheme(context, theme, isDark) }
                val on = theme == current
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(2.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                        .clickable { use(theme) }
                        .padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Swatch(scheme.background)
                        Swatch(scheme.primary)
                    }
                    Text(
                        text = theme.titleRes?.let { stringResource(it) } ?: theme.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
            item(key = "add") {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { navigator?.push(EggikuThemePickerScreen()) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Outlined.FavoriteBorder, null, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(
                            if (favorites.isEmpty()) KMR.strings.quick_themes_empty else KMR.strings.quick_themes_more,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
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
