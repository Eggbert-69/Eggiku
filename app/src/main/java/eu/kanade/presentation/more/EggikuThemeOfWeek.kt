package eu.kanade.presentation.more

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.EggikuThemePacks
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import java.time.Month
import java.time.temporal.IsoFields

// KMK -->
/** Eggiku: a different theme to try each week, on the More tab */
object EggikuThemeOfWeek {

    fun weekKey(date: LocalDate = LocalDate.now()): String =
        "${date.get(IsoFields.WEEK_BASED_YEAR)}-W${date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"

    /** This week's pick among the themes you can use, never the one you're on. Parchment & Quill in the fall. */
    fun pick(prefs: UiPreferences, current: AppTheme, date: LocalDate = LocalDate.now()): AppTheme? {
        val fall = date.month in setOf(Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER)
        if (fall && current != AppTheme.PARCHMENT_QUILL && date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) % 2 == 0) {
            return AppTheme.PARCHMENT_QUILL
        }
        val pool = AppTheme.entries.filter {
            it.titleRes != null &&
                it != current &&
                it != AppTheme.MONET &&
                it != AppTheme.CUSTOM &&
                prefs.isThemeAvailable(it)
        }
        if (pool.isEmpty()) return null
        val week = date.get(IsoFields.WEEK_BASED_YEAR) * 53 + date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        return pool[Math.floorMod(week * 7919, pool.size)]
    }
}

/** One line in the Look card: this week's theme, a Try it button and a close button */
@Composable
fun EggikuThemeOfWeekLine(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { Injekt.get<UiPreferences>() }
    val dismissed by remember { prefs.themeOfWeekDismissed() }.collectAsState()
    val week = remember { EggikuThemeOfWeek.weekKey() }
    val isDark = isSystemInDarkTheme()
    val current = prefs.effectiveTheme(isDark)
    val theme = remember(current) { EggikuThemeOfWeek.pick(prefs, current) }
    AnimatedVisibility(
        visible = theme != null && dismissed != week,
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        val picked = theme ?: return@AnimatedVisibility
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(
                    KMR.strings.more_theme_of_week_line,
                    picked.titleRes?.let { stringResource(it) }.orEmpty(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
            )
            TextButton(
                onClick = {
                    prefs.setMoreTheme(picked, isDark)
                    EggikuThemePacks.apply(context, picked)
                    (context as? Activity)?.let { ActivityCompat.recreate(it) }
                },
            ) { Text(stringResource(KMR.strings.theme_of_week_try)) }
            IconButton(onClick = { prefs.themeOfWeekDismissed().set(week) }, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(KMR.strings.eggiku_bg_migration_close),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
// KMK <--
