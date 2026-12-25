package eu.kanade.presentation.track

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.WheelNumberPicker
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

@Composable
fun TrackStatusSelector(
    selection: Long,
    onSelectionChange: (Long) -> Unit,
    selections: Map<Long, StringResource?>,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    BaseSelector(
        title = stringResource(MR.strings.status),
        content = {
            val state = rememberLazyListState()
            ScrollbarLazyColumn(state = state) {
                selections.forEach { (key, value) ->
                    val isSelected = selection == key
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .selectable(
                                    selected = isSelected,
                                    onClick = { onSelectionChange(key) },
                                )
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize(),
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                            )
                            Text(
                                text = value?.let { stringResource(it) } ?: "",
                                style = MaterialTheme.typography.bodyLarge.merge(),
                                modifier = Modifier.padding(start = 24.dp),
                            )
                        }
                    }
                }
            }
            if (state.canScrollBackward) HorizontalDivider(modifier = Modifier.align(Alignment.TopCenter))
            if (state.canScrollForward) HorizontalDivider(modifier = Modifier.align(Alignment.BottomCenter))
        },
        onConfirm = onConfirm,
        onDismissRequest = onDismissRequest,
    )
}

@Composable
fun TrackChapterSelector(
    selection: Int,
    onSelectionChange: (Int) -> Unit,
    range: Iterable<Int>,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    BaseSelector(
        title = stringResource(MR.strings.chapters),
        content = {
            WheelNumberPicker(
                items = range.toImmutableList(),
                modifier = Modifier.align(Alignment.Center),
                startIndex = selection,
                onSelectionChanged = { onSelectionChange(it) },
            )
        },
        onConfirm = onConfirm,
        onDismissRequest = onDismissRequest,
    )
}

// KMK -->
/** Slide to score; the egg fills up as you go. Works on any tracker's own scale: tens, hundreds, stars or faces. */
@Composable
fun TrackScoreSelector(
    selection: String,
    onSelectionChange: (String) -> Unit,
    selections: ImmutableList<String>,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    /** More trackers follow this series, so the score can go to all of them */
    canScoreAll: Boolean = false,
    scoreAll: Boolean = false,
    onScoreAllChange: (Boolean) -> Unit = {},
) {
    val index = selections.indexOf(selection).coerceAtLeast(0)
    val last = selections.lastIndex.coerceAtLeast(1)
    BaseSelector(
        title = stringResource(KMR.strings.track_your_score),
        action = {
            TextButton(onClick = { onSelectionChange(selections.first()) }, enabled = index > 0) {
                Text(stringResource(KMR.strings.track_score_clear))
            }
        },
        content = {
            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    EggFill(index.toFloat() / last, Modifier.size(width = 78.dp, height = 96.dp))
                    Column {
                        Text(
                            if (index == 0) "–" else selections[index],
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            scoreWord(index.toFloat() / last),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Slider(
                    value = index.toFloat(),
                    onValueChange = { onSelectionChange(selections[it.roundToInt().coerceIn(0, selections.lastIndex)]) },
                    valueRange = 0f..last.toFloat(),
                    // Hundreds of little stops would only be noise
                    steps = if (last in 2..20) last - 1 else 0,
                    modifier = Modifier.padding(top = 12.dp),
                )
                if (canScoreAll) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f))
                            .toggleable(value = scoreAll, role = Role.Switch, onValueChange = onScoreAllChange)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(stringResource(KMR.strings.track_score_all), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = scoreAll, onCheckedChange = null)
                    }
                }
            }
        },
        onConfirm = onConfirm,
        onDismissRequest = onDismissRequest,
    )
}

@Composable
private fun scoreWord(share: Float): String {
    val words = listOf(
        KMR.strings.track_score_none,
        KMR.strings.track_score_1,
        KMR.strings.track_score_2,
        KMR.strings.track_score_3,
        KMR.strings.track_score_4,
        KMR.strings.track_score_5,
        KMR.strings.track_score_6,
        KMR.strings.track_score_7,
        KMR.strings.track_score_8,
        KMR.strings.track_score_9,
        KMR.strings.track_score_10,
    )
    return stringResource(if (share <= 0f) words.first() else words[(share * 10).roundToInt().coerceIn(1, 10)])
}

/** A day Eggiku already knows, one tap away: today, or when you read the first or last chapter */
data class TrackDateSuggestion(val label: StringResource, val millis: Long)

@Composable
fun TrackDateSelector(
    title: String,
    initialSelectedDateMillis: Long,
    selectableDates: SelectableDates,
    onConfirm: (Long) -> Unit,
    onRemove: (() -> Unit)?,
    onDismissRequest: () -> Unit,
    suggestions: List<TrackDateSuggestion> = emptyList(),
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialSelectedDateMillis,
        selectableDates = selectableDates,
    )
    BaseSelector(
        title = title,
        action = {
            if (onRemove != null) {
                TextButton(onClick = onRemove) { Text(stringResource(MR.strings.action_remove)) }
            }
        },
        content = {
            Column(Modifier.fillMaxWidth()) {
                if (suggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        suggestions.forEach { suggestion ->
                            FilterChip(
                                selected = pickerState.selectedDateMillis == suggestion.millis,
                                onClick = {
                                    pickerState.selectedDateMillis = suggestion.millis
                                    pickerState.displayedMonthMillis = suggestion.millis
                                },
                                label = { Text(stringResource(suggestion.label)) },
                                shape = CircleShape,
                            )
                        }
                    }
                }
                DatePicker(
                    state = pickerState,
                    title = null,
                    headline = null,
                    showModeToggle = false,
                    colors = DatePickerDefaults.colors(containerColor = Color.Transparent),
                )
            }
        },
        confirmEnabled = pickerState.selectedDateMillis != null,
        onConfirm = { pickerState.selectedDateMillis?.let(onConfirm) },
        onDismissRequest = onDismissRequest,
    )
}
// KMK <--

// KMK -->
/** A page inside the tracker sheet, with the sheet's own look instead of a dialog's */
@Composable
private fun BaseSelector(
    title: String,
    content: @Composable BoxScope.() -> Unit,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    confirmEnabled: Boolean = true,
    action: @Composable RowScope.() -> Unit = {},
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp)
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 44.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            action()
        }
        // Long lists scroll by themselves, which only works inside a set height
        Box(modifier = Modifier.fillMaxWidth().heightIn(max = 760.dp), content = content)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onDismissRequest, shape = CircleShape, modifier = Modifier.weight(1f).height(52.dp)) {
                Text(stringResource(MR.strings.action_cancel))
            }
            Button(onClick = onConfirm, enabled = confirmEnabled, shape = CircleShape, modifier = Modifier.weight(1f).height(52.dp)) {
                Text(stringResource(MR.strings.action_save), fontWeight = FontWeight.Bold)
            }
        }
    }
}
// KMK <--

@PreviewLightDark
@Composable
private fun TrackStatusSelectorPreviews() {
    TachiyomiPreviewTheme {
        Surface {
            TrackStatusSelector(
                selection = 1,
                onSelectionChange = {},
                selections = persistentMapOf(
                    // Anilist values
                    1L to MR.strings.reading,
                    2L to MR.strings.plan_to_read,
                    3L to MR.strings.completed,
                    4L to MR.strings.on_hold,
                    5L to MR.strings.dropped,
                    6L to MR.strings.repeating,
                ),
                onConfirm = {},
                onDismissRequest = {},
            )
        }
    }
}
