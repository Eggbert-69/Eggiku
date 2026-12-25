package eu.kanade.presentation.category.components.genre

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.category.genre.TagShelf
import kotlinx.collections.immutable.ImmutableList
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/** Tags in the order they sort by, each with its place, how many series have it and a few covers. Drag to reorder. */
@Composable
fun SortTagContent(
    tags: ImmutableList<String>,
    shelves: Map<String, TagShelf>,
    lazyListState: LazyListState,
    paddingValues: PaddingValues,
    onClickDelete: (String) -> Unit,
    onMove: (String, Int) -> Unit,
) {
    val shown = remember { tags.toMutableStateList() }
    val reorderable = rememberReorderableLazyListState(lazyListState, paddingValues) { from, to ->
        val start = shown.indexOfFirst { keyOf(it) == from.key }
        val end = shown.indexOfFirst { keyOf(it) == to.key }
        if (start >= 0 && end >= 0) shown.add(end, shown.removeAt(start))
    }
    LaunchedEffect(tags, reorderable.isAnyItemDragging) {
        // While something is held, the list in hand is the one that counts
        if (!reorderable.isAnyItemDragging && shown.toList() != tags && shown.toSet() != tags.toSet()) {
            shown.clear()
            shown.addAll(tags)
        }
    }
    LazyColumn(
        state = lazyListState,
        contentPadding = paddingValues,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "sort-tag-hint") { SmallPageHint(stringResource(KMR.strings.tags_hint)) }
        itemsIndexed(shown, key = { _, tag -> keyOf(tag) }) { index, tag ->
            ReorderableItem(reorderable, keyOf(tag)) {
                fun moveTo(to: Int) {
                    shown.add(to, shown.removeAt(index))
                    onMove(tag, to)
                }
                SortTagListItem(
                    modifier = Modifier.animateItem().widthIn(max = 720.dp),
                    tag = tag,
                    place = index + 1,
                    shelf = shelves[tag],
                    onMoveUp = { moveTo(index - 1) }.takeIf { index > 0 },
                    onMoveDown = { moveTo(index + 1) }.takeIf { index < shown.lastIndex },
                    onDropped = { onMove(tag, shown.indexOf(tag)) },
                    onDelete = { onClickDelete(tag) },
                )
            }
        }
    }
}

private fun keyOf(tag: String) = "sort-tag-$tag"

/** The line under the title that says what a small settings page is for */
@Composable
internal fun SmallPageHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
    )
}
// KMK <--
