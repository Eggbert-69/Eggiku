package eu.kanade.presentation.track

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.track.model.TrackSearch
import eu.kanade.tachiyomi.ui.manga.track.TrackMatch
import eu.kanade.tachiyomi.util.system.openInBrowser
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Icon
import tachiyomi.presentation.core.components.material.IconButton
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.fadeIn
import tachiyomi.presentation.core.components.material.fadeOut
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.material.slideIn
import tachiyomi.presentation.core.components.material.slideOut
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus
import tachiyomi.presentation.core.util.runOnEnterKeyPressed

// KMK -->
/**
 * Finding a series on a tracker. The one that looks like yours comes first with the reasons why; the rest are below.
 */
@Composable
fun TrackerSearch(
    state: TextFieldState,
    onDispatchQuery: () -> Unit,
    queryResult: Result<List<TrackSearch>>?,
    selected: TrackSearch?,
    onSelectedChange: (TrackSearch) -> Unit,
    onConfirmSelection: (private: Boolean) -> Unit,
    onDismissRequest: () -> Unit,
    supportsPrivateTracking: Boolean,
    trackerName: String = "",
    best: TrackMatch? = null,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val dispatchQueryAndClearFocus: () -> Unit = {
        onDispatchQuery()
        focusManager.clearFocus()
    }
    val colors = MaterialTheme.colorScheme
    val motion = LocalEggikuMotion.current

    Scaffold(
        topBar = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .glass(shape = CircleShape)
                    .padding(horizontal = 6.dp),
            ) {
                IconButton(onClick = onDismissRequest) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(MR.strings.action_bar_up_description))
                }
                BasicTextField(
                    state = state,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .runOnEnterKeyPressed(action = dispatchQueryAndClearFocus),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { dispatchQueryAndClearFocus() },
                    cursorBrush = SolidColor(colors.primary),
                    decorator = {
                        if (state.text.isEmpty()) {
                            Text(
                                text = stringResource(MR.strings.action_search_hint),
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        it()
                    },
                )
                if (state.text.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            state.clearText()
                            focusRequester.requestFocus()
                        },
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(MR.strings.action_reset), tint = colors.onSurfaceVariant)
                    }
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = selected != null,
                enter = motion.fadeIn() + motion.slideIn { it / 2 },
                exit = motion.slideOut { it / 2 } + motion.fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (supportsPrivateTracking) {
                        FilledTonalButton(onClick = { onConfirmSelection(true) }, shape = CircleShape, modifier = Modifier.height(56.dp)) {
                            Text(stringResource(MR.strings.action_toggle_private_on))
                        }
                    }
                    Button(onClick = { onConfirmSelection(false) }, shape = CircleShape, modifier = Modifier.weight(1f).height(56.dp)) {
                        Text(
                            stringResource(KMR.strings.track_this_one),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        val results = queryResult?.getOrNull()
        when {
            queryResult == null -> LoadingScreen(modifier = Modifier.padding(innerPadding))
            results == null -> EmptyScreen(
                modifier = Modifier.padding(innerPadding),
                message = queryResult.exceptionOrNull()?.message ?: stringResource(MR.strings.unknown_error),
            )
            results.isEmpty() -> EmptyScreen(modifier = Modifier.padding(innerPadding), stringRes = MR.strings.no_results_found)
            else -> ScrollbarLazyColumn(
                contentPadding = innerPadding + PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (best != null) {
                    item(key = "best-heading") { ResultHeading(stringResource(KMR.strings.track_best_match, trackerName)) }
                    item(key = "best") {
                        SearchResultItem(best.result, best.result == selected, onClick = { onSelectedChange(best.result) }, match = best)
                    }
                    if (results.size > 1) item(key = "others-heading") { ResultHeading(stringResource(KMR.strings.track_others)) }
                }
                items(
                    items = results.filter { it != best?.result },
                    key = { "tracker-search-${it.hashCode()}" },
                ) {
                    SearchResultItem(it, it == selected, onClick = { onSelectedChange(it) })
                }
            }
        }
    }
}

@Composable
private fun ResultHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp),
    )
}

@Composable
private fun SearchResultItem(
    trackSearch: TrackSearch,
    selected: Boolean,
    onClick: () -> Unit,
    match: TrackMatch? = null,
) {
    val context = LocalContext.current
    val clipboard: Clipboard = LocalClipboard.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val big = match != null || selected
    var dropDownMenuExpanded by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassLite(shape)
            .then(
                if (selected) {
                    Modifier.background(colors.primary.copy(alpha = 0.16f), shape).border(2.dp, colors.primary, shape)
                } else {
                    Modifier
                },
            )
            .combinedClickable(
                onLongClick = { dropDownMenuExpanded = true },
                onClick = {
                    focusManager.clearFocus()
                    onClick()
                },
            )
            .animateContentSize()
            .padding(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            MangaCover.Book(
                data = trackSearch.cover_url,
                modifier = Modifier.width(if (big) 96.dp else 60.dp),
                shape = RoundedCornerShape(16.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = trackSearch.title,
                    maxLines = if (big) 3 else 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                SearchResultItemDropDownMenu(
                    expanded = dropDownMenuExpanded,
                    onCollapseMenu = { dropDownMenuExpanded = false },
                    onCopyName = {
                        scope.launch {
                            clipboard.setClipEntry(ClipData.newPlainText(trackSearch.title, trackSearch.title).toClipEntry())
                        }
                    },
                    onOpenInBrowser = {
                        val url = trackSearch.tracking_url
                        if (url.isNotBlank()) {
                            context.openInBrowser(url)
                        }
                    },
                )
                val people = (trackSearch.authors + trackSearch.artists).distinct().joinToString()
                val status = trackSearch.publishing_status.sentence()
                val facts = listOfNotNull(
                    trackSearch.publishing_type.sentence().ifBlank { null },
                    // Trackers write dates in all sorts of ways; the year is the part that matters here
                    Regex("""\d{4}""").find(trackSearch.start_date)?.value,
                    status.ifBlank { null }.takeIf { big },
                    trackSearch.total_chapters.toInt().takeIf { it > 0 }?.let { pluralStringResource(KMR.plurals.track_chapter_count, it, it) },
                    "★ ${trackSearch.score}".takeIf { big && trackSearch.score > 0 },
                )
                if (facts.isNotEmpty()) {
                    Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                if (people.isNotBlank()) {
                    Text(
                        people,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = if (big) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (match != null) {
                    listOf(
                        match.sameTitle to KMR.strings.track_same_title,
                        match.sameAuthor to KMR.strings.track_same_author,
                        match.chaptersFit to KMR.strings.track_chapters_fit,
                    ).filter { it.first }.forEach { (_, reason) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                            Text(stringResource(reason), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        val description = trackSearch.summary.trim()
        if (selected && description.isNotBlank()) {
            Text(
                text = description,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/** "PUBLISHING_FINISHED" as people write it */
private fun String.sentence() = replace('_', ' ').lowercase().replaceFirstChar { it.titlecase() }
// KMK <--

@Composable
private fun SearchResultItemDropDownMenu(
    expanded: Boolean,
    onCollapseMenu: () -> Unit,
    onCopyName: () -> Unit,
    onOpenInBrowser: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onCollapseMenu,
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(MR.strings.action_copy_to_clipboard)) },
            onClick = {
                onCopyName()
                onCollapseMenu()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(MR.strings.action_open_in_browser)) },
            onClick = {
                onOpenInBrowser()
            },
        )
    }
}

@PreviewLightDark
@Composable
private fun TrackerSearchPreviews(
    @PreviewParameter(TrackerSearchPreviewProvider::class)
    content: @Composable () -> Unit,
) {
    TachiyomiPreviewTheme { content() }
}
