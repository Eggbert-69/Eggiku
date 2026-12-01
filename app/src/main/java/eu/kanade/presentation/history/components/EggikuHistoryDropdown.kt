package eu.kanade.presentation.history.components

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.history.EggikuHistoryReads
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate
import java.util.Date
import kotlin.time.Duration.Companion.milliseconds

// KMK -->
/**
 * Eggiku: under a History entry, how many chapters of that series you read that day and for how
 * long. Tap it to see each chapter with the time you read it and the time spent; tap a chapter to
 * open it. Earlier days are one more tap away.
 */
@Composable
fun EggikuHistoryDropdown(
    lines: List<EggikuHistoryReads.ReadLine>,
    day: LocalDate,
    onOpenChapter: (chapterId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dayLines = remember(lines, day) { lines.filter { it.day == day } }
    if (dayLines.isEmpty()) return
    val context = LocalContext.current
    var expanded by rememberSaveable(day) { mutableStateOf(false) }
    var showEarlier by rememberSaveable(day) { mutableStateOf(false) }
    val earlier = remember(lines, day) {
        lines.filter { it.day < day }.take(MAX_EARLIER).groupBy { it.day }
    }
    val noTime = stringResource(KMR.strings.eggiku_read_time_none)
    fun duration(ms: Long) = ms.milliseconds.toDurationString(context, noTime)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(start = 16.dp, end = 12.dp, top = 2.dp, bottom = 8.dp),
        ) {
            Text(
                text = pluralStringResource(KMR.plurals.history_chapters_that_day, dayLines.size, dayLines.size) +
                    "  ·  " + duration(dayLines.sumOf { it.timeMs }),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = stringResource(
                    if (expanded) KMR.strings.history_hide_chapters else KMR.strings.history_show_chapters,
                ),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(modifier = Modifier.padding(bottom = 6.dp)) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                dayLines.forEach { line -> ReadLineRow(line, ::duration, onOpenChapter) }
                if (earlier.isNotEmpty()) {
                    if (!showEarlier) {
                        TextButton(
                            onClick = { showEarlier = true },
                            modifier = Modifier.padding(start = 4.dp),
                        ) { Text(stringResource(KMR.strings.history_show_earlier_days)) }
                    } else {
                        earlier.forEach { (earlierDay, earlierLines) ->
                            Text(
                                text = relativeDateText(earlierDay) + "  ·  " +
                                    pluralStringResource(
                                        KMR.plurals.history_chapters_that_day,
                                        earlierLines.size,
                                        earlierLines.size,
                                    ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp),
                            )
                            earlierLines.forEach { line -> ReadLineRow(line, ::duration, onOpenChapter) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadLineRow(
    line: EggikuHistoryReads.ReadLine,
    duration: (Long) -> String,
    onOpenChapter: (Long) -> Unit,
) {
    val context = LocalContext.current
    // Follows the phone's 12- or 24-hour setting
    val time = remember(line.at) { DateFormat.getTimeFormat(context).format(Date(line.at)) }
    val label = if (line.chapterNumber >= 0) {
        stringResource(KMR.strings.history_chapter_short, formatChapterNumber(line.chapterNumber))
    } else {
        line.chapterName
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenChapter(line.chapterId) }
            .padding(horizontal = 16.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = time + if (line.timeMs >= 1_000) "  ·  " + duration(line.timeMs) else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

/** Earlier days show at most this many chapters, newest first */
private const val MAX_EARLIER = 60
// KMK <--
