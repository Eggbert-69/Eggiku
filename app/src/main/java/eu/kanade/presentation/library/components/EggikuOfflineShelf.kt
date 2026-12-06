package eu.kanade.presentation.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.data.offline.EggikuOffline
import eu.kanade.tachiyomi.data.shelves.EggikuShelves
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

private data class ShelfUi(
    val entries: List<EggikuOffline.ShelfEntry>,
    val secondsPerChapter: Long,
)

/**
 * Eggiku: the library while you're offline. Only series with downloaded chapters, a card to pick up
 * where you left off, your categories as pills, and how many downloaded chapters are left on each cover.
 */
@Composable
fun EggikuOfflineShelf(
    library: List<LibraryManga>,
    categories: List<Category>,
    onOpenManga: (Long) -> Unit,
    onRead: (mangaId: Long, chapterId: Long) -> Unit,
) {
    val context = LocalContext.current
    val online by EggikuOffline.online.collectAsState()
    val threshold by EggikuOffline.lowWarning().collectPrefAsState()
    val showSleeping by EggikuOffline.showSleeping().collectPrefAsState()
    val ui by produceState<ShelfUi?>(null, library) {
        value = withIOContext { ShelfUi(EggikuOffline.loadShelf(library), EggikuShelves.secondsPerChapter()) }
    }
    var picked by rememberSaveable { mutableLongStateOf(ALL) }
    val sort by EggikuOffline.shelfSort().collectPrefAsState()

    Scaffold(
        topBar = {
            AppBar(
                title = stringResource(KMR.strings.offline_shelf_title),
                actions = {
                    SortButton(sort = sort, onPick = { EggikuOffline.shelfSort().set(it) })
                    TextButton(onClick = EggikuOffline::closeShelf) {
                        Text(stringResource(KMR.strings.offline_full_library))
                    }
                },
            )
        },
    ) { contentPadding ->
        val data = ui
        if (data == null) {
            Box(Modifier.fillMaxSize())
            return@Scaffold
        }
        val shelfIds = remember(data) { data.entries.map { it.item.id }.toSet() }
        val usedCategories = remember(data, categories) {
            val used = data.entries.flatMap { it.item.categories.ifEmpty { listOf(0L) } }.toSet()
            categories.filter { it.id in used }
        }
        fun inPicked(categoryIds: List<Long>) = picked == ALL ||
            categoryIds.ifEmpty { listOf(0L) }.contains(picked)
        val shown = EggikuOffline.sorted(data.entries.filter { inPicked(it.item.categories) }, sort)
        val sleeping = if (showSleeping) {
            library
                .filter { it.id !in shelfIds && inPicked(it.categories) }
                .filterNot { EggikuCategoryLock.isPrivate(it.categories) }
                .sortedBy { it.manga.title.lowercase() }
        } else {
            emptyList()
        }
        val hero = data.entries.firstOrNull { it.next != null }
        val unreadReady = data.entries.sumOf { it.unreadDownloaded }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(108.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "status", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(online)
                    Text(
                        text = stringResource(
                            KMR.strings.offline_summary,
                            data.entries.size,
                            data.entries.sumOf { it.downloaded },
                            EggikuShelves.formatTime(
                                context,
                                EggikuShelves.bingeSeconds(unreadReady.toLong(), data.secondsPerChapter),
                            ),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (data.entries.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) { EmptyShelf() }
            }

            if (hero != null && picked == ALL) {
                item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                    ContinueCard(hero, onRead = { onRead(hero.item.id, hero.next!!.id) })
                }
            }

            if (usedCategories.size > 1) {
                item(key = "pills", span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = picked == ALL,
                                onClick = { picked = ALL },
                                label = { Text(stringResource(KMR.strings.offline_all, data.entries.size)) },
                                shape = CircleShape,
                            )
                        }
                        items(usedCategories, key = { it.id }) { category ->
                            val count = data.entries.count {
                                it.item.categories.ifEmpty { listOf(0L) }.contains(category.id)
                            }
                            FilterChip(
                                selected = picked == category.id,
                                onClick = { picked = category.id },
                                label = {
                                    Text(
                                        "${
                                            if (category.id == 0L) {
                                                stringResource(MR.strings.label_default)
                                            } else {
                                                category.name
                                            }
                                        } $count",
                                    )
                                },
                                shape = CircleShape,
                            )
                        }
                    }
                }
            }

            items(shown, key = { it.item.id }) { entry ->
                ShelfCover(
                    entry = entry,
                    runningLow = entry.unreadDownloaded > 0 && EggikuOffline.isRunningLow(entry, threshold),
                    onClick = { onOpenManga(entry.item.id) },
                )
            }

            if (sleeping.isNotEmpty()) {
                item(key = "sleeping", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(KMR.strings.offline_sleeping, sleeping.size),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                items(sleeping, key = { "sleep-${it.id}" }) { item ->
                    Column(
                        modifier = Modifier
                            .alpha(0.4f)
                            .clickable { onOpenManga(item.id) },
                    ) {
                        MangaCover.Book(
                            data = item.manga.asMangaCover(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        CoverTitle(item.manga.title)
                    }
                }
            }
        }
    }
}

private const val ALL = -1L

@Composable
private fun SortButton(sort: EggikuOffline.Sort, onPick: (EggikuOffline.Sort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = stringResource(KMR.strings.offline_sort))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(
                EggikuOffline.Sort.RECENT to KMR.strings.offline_sort_recent,
                EggikuOffline.Sort.MOST_DOWNLOADED to KMR.strings.offline_sort_most_downloaded,
                EggikuOffline.Sort.FEWEST_DOWNLOADED to KMR.strings.offline_sort_fewest_downloaded,
                EggikuOffline.Sort.MOST_LEFT to KMR.strings.offline_sort_most_left,
                EggikuOffline.Sort.TITLE to KMR.strings.offline_sort_title,
            ).forEach { (option, label) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    trailingIcon = {
                        if (option == sort) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    onClick = {
                        onPick(option)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun StatusPill(online: Boolean) {
    val color = if (online) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(
            imageVector = if (online) Icons.Outlined.Wifi else Icons.Outlined.CloudOff,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(if (online) KMR.strings.offline_badge_online else KMR.strings.offline_badge),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = color,
        )
    }
}

@Composable
private fun ContinueCard(entry: EggikuOffline.ShelfEntry, onRead: () -> Unit) {
    val manga = entry.item.manga
    val shape = RoundedCornerShape(26.dp)
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glass(shape)
            .padding(14.dp),
    ) {
        MangaCover.Book(
            data = manga.asMangaCover(),
            modifier = Modifier.width(76.dp),
            shape = RoundedCornerShape(14.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = stringResource(KMR.strings.offline_continue_label),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = manga.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    KMR.strings.offline_continue_next,
                    entry.next?.name.orEmpty(),
                    entry.unreadDownloaded,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onRead,
                shape = CircleShape,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(KMR.strings.offline_continue))
            }
        }
    }
}

@Composable
private fun ShelfCover(entry: EggikuOffline.ShelfEntry, runningLow: Boolean, onClick: () -> Unit) {
    val manga = entry.item.manga
    val finished = entry.unreadDownloaded == 0
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Box {
            MangaCover.Book(
                data = manga.asMangaCover(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                alpha = if (finished) 0.45f else 1f,
            )
            val (bg, fg) = when {
                finished -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                runningLow ->
                    MaterialTheme.colorScheme.tertiaryContainer to
                        MaterialTheme.colorScheme.onTertiaryContainer
                else -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
            }
            Text(
                text = if (finished) {
                    stringResource(KMR.strings.offline_read_badge)
                } else {
                    entry.unreadDownloaded.toString()
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = fg,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
            if (runningLow) {
                Text(
                    text = stringResource(KMR.strings.offline_running_low),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        CoverTitle(manga.title, faded = finished)
    }
}

@Composable
private fun CoverTitle(title: String, faded: Boolean = false) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        color = if (faded) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.padding(top = 5.dp),
    )
}

@Composable
private fun EmptyShelf() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.LibraryBooks,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = stringResource(KMR.strings.offline_empty_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(KMR.strings.offline_empty_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
// KMK <--
