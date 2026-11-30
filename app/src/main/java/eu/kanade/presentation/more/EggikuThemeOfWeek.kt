package eu.kanade.presentation.more

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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

    /** This week's pick among the themes you can use, never the one you're on. Autumn Orchard in the fall. */
    fun pick(prefs: UiPreferences, date: LocalDate = LocalDate.now()): AppTheme? {
        val current = prefs.appTheme().get()
        val fall = date.month in setOf(Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER)
        if (fall && current != AppTheme.AUTUMN_ORCHARD && date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) % 2 == 0) {
            return AppTheme.AUTUMN_ORCHARD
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

@Composable
fun EggikuThemeOfWeekCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { Injekt.get<UiPreferences>() }
    val dismissed by remember { prefs.themeOfWeekDismissed() }.collectAsState()
    val week = remember { EggikuThemeOfWeek.weekKey() }
    val theme = remember { EggikuThemeOfWeek.pick(prefs) }
    AnimatedVisibility(
        visible = theme != null && dismissed != week,
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        val picked = theme ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = stringResource(KMR.strings.theme_of_week),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = picked.titleRes?.let { stringResource(it) }.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                FilledTonalButton(
                    onClick = {
                        prefs.appTheme().set(picked)
                        EggikuThemePacks.apply(context, picked)
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                    },
                ) { Text(stringResource(KMR.strings.theme_of_week_try)) }
                IconButton(onClick = { prefs.themeOfWeekDismissed().set(week) }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(KMR.strings.eggiku_bg_migration_close))
                }
            }
        }
    }
}
// KMK <--
