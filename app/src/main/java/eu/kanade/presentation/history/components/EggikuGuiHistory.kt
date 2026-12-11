package eu.kanade.presentation.history.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.history.EggikuHistoryReads
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

// KMK -->

/** The last seven days of reading, oldest first, plus the streak up to today */
data class EggikuWeek(
    val days: List<Pair<LocalDate, Long>>,
    val timeMs: Long,
    val chapters: Int,
    val streak: Int,
) {
    val daysRead: Int get() = days.count { it.second > 0 }

    companion object {
        fun of(byDay: Map<LocalDate, EggikuHistoryReads.DayTotal>): EggikuWeek {
            val today = LocalDate.now()
            val days = (6 downTo 0).map { back ->
                val day = today.minusDays(back.toLong())
                day to (byDay[day]?.timeMs ?: 0L)
            }
            val week = (0..6).mapNotNull { byDay[today.minusDays(it.toLong())] }
            var streak = 0
            var day = if ((byDay[today]?.chapters ?: 0) > 0) today else today.minusDays(1)
            while ((byDay[day]?.chapters ?: 0) > 0) {
                streak++
                day = day.minusDays(1)
            }
            return EggikuWeek(days, week.sumOf { it.timeMs }, week.sumOf { it.chapters }, streak)
        }
    }
}

@Composable
private fun Long.duration(): String = milliseconds.toDurationString(LocalContext.current, "0m")

private fun DayOfWeek.letter(): String = getDisplayName(TextStyle.NARROW, Locale.getDefault())

/**
 * Floating Islands: a glass card with this week's reading time, chapters and streak, and a bar for
 * each day.
 */
@Composable
fun IslandsWeekCard(week: EggikuWeek, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val most = week.days.maxOf { it.second }.coerceAtLeast(1L)
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(26.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(KMR.strings.gui_this_week).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = colors.primary,
                )
                Text(
                    text = week.timeMs.duration(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = stringResource(KMR.strings.gui_chapters_count, week.chapters),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.primary.copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = week.streak.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.primary,
                )
                Text(
                    text = stringResource(KMR.strings.gui_day_streak).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .height(78.dp),
        ) {
            week.days.forEachIndexed { index, (day, ms) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.75f * (ms.toFloat() / most).coerceAtLeast(0.06f))
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (index == week.days.lastIndex) colors.primary else colors.onSurface.copy(alpha = 0.18f),
                            ),
                    )
                    Text(
                        text = day.dayOfWeek.letter(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

/** Aurora: a ring for how many days you read this week, with the week's totals beside it */
@Composable
fun AuroraWeekRing(week: EggikuWeek, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val track = colors.onSurface.copy(alpha = 0.12f)
    val fill = colors.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(28.dp))
            .padding(16.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
            Canvas(modifier = Modifier.size(96.dp)) {
                val stroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                drawArc(track, -90f, 360f, useCenter = false, style = stroke)
                drawArc(fill, -90f, 360f * week.daysRead / 7f, useCenter = false, style = stroke)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${week.daysRead}/7",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = stringResource(KMR.strings.gui_days),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(KMR.strings.gui_this_week).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = week.timeMs.duration(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = stringResource(KMR.strings.gui_chapters_count, week.chapters) + " · " +
                    stringResource(KMR.strings.gui_streak_days, week.streak),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/** Aurora: wide glass cards for the series you read last, to jump straight back in */
@Composable
fun AuroraJumpBackIn(
    entries: List<HistoryWithRelations>,
    onResume: (HistoryWithRelations) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier) {
        Text(
            text = stringResource(KMR.strings.gui_jump_back_in),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items = entries, key = { "jump-${it.mangaId}" }) { entry ->
                val total = entry.totalCountCalculated.coerceAtLeast(1)
                val progress = (entry.readCountCalculated.toFloat() / total).coerceIn(0f, 1f)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .width(244.dp)
                        .glassLite(shape = RoundedCornerShape(24.dp))
                        .clickable { onResume(entry) }
                        .padding(10.dp),
                ) {
                    MangaCover.Book(
                        data = entry.coverData,
                        contentDescription = entry.title,
                        modifier = Modifier
                            .width(62.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .weight(1f)
                            .height(88.dp),
                    ) {
                        Column {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(
                                    MR.strings.display_mode_chapter,
                                    formatChapterNumber(entry.chapterNumber),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colors.onSurface.copy(alpha = 0.12f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(colors.onSurface),
                            )
                        }
                    }
                }
            }
        }
    }
}
// KMK <--
