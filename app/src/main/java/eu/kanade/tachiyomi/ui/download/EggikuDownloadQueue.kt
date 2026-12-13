package eu.kanade.tachiyomi.ui.download

// KMK -->
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.data.download.model.Download
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus

@Composable
internal fun EggikuDownloadQueue(
    screenModel: DownloadQueueScreenModel,
    contentPadding: PaddingValues,
    aurora: Boolean,
) {
    val queue by screenModel.queue.collectAsState()
    val completed by screenModel.completed.collectAsState()
    val running by screenModel.isDownloaderRunning.collectAsState()
    val statusFlow = remember(queue) {
        if (queue.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(queue.map { it.statusFlow }) { states ->
                queue.mapIndexed { index, download -> download.chapter.id to states[index] }.toMap()
            }
        }
    }
    val statuses by statusFlow.collectAsState(emptyMap())
    fun Download.state() = statuses[chapter.id] ?: status
    var dragOrder by remember { mutableStateOf<List<Long>?>(null) }
    val byKey = queue.associateBy { it.chapter.id }
    val displayedQueue = dragOrder?.let { order ->
        order.mapNotNull(byKey::get) + queue.filter { it.chapter.id !in order }
    } ?: queue
    val active = displayedQueue.filter { it.state() == Download.State.DOWNLOADING }
    val failed = displayedQueue.filter { it.state() == Download.State.ERROR }
    val waiting = displayedQueue.filter { it.state() == Download.State.QUEUE || it.state() == Download.State.NOT_DOWNLOADED }
        .groupBy { it.manga.id }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(LocalEggikuCorners.current.card)
    val padding = contentPadding + PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState, padding) { from, to ->
        val source = (from.key as? Long)?.let(byKey::get) ?: return@rememberReorderableLazyListState
        val target = (to.key as? Long)?.let(byKey::get) ?: return@rememberReorderableLazyListState
        if (source.state() != target.state()) return@rememberReorderableLazyListState
        val after = from.index < to.index
        val sourceGroup = waiting[source.manga.id].orEmpty()
        val targetGroup = waiting[target.manga.id].orEmpty()
        val movingSeries = source.manga.id != target.manga.id && source in sourceGroup && target in targetGroup
        val moving = if (movingSeries) sourceGroup.map { it.chapter.id } else listOf(source.chapter.id)
        val anchor = when {
            !movingSeries -> target
            after -> targetGroup.last()
            else -> targetGroup.first()
        }
        val order = displayedQueue.map { it.chapter.id }.filterNot { it in moving }.toMutableList()
        order.addAll(order.indexOf(anchor.chapter.id) + if (after) 1 else 0, moving)
        dragOrder = order
    }

    LaunchedEffect(reorder.isAnyItemDragging) {
        if (!reorder.isAnyItemDragging) {
            dragOrder?.let(screenModel::applyQueueOrder)
            dragOrder = null
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = padding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "queue-progress") {
            val done = completed + queue.count { it.state() == Download.State.DOWNLOADED }
            val total = done + active.size + failed.size + waiting.values.sumOf { it.size }
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().glassLite(shape)
                    .background(
                        Brush.horizontalGradient(
                            listOf((if (aurora) colors.tertiary else colors.primary).copy(alpha = 0.22f), Color.Transparent),
                        ),
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        progress = { if (total > 0) done.toFloat() / total else 0f },
                        modifier = Modifier.size(if (aurora) 68.dp else 54.dp),
                    )
                    Text(
                        text = stringResource(KMR.strings.gui_queue_done, done, total),
                        style = if (aurora) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { if (running) screenModel.pauseDownloads() else screenModel.startDownloads() }) {
                        Text(if (running) stringResource(KMR.strings.gui_queue_pause) else stringResource(MR.strings.action_resume))
                    }
                    OutlinedButton(onClick = screenModel::clearQueue) {
                        Text(stringResource(KMR.strings.gui_queue_clear))
                    }
                }
            }
        }

        fun heading(key: String, label: @Composable () -> String) {
            item(key = key) {
                Text(
                    text = label(),
                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        fun chapter(download: Download, showSeries: Boolean) {
            item(key = download.chapter.id) {
                ReorderableItem(reorder, download.chapter.id) {
                    val featured = aurora && download.state() == Download.State.DOWNLOADING
                    QueueChapterCard(
                        download = download,
                        status = download.state(),
                        showSeries = showSeries,
                        featured = featured,
                        screenModel = screenModel,
                        dragHandle = {
                            Icon(
                                imageVector = Icons.Outlined.DragHandle,
                                contentDescription = stringResource(KMR.strings.gui_queue_reorder),
                                modifier = Modifier.size(48.dp).draggableHandle().padding(10.dp),
                            )
                        },
                        modifier = Modifier.animateItem().widthIn(max = 720.dp).fillMaxWidth().glassLite(shape),
                    )
                }
            }
        }

        if (active.isNotEmpty()) {
            heading("queue-active") { stringResource(KMR.strings.gui_queue_now) }
            active.forEach { chapter(it, showSeries = true) }
        }
        if (waiting.isNotEmpty()) {
            heading("queue-waiting") { stringResource(KMR.strings.gui_queue_next) }
            waiting.forEach { (mangaId, downloads) ->
                heading("queue-series-$mangaId") { downloads.first().manga.title }
                downloads.forEach { chapter(it, showSeries = false) }
            }
        }
        if (failed.isNotEmpty()) {
            heading("queue-failed") { stringResource(KMR.strings.gui_queue_failed) }
            failed.forEach { chapter(it, showSeries = true) }
        }
    }
}

@Composable
private fun QueueChapterCard(
    download: Download,
    status: Download.State,
    showSeries: Boolean,
    featured: Boolean,
    screenModel: DownloadQueueScreenModel,
    dragHandle: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = status == Download.State.DOWNLOADING
    val failed = status == Download.State.ERROR
    val colors = MaterialTheme.colorScheme
    val tint = when {
        failed -> colors.error.copy(alpha = 0.12f)
        featured -> colors.tertiary.copy(alpha = 0.18f)
        else -> Color.Transparent
    }
    Column(
        modifier.background(tint)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            dragHandle()
            if (showSeries) {
                MangaCover.Book(
                    data = download.manga.asMangaCover(),
                    modifier = Modifier.width(if (featured) 60.dp else 42.dp),
                    onClick = { screenModel.showManga(download.manga.id) },
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 4.dp)) {
                if (showSeries) {
                    Text(download.manga.title, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Text(download.chapter.name, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            QueueChapterMenu(download, screenModel)
        }
        if (active) {
            val progress by download.progressFlow.collectAsState(download.progress)
            val pages = download.pages
            if (pages.isNullOrEmpty()) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(8.dp))
            } else {
                Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(progress = { progress.coerceIn(0, 100) / 100f }, modifier = Modifier.fillMaxWidth())
                    Text(
                        stringResource(KMR.strings.gui_queue_pages, download.downloadedImages, pages.size),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
        if (failed) {
            TextButton(onClick = { screenModel.retry(download) }, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(MR.strings.action_retry), color = colors.error)
            }
        }
    }
}

@Composable
private fun QueueChapterMenu(download: Download, screenModel: DownloadQueueScreenModel) {
    var expanded by remember { mutableStateOf(false) }
    val actions = listOf(
        MR.strings.action_move_to_top to { screenModel.moveToEdge(download, wholeSeries = false, end = false) },
        MR.strings.action_move_to_top_all_for_series to { screenModel.moveToEdge(download, wholeSeries = true, end = false) },
        MR.strings.action_move_to_bottom to { screenModel.moveToEdge(download, wholeSeries = false, end = true) },
        MR.strings.action_move_to_bottom_all_for_series to { screenModel.moveToEdge(download, wholeSeries = true, end = true) },
        MR.strings.action_cancel to { screenModel.cancel(listOf(download)) },
        MR.strings.cancel_all_for_series to { screenModel.cancelSeries(download.manga.id) },
        MR.strings.action_show_manga to { screenModel.showManga(download.manga.id) },
    )
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(KMR.strings.gui_queue_chapter_actions))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            actions.forEach { (label, action) ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        expanded = false
                        action()
                    },
                )
            }
        }
    }
}
// KMK <--
