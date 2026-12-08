package eu.kanade.presentation.history.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.history.EggikuHistoryReads
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuHairline
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.selectedBackground
import java.text.DateFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

// KMK -->

/**
 * Islands GUIs: the week at the top of History. Time read, chapters, your streak of days in a row,
 * and a bar for each of the last seven days.
 */
@Composable
fun EggikuThisWeekCard(
    byDay: Map<LocalDate, EggikuHistoryReads.DayTotal>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val days = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val perDay = days.map { byDay[it]?.chapters ?: 0 }
    val chapters = perDay.sum()
    val timeMs = days.sumOf { byDay[it]?.timeMs ?: 0L }
    val streak = remember(byDay, today) {
        var day = if ((byDay[today]?.chapters ?: 0) > 0) today else today.minusDays(1)
        var count = 0
        while ((byDay[day]?.chapters ?: 0) > 0) {
            count++
            day = day.minusDays(1)
        }
        count
    }
    val most = (perDay.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .glass(shape = RoundedCornerShape(LocalEggikuCorners.current.card + 6.dp))
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(KMR.strings.gui_week_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
        ) {
            WeekStat(
                value = timeMs.milliseconds.toDurationString(context, "0m"),
                label = stringResource(KMR.strings.gui_week_time),
                modifier = Modifier.weight(1f),
            )
            WeekStat(
                value = chapters.toString(),
                label = stringResource(MR.strings.chapters),
                modifier = Modifier.weight(1f),
            )
            WeekStat(
                value = streak.toString(),
                label = stringResource(KMR.strings.gui_week_streak),
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp),
        ) {
            days.forEachIndexed { index, day ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    val fraction = perDay[index].toFloat() / most
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp + 40.dp * fraction)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (day == today) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f + 0.4f * fraction)
                                },
                            ),
                    )
                    Text(
                        text = day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** Midnight Ink and Ink Glass: a serif day heading over a thin line, with the day's totals beside it */
@Composable
fun EggikuInkDayHeader(day: String, totals: String?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                // headlineMedium is serif in the Ink GUIs
                text = day,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            totals?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
                )
            }
        }
        EggikuHairline(modifier = Modifier.padding(top = 8.dp))
    }
}

/** The time of day an entry was read, for the Ink timeline's margin */
fun eggikuReadTime(history: HistoryWithRelations): String =
    history.readAt?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(it) }.orEmpty()

/** Midnight Ink and Ink Glass: the time down the side of each History entry */
@Composable
fun EggikuTimelineTime(time: String, modifier: Modifier = Modifier) {
    Text(
        text = time,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        maxLines = 2,
        modifier = modifier.padding(start = 12.dp, top = 14.dp),
    )
}

/**
 * Gallery GUI: one cover in History's cover wall, with how long you've spent on the series under it.
 * Tap resumes, press and hold selects.
 */
@Composable
fun EggikuHistoryCoverTile(
    history: HistoryWithRelations,
    readTime: String?,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .selectedBackground(selected)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
    ) {
        Box {
            MangaCover.Book(
                data = history.coverData,
                contentDescription = history.title,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!history.coverData.isMangaFavorite) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(MR.strings.add_to_library),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                        .combinedClickable(onClick = onClickFavorite)
                        .padding(5.dp)
                        .size(18.dp),
                )
            }
        }
        Text(
            text = history.title,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = readTime ?: eggikuReadTime(history),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
// KMK <--
