package eu.kanade.presentation.category.components

// KMK -->
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.EggikuCategoryColorDialog
import eu.kanade.presentation.library.components.eggikuCategoryColor
import eu.kanade.presentation.manga.components.MangaCover
import sh.calvin.reorderable.ReorderableCollectionItemScope
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Icon
import tachiyomi.presentation.core.components.material.IconButton
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
// KMK <--

@Composable
fun ReorderableCollectionItemScope.CategoryListItem(
    category: Category,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    // KMK -->
    onHide: () -> Unit,
    // KMK <--
    modifier: Modifier = Modifier,
    // KMK -->
    shelf: List<LibraryManga>? = null,
    hero: Boolean = false,
    tile: Boolean = false,
    locked: Boolean = false,
    // KMK <--
) {
    // KMK -->
    if (shelf != null) {
        StyledCategoryCard(
            category, shelf, hero, tile, locked, onRename, onDelete, onHide, modifier,
        )
        return
    }
    // KMK <--
    ElevatedCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onRename)
                .padding(vertical = MaterialTheme.padding.small)
                .padding(
                    start = MaterialTheme.padding.small,
                    end = MaterialTheme.padding.medium,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.DragHandle,
                contentDescription = null,
                modifier = Modifier
                    .padding(MaterialTheme.padding.medium)
                    .draggableHandle(),
            )
            // KMK -->
            // Tap the dot to pick this category's colour
            var pickColor by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(eggikuCategoryColor(category))
                    .clickable { pickColor = true },
            )
            if (pickColor) EggikuCategoryColorDialog(category = category, onDismiss = { pickColor = false })
            // KMK <--
            Text(
                text = category.name,
                // KMK -->
                color = LocalContentColor.current.let { if (category.hidden) it.copy(alpha = 0.6f) else it },
                textDecoration = TextDecoration.LineThrough.takeIf { category.hidden },
                // KMK <--
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRename) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(MR.strings.action_rename_category),
                )
            }
            // KMK -->
            IconButton(
                onClick = onHide,
                content = {
                    Icon(
                        imageVector = if (category.hidden) {
                            Icons.Outlined.Visibility
                        } else {
                            Icons.Outlined.VisibilityOff
                        },
                        contentDescription = stringResource(KMR.strings.action_hide),
                    )
                },
            )
            // KMK <--
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(MR.strings.action_delete),
                )
            }
        }
    }
}

// KMK -->
@Composable
private fun ReorderableCollectionItemScope.StyledCategoryCard(
    category: Category,
    shelf: List<LibraryManga>,
    hero: Boolean,
    tile: Boolean,
    locked: Boolean,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(LocalEggikuCorners.current.card)
    val color = eggikuCategoryColor(category)
    val covers = remember(shelf, locked) {
        if (locked) emptyList() else shelf.sortedByDescending { it.chapterFetchedAt }.take(3)
    }
    val content = Modifier.fillMaxWidth().clickable(onClick = onRename).padding(if (hero) 20.dp else 12.dp)
    Column(
        modifier.fillMaxWidth().glassLite(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(color.copy(alpha = if (hero || tile) 0.36f else 0.22f), Color.Transparent),
                ),
            ),
    ) {
        if (tile) {
            Column(content, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryCoverFan(covers, hero = false)
                CategorySummary(category, shelf, locked, hero = false)
            }
        } else {
            Row(
                modifier = content,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    CategorySummary(category, shelf, locked, hero)
                }
                CategoryCoverFan(covers, hero)
            }
        }
        StyledCategoryActions(category, onRename, onDelete, onHide)
    }
}

@Composable
private fun CategorySummary(category: Category, shelf: List<LibraryManga>, locked: Boolean, hero: Boolean) {
    Text(
        text = category.name,
        style = if (hero) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    if (!locked) {
        Text(
            text = stringResource(
                KMR.strings.gui_category_counts,
                shelf.size,
                shelf.sumOf { it.totalChapters - it.readCount },
            ),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun CategoryCoverFan(covers: List<LibraryManga>, hero: Boolean) {
    if (covers.isEmpty()) return
    val coverWidth = if (hero) 68.dp else 42.dp
    val step = if (hero) 22.dp else 14.dp
    Box(Modifier.width(coverWidth + step * covers.lastIndex + 8.dp)) {
        covers.forEachIndexed { index, entry ->
            MangaCover.Book(
                data = entry.manga.asMangaCover(),
                modifier = Modifier.offset(x = 4.dp + step * index)
                    .width(coverWidth)
                    .rotate((index * 7 - 7).toFloat()),
            )
        }
    }
}

@Composable
private fun ReorderableCollectionItemScope.StyledCategoryActions(
    category: Category,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onHide: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    var pickColor by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.DragHandle,
            contentDescription = stringResource(KMR.strings.gui_category_reorder),
            modifier = Modifier.size(48.dp).draggableHandle().padding(12.dp),
        )
        Box(Modifier.weight(1f))
        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(KMR.strings.gui_category_actions))
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                val actions = listOf(
                    MR.strings.action_rename_category to onRename,
                    (if (category.hidden) KMR.strings.gui_category_show else KMR.strings.action_hide) to onHide,
                    KMR.strings.gui_category_color to { pickColor = true },
                    MR.strings.action_delete to onDelete,
                )
                actions.forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        onClick = {
                            showMenu = false
                            action()
                        },
                    )
                }
            }
        }
    }
    if (pickColor) EggikuCategoryColorDialog(category = category, onDismiss = { pickColor = false })
}
// KMK <--
