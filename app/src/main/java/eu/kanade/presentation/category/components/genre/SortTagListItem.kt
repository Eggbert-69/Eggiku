package eu.kanade.presentation.category.components.genre

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.eggikuTagColor
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.ui.category.genre.TagShelf
import sh.calvin.reorderable.ReorderableCollectionItemScope
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
@Composable
fun ReorderableCollectionItemScope.SortTagListItem(
    modifier: Modifier,
    tag: String,
    place: Int,
    shelf: TagShelf?,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDropped: () -> Unit,
    onDelete: () -> Unit,
) {
    val moveUp = stringResource(KMR.strings.tags_move_up)
    val moveDown = stringResource(KMR.strings.tags_move_down)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .glassLite(RoundedCornerShape(26.dp))
            .background(Brush.horizontalGradient(0f to eggikuTagColor(tag).copy(alpha = 0.42f), 0.6f to Color.Transparent))
            // Without a finger to drag with, the same moves are there as actions
            .semantics {
                customActions = listOfNotNull(
                    onMoveUp?.let { move -> CustomAccessibilityAction(moveUp) { move().let { true } } },
                    onMoveDown?.let { move -> CustomAccessibilityAction(moveDown) { move().let { true } } },
                )
            }
            .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Text(
            place.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 38.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                tag,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (shelf != null) {
                Text(
                    pluralStringResource(KMR.plurals.tags_series, shelf.count, shelf.count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val covers = shelf?.covers.orEmpty()
        if (covers.isNotEmpty()) {
            Box(Modifier.width(36.dp + 16.dp * covers.lastIndex + 6.dp)) {
                covers.forEachIndexed { index, manga ->
                    MangaCover.Book(
                        data = manga.asMangaCover(),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .offset(x = 3.dp + 16.dp * index)
                            .width(34.dp)
                            .rotate(index * 7f - 7f * covers.lastIndex / 2f),
                    )
                }
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = stringResource(MR.strings.action_delete), tint = MaterialTheme.colorScheme.error)
        }
        Icon(
            Icons.Outlined.DragHandle,
            contentDescription = stringResource(KMR.strings.gui_category_reorder),
            modifier = Modifier.size(44.dp).draggableHandle(onDragStopped = onDropped).padding(10.dp),
        )
    }
}
// KMK <--
