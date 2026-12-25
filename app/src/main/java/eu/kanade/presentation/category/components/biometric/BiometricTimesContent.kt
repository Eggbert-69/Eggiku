package eu.kanade.presentation.category.components.biometric

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.components.genre.SmallPageHint
import eu.kanade.tachiyomi.ui.base.delegate.SecureActivityDelegate
import eu.kanade.tachiyomi.ui.category.biometric.TimeRange
import eu.kanade.tachiyomi.ui.category.biometric.TimeRangeItem
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// KMK -->
/** When the app locks: your day as a ring, the days of the week, and the times themselves */
@Composable
fun BiometricTimesContent(
    timeRanges: ImmutableList<TimeRangeItem>,
    days: Int,
    onToggleDay: (Int) -> Unit,
    lazyListState: LazyListState,
    paddingValues: PaddingValues,
    onClickDelete: (TimeRangeItem) -> Unit,
) {
    LazyColumn(
        state = lazyListState,
        contentPadding = paddingValues,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "biometric-day") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .glassLite(RoundedCornerShape(30.dp))
                    .padding(horizontal = 12.dp, vertical = 16.dp),
            ) {
                LockRing(timeRanges.map { it.timeRange }, everLocks = days != 0)
                LockDays(days, onToggleDay)
            }
        }
        if (timeRanges.isEmpty()) {
            item(key = "biometric-hint") { SmallPageHint(stringResource(KMR.strings.lock_hint)) }
        } else {
            item(key = "biometric-heading") { SmallPageHint(stringResource(KMR.strings.lock_between)) }
        }
        items(timeRanges, key = { "biometric-${it.formattedString}" }) { timeRange ->
            BiometricTimesListItem(
                modifier = Modifier.animateItem().widthIn(max = 720.dp),
                timeRange = timeRange,
                onDelete = { onClickDelete(timeRange) },
            )
        }
    }
}

@Composable
private fun LockRing(ranges: List<TimeRange>, everLocks: Boolean) {
    val pieces = ranges.flatMap { it.minutes() }
    val locked = pieces.sumOf { it.last - it.first }
    val allDay = ranges.isEmpty()
    val colors = MaterialTheme.colorScheme
    val clock = android.text.format.DateFormat.getTimeFormat(LocalContext.current).apply { timeZone = TimeZone.getTimeZone("UTC") }
    val shown by animateFloatAsState(if (everLocks) 1f else 0.3f, LocalEggikuMotion.current.tween(200), label = "lockRing")
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(clock.format(0L), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Box(contentAlignment = Alignment.Center, modifier = Modifier.widthIn(max = 200.dp).aspectRatio(1f)) {
            Canvas(Modifier.fillMaxSize()) {
                val thick = 18.dp.toPx()
                val inset = Offset(thick / 2, thick / 2)
                val area = Size(size.width - thick, size.height - thick)
                drawArc(colors.onSurface.copy(alpha = 0.12f), 0f, 360f, false, inset, area, style = Stroke(thick))
                val arcs = if (allDay) listOf(0..TimeRange.DAY_MINUTES) else pieces
                arcs.forEach { piece ->
                    val start = piece.first * 360f / TimeRange.DAY_MINUTES - 90f
                    val sweep = (piece.last - piece.first) * 360f / TimeRange.DAY_MINUTES
                    drawArc(colors.primary.copy(alpha = shown), start, sweep, false, inset, area, style = Stroke(thick, cap = StrokeCap.Round))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(30.dp)) {
                Icon(if (everLocks) Icons.Outlined.Lock else Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(28.dp))
                if (!everLocks || allDay) {
                    Text(
                        stringResource(if (everLocks) KMR.strings.lock_all_day else KMR.strings.lock_never),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(hoursAndMinutes(locked), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(KMR.strings.lock_a_day),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
        Text(clock.format(12 * 60 * 60 * 1000L), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
    }
}

private val weekDays = listOf(
    DayOfWeek.SUNDAY to SecureActivityDelegate.LOCK_SUNDAY,
    DayOfWeek.MONDAY to SecureActivityDelegate.LOCK_MONDAY,
    DayOfWeek.TUESDAY to SecureActivityDelegate.LOCK_TUESDAY,
    DayOfWeek.WEDNESDAY to SecureActivityDelegate.LOCK_WEDNESDAY,
    DayOfWeek.THURSDAY to SecureActivityDelegate.LOCK_THURSDAY,
    DayOfWeek.FRIDAY to SecureActivityDelegate.LOCK_FRIDAY,
    DayOfWeek.SATURDAY to SecureActivityDelegate.LOCK_SATURDAY,
)

@Composable
private fun LockDays(days: Int, onToggle: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    // The week starts where the phone's does
    val first = Calendar.getInstance().firstDayOfWeek - Calendar.SUNDAY
    val week = weekDays.drop(first) + weekDays.take(first)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
        week.forEach { (day, bit) ->
            val on = days and bit != 0
            val name = day.getDisplayName(TextStyle.FULL, Locale.getDefault())
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 44.dp)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(if (on) colors.inverseSurface else colors.onSurface.copy(alpha = 0.08f))
                    .toggleable(value = on, role = Role.Checkbox) { onToggle(bit) }
                    .semantics { contentDescription = name },
            ) {
                Text(
                    day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (on) colors.inverseOnSurface else colors.onSurface,
                )
            }
        }
    }
}

internal fun hoursAndMinutes(minutes: Int): String = listOfNotNull(
    "${minutes / 60}h".takeIf { minutes >= 60 },
    "${minutes % 60}m".takeIf { minutes % 60 != 0 || minutes < 60 },
).joinToString(" ")
// KMK <--
