package eu.kanade.presentation.track

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.track.components.TrackLogoIcon
import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.ui.manga.track.TrackItem
import eu.kanade.tachiyomi.util.lang.toLocalDate
import eu.kanade.tachiyomi.util.system.copyToClipboard
import tachiyomi.domain.track.model.Track
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Icon
import tachiyomi.presentation.core.components.material.IconButton
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter

// KMK -->
/**
 * The tracker sheet: a card per tracker with everything on it. Chapters go up and down with a tap, the status is a row
 * of pills, and only the score, dates and series open a page of their own.
 */
@Composable
fun TrackInfoDialogHome(
    trackItems: List<TrackItem>,
    dateFormat: DateTimeFormatter,
    /** Chapters you just tapped to, by tracker, before the tracker has them */
    pendingChapters: Map<Long, Int>,
    pendingStatus: Map<Long, Long>,
    onStepChapter: (TrackItem, Int) -> Unit,
    onStepAll: () -> Unit,
    onStatusPick: (TrackItem, Long) -> Unit,
    onChapterClick: (TrackItem) -> Unit,
    onScoreClick: (TrackItem) -> Unit,
    onStartDateEdit: (TrackItem) -> Unit,
    onEndDateEdit: (TrackItem) -> Unit,
    onNewSearch: (TrackItem) -> Unit,
    onOpenInBrowser: (TrackItem) -> Unit,
    onRemoved: (TrackItem) -> Unit,
    onCopyLink: (TrackItem) -> Unit,
    onTogglePrivate: (TrackItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .animateContentSize()
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 16.dp)
            .windowInsetsPadding(WindowInsets.systemBars),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 44.dp).padding(horizontal = 6.dp)) {
            Text(
                text = stringResource(MR.strings.manga_tracking_tab),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (trackItems.count { it.track != null } > 1) {
                Button(onClick = onStepAll, shape = CircleShape, contentPadding = PaddingValues(horizontal = 18.dp)) {
                    Text(stringResource(KMR.strings.track_plus_all), fontWeight = FontWeight.Bold)
                }
            }
        }
        // What you're tracking first, then what you could add
        trackItems.sortedBy { it.track == null }.forEach { item ->
            val track = item.track
            if (track == null) {
                UntrackedCard(item.tracker, onAdd = { onNewSearch(item) })
            } else {
                TrackerCard(
                    item = item,
                    track = track,
                    dateFormat = dateFormat,
                    chapter = pendingChapters[item.tracker.id] ?: track.lastChapterRead.toInt(),
                    status = pendingStatus[item.tracker.id] ?: track.status,
                    onStep = { onStepChapter(item, it) },
                    onStatusPick = { onStatusPick(item, it) },
                    onChapterClick = { onChapterClick(item) },
                    onScoreClick = { onScoreClick(item) },
                    onStartDateEdit = { onStartDateEdit(item) },
                    onEndDateEdit = { onEndDateEdit(item) },
                    onNewSearch = { onNewSearch(item) },
                    onOpenInBrowser = { onOpenInBrowser(item) },
                    onRemoved = { onRemoved(item) },
                    onCopyLink = { onCopyLink(item) },
                    onTogglePrivate = { onTogglePrivate(item) }.takeIf { item.tracker.supportsPrivateTracking },
                )
            }
        }
    }
}

private val CardShape = RoundedCornerShape(26.dp)

@Composable
private fun TrackerCard(
    item: TrackItem,
    track: Track,
    dateFormat: DateTimeFormatter,
    chapter: Int,
    status: Long,
    onStep: (Int) -> Unit,
    onStatusPick: (Long) -> Unit,
    onChapterClick: () -> Unit,
    onScoreClick: () -> Unit,
    onStartDateEdit: () -> Unit,
    onEndDateEdit: () -> Unit,
    onNewSearch: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onRemoved: () -> Unit,
    onCopyLink: () -> Unit,
    onTogglePrivate: (() -> Unit)?,
) {
    val context = LocalContext.current
    val tracker = item.tracker
    val colors = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glassLite(CardShape)
            .padding(vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 4.dp)) {
            BadgedBox(
                badge = {
                    if (track.private) {
                        Badge(containerColor = colors.primary, contentColor = colors.onPrimary, modifier = Modifier.absoluteOffset(x = (-5).dp)) {
                            Icon(
                                imageVector = Icons.Filled.VisibilityOff,
                                contentDescription = stringResource(MR.strings.tracked_privately),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                },
            ) {
                TrackLogoIcon(tracker = tracker, onClick = onOpenInBrowser, onLongClick = onCopyLink)
            }
            // The series it's matched to, so a wrong match shows. Tap to pick another, hold to copy.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .combinedClickable(
                        onClickLabel = stringResource(KMR.strings.track_change_series),
                        onClick = onNewSearch,
                        onLongClick = { context.copyToClipboard(track.title, track.title) },
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    tracker.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (tracker.getScoreList().isNotEmpty()) {
                val score = tracker.displayScore(track).takeIf { track.score != 0.0 }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(colors.onSurface.copy(alpha = 0.09f))
                        .clickable(onClickLabel = stringResource(KMR.strings.track_your_score), onClick = onScoreClick)
                        .padding(horizontal = 14.dp),
                ) {
                    EggFill(if (score == null) 0f else 1f, Modifier.size(width = 14.dp, height = 18.dp))
                    Text(
                        score ?: stringResource(MR.strings.score),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (score == null) colors.onSurfaceVariant else colors.onSurface,
                    )
                }
            }
            TrackInfoItemMenu(
                onNewSearch = onNewSearch,
                onOpenInBrowser = onOpenInBrowser,
                onRemoved = onRemoved,
                onCopyLink = onCopyLink,
                private = track.private,
                onTogglePrivate = onTogglePrivate,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            val total = track.totalChapters
            StepButton("−", stringResource(KMR.strings.track_one_back), strong = false, enabled = chapter > 0) { onStep(-1) }
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClickLabel = stringResource(KMR.strings.track_pick_chapter), onClick = onChapterClick)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                Row {
                    Text(
                        chapter.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        if (total > 0) {
                            stringResource(KMR.strings.track_of_total, total.toInt())
                        } else {
                            stringResource(MR.strings.chapters).lowercase()
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(start = 5.dp).alignByBaseline(),
                    )
                }
                if (total > 0) {
                    val progress by animateFloatAsState(
                        (chapter.toFloat() / total).coerceIn(0f, 1f),
                        LocalEggikuMotion.current.tween(200),
                        label = "trackProgress",
                    )
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(colors.onSurface.copy(alpha = 0.13f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(progress).clip(CircleShape).background(colors.primary))
                    }
                }
            }
            StepButton("+", stringResource(KMR.strings.track_one_ahead), strong = true, enabled = total <= 0 || chapter < total) { onStep(1) }
        }

        val statuses = remember(tracker) { tracker.getStatusList() }
        val pills = rememberLazyListState(initialFirstVisibleItemIndex = statuses.indexOf(status).coerceAtLeast(0))
        // One picked at the edge comes all the way in, with the one before it still in view
        LaunchedEffect(status) {
            val index = statuses.indexOf(status)
            val room = pills.layoutInfo
            val pill = room.visibleItemsInfo.firstOrNull { it.index == index }
            if (pill != null && pill.offset + pill.size > room.viewportEndOffset - room.afterContentPadding) {
                pills.animateScrollToItem((index - 1).coerceAtLeast(0))
            }
        }
        LazyRow(
            state = pills,
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(statuses, key = { it }) { option ->
                val picked = option == status
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(if (picked) colors.inverseSurface else colors.onSurface.copy(alpha = 0.08f))
                        .selectable(selected = picked, role = Role.RadioButton) { if (!picked) onStatusPick(option) }
                        .padding(horizontal = 16.dp),
                ) {
                    Text(
                        tracker.getStatus(option)?.let { stringResource(it) }.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (picked) colors.inverseOnSurface else colors.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }

        if (tracker.supportsReadingDates) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 14.dp)) {
                listOf(
                    Triple(MR.strings.track_started_reading_date, track.startDate, onStartDateEdit),
                    Triple(MR.strings.track_finished_reading_date, track.finishDate, onEndDateEdit),
                ).forEach { (label, date, onEdit) ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.onSurface.copy(alpha = 0.06f))
                            .clickable(onClick = onEdit)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Text(
                            if (date != 0L) dateFormat.format(date.toLocalDate()) else stringResource(KMR.strings.track_not_set),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (date != 0L) FontWeight.Bold else FontWeight.Normal,
                            color = if (date != 0L) colors.onSurface else colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepButton(sign: String, label: String, strong: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(CircleShape)
            .background(if (strong) colors.primary else colors.onSurface.copy(alpha = 0.1f))
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics { contentDescription = label },
    ) {
        Text(
            sign,
            style = MaterialTheme.typography.headlineSmall,
            color = if (strong) colors.onPrimary else colors.onSurface,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

/** A tracker you're signed in to that isn't following this series yet */
@Composable
private fun UntrackedCard(tracker: Tracker, onAdd: () -> Unit) {
    val line = MaterialTheme.colorScheme.outline
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onAdd)
            .drawBehind {
                drawRoundRect(
                    color = line.copy(alpha = 0.6f),
                    cornerRadius = CornerRadius(26.dp.toPx()),
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
                )
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        TrackLogoIcon(tracker)
        Text(
            tracker.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        FilledTonalButton(onClick = onAdd, shape = CircleShape) { Text(stringResource(MR.strings.action_add)) }
    }
}

/** An egg filled up to [level] with yolk */
@Composable
internal fun EggFill(level: Float, modifier: Modifier = Modifier) {
    val empty = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val shown by animateFloatAsState(level.coerceIn(0f, 1f), LocalEggikuMotion.current.spring(), label = "eggFill")
    Canvas(modifier) {
        val sx = size.width / 100f
        val sy = size.height / 120f
        val egg = Path().apply {
            moveTo(50f * sx, 4f * sy)
            cubicTo(28f * sx, 4f * sy, 6f * sx, 46f * sy, 6f * sx, 74f * sy)
            arcTo(Rect(6f * sx, 32f * sy, 94f * sx, 116f * sy), 180f, -180f, false)
            cubicTo(94f * sx, 46f * sy, 72f * sx, 4f * sy, 50f * sx, 4f * sy)
            close()
        }
        clipPath(egg) {
            drawRect(empty)
            drawRect(Yolk, topLeft = Offset(0f, size.height * (1f - shown)))
        }
    }
}

internal val Yolk = Color(0xFFFFC94D)
// KMK <--

@Composable
private fun TrackInfoItemMenu(
    // KMK -->
    onNewSearch: () -> Unit,
    // KMK <--
    onOpenInBrowser: () -> Unit,
    onRemoved: () -> Unit,
    onCopyLink: () -> Unit,
    private: Boolean,
    onTogglePrivate: (() -> Unit)?,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.wrapContentSize(Alignment.TopStart)) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(MR.strings.label_more),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(MR.strings.action_open_in_browser)) },
                onClick = {
                    onOpenInBrowser()
                    expanded = false
                },
            )
            // KMK -->
            DropdownMenuItem(
                text = { Text(stringResource(KMR.strings.track_change_series)) },
                onClick = {
                    onNewSearch()
                    expanded = false
                },
            )
            // KMK <--
            DropdownMenuItem(
                text = { Text(stringResource(MR.strings.action_copy_link)) },
                onClick = {
                    onCopyLink()
                    expanded = false
                },
            )
            if (onTogglePrivate != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (private) {
                                    MR.strings.action_toggle_private_off
                                } else {
                                    MR.strings.action_toggle_private_on
                                },
                            ),
                        )
                    },
                    onClick = {
                        onTogglePrivate()
                        expanded = false
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(MR.strings.action_remove)) },
                onClick = {
                    onRemoved()
                    expanded = false
                },
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun TrackInfoDialogHomePreviews(
    @PreviewParameter(TrackInfoDialogHomePreviewProvider::class)
    content: @Composable () -> Unit,
) {
    TachiyomiPreviewTheme {
        Surface {
            content()
        }
    }
}
