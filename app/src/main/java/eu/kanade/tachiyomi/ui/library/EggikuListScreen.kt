// KMK -->
package eu.kanade.tachiyomi.ui.library

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.data.Queue
import tachiyomi.data.Reading_list
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

internal class EggikuListScreen(private val id: Long = 0) : Screen() {
    @Composable
    override fun Content() {
        val nav = LocalNavigator.currentOrThrow
        val lists by EggikuLists.lists.collectAsState(emptyList())
        val unlocked by EggikuCategoryLock.unlockedState.collectAsState()
        LaunchedEffect(unlocked) {
            if (unlocked > 0L && unlocked != Long.MAX_VALUE) {
                kotlinx.coroutines.delay((unlocked - System.currentTimeMillis()).coerceAtLeast(0L))
                EggikuCategoryLock.lockNow()
            }
        }
        val visible = lists.filter { list ->
            list.category_id?.let { EggikuCategoryLock.isLocked(it) && unlocked <= System.currentTimeMillis() } != true
        }
        val selected = visible.find { it.id == id }
        Scaffold(topBar = { behavior ->
            AppBar(title = selected?.name ?: stringResource(KMR.strings.eggiku_rl_title), navigateUp = nav::pop, scrollBehavior = behavior)
        }) { padding ->
            if (selected != null) {
                ReadingOrder(selected, padding, onDeleted = { nav.pop() })
            } else {
                val starters = listOf(stringResource(KMR.strings.eggiku_rl_secret) to "1-9", stringResource(KMR.strings.eggiku_rl_war) to "1-7", stringResource(KMR.strings.eggiku_rl_war_two) to "0-8")
                LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { Button(onClick = { nav.push(EggikuListImport()) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(KMR.strings.eggiku_rl_import_list)) } }
                    item { TextButton(onClick = { EggikuImports.panel.value = "" }) { Text(stringResource(KMR.strings.hub_title)) } }
                    items(visible, key = { it.id }) { list ->
                        Surface(onClick = { nav.push(EggikuListScreen(list.id)) }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                            Text(list.name, Modifier.padding(20.dp), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    item { Text(stringResource(KMR.strings.eggiku_rl_starter), style = MaterialTheme.typography.titleMedium) }
                    items(starters) { (name, range) ->
                        Surface(onClick = { nav.push(EggikuListImport("List: $name\n$name | $range")) }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                            Text("$name  ·  #$range", Modifier.padding(18.dp))
                        }
                    }
                }
            }
        }
    }
}

internal fun editListEntry(list: Reading_list, row: Queue): EggikuListImport {
    val range = row.requested.takeIf { it.isNotEmpty() }?.let { " | $it" }.orEmpty()
    return EggikuListImport("List: ${list.name}\n${row.title}$range", list.id, row.entryId)
}

@Composable
internal fun ReadingOrder(list: Reading_list, padding: PaddingValues, onDeleted: () -> Unit, onSeries: (() -> Unit)? = null) {
    val nav = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val rows by remember(list.id) { EggikuLists.queue(list.id) }.collectAsState(emptyList())
    val groups = remember(rows) { rows.groupBy { it.entryId }.values.toList() }
    val current = rows.firstOrNull { it.finished == 0L }
    // KMK -->
    val repair by EggikuLists.repair.collectAsState()
    LaunchedEffect(repair, rows) {
        val request = repair
        if (request != null && request.first == list.id) {
            rows.find { it.issueId == request.second }?.let { row ->
                if (EggikuLists.repair.compareAndSet(request, null)) nav.push(editListEntry(list, row))
            }
        }
    }
    // KMK <--
    var missing by remember(list.id) { mutableStateOf<Queue?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    fun open(row: Queue) {
        if (row.manga_id == null || row.chapter_id == null) {
            missing = row
        } else {
            context.startActivity(EggikuLists.intent(context, list.id, row))
        }
    }
    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(KMR.strings.eggiku_rl_order), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (onSeries != null && rows.any { it.manga_id != null }) TextButton(onClick = onSeries) { Text(stringResource(KMR.strings.eggiku_rl_series)) }
            TextButton(onClick = { settings = true }) { Text(stringResource(KMR.strings.eggiku_rl_ahead, list.ahead.toInt())) }
        }
        val count = rows.count { it.finished == 1L }
        val typicalPages = rows.filter { it.finished == 1L && it.chapter_id != null && it.progress > 0 }.map { it.progress + 1 }.average()
        if (typicalPages.isFinite()) {
            val pages = rows.filter { it.finished == 0L }.sumOf { (typicalPages - it.progress).coerceAtLeast(1.0) }
            eu.kanade.tachiyomi.ui.reader.eggiku.EggikuReadingSpeed.minutesLeft(pages.toInt())?.let {
                Text(stringResource(KMR.strings.eggiku_rl_approx, it))
            }
        }
        Text(stringResource(KMR.strings.eggiku_rl_progress, count, rows.size))
        LinearProgressIndicator(progress = { count.toFloat() / rows.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(groups, key = { _, group -> group.first().entryId }) { index, group ->
                val row = group.first()
                val active = row.entryId == current?.entryId
                var expanded by rememberSaveable(row.entryId) { mutableStateOf(false) }
                val cover by produceState<Manga?>(null, row.manga_id) {
                    row.manga_id?.let { value = EggikuLists.mangas.getMangaById(it) }
                }
                val done = group.count { it.finished == 1L }
                Surface(shape = MaterialTheme.shapes.large, color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            cover?.let { MangaCover.Book(data = it, modifier = Modifier.width(48.dp)) }
                            Column(Modifier.weight(1f)) {
                                Text(row.title, style = MaterialTheme.typography.titleMedium)
                                Text(row.requested.ifEmpty { stringResource(KMR.strings.eggiku_rl_all) })
                                if (group.any { it.chapter_id == null && it.finished == 0L }) Text(stringResource(KMR.strings.eggiku_rl_missing), color = MaterialTheme.colorScheme.error)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(stringResource(KMR.strings.eggiku_rl_part, done, group.size))
                                if (active) Text(stringResource(KMR.strings.eggiku_rl_current))
                                if (done == group.size) Text(stringResource(KMR.strings.eggiku_rl_done))
                            }
                        }
                        if (expanded) {
                            Row {
                                if (index > 0) TextButton(onClick = { scope.launch { EggikuLists.move(row, groups[index - 1].first()) } }) { Text(stringResource(KMR.strings.eggiku_rl_up)) }
                                if (index < groups.lastIndex) TextButton(onClick = { scope.launch { EggikuLists.move(row, groups[index + 1].first()) } }) { Text(stringResource(KMR.strings.eggiku_rl_down)) }
                            }
                            Row {
                                TextButton(onClick = { nav.push(editListEntry(list, row)) }) { Text(stringResource(KMR.strings.eggiku_rl_edit)) }
                                TextButton(onClick = { scope.launch { EggikuLists.db.await { readingQueries.dropEntry(row.entryId) } } }, enabled = groups.size > 1) { Text(stringResource(KMR.strings.eggiku_rl_remove)) }
                            }
                            Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                                group.forEach { issue ->
                                    TextButton(onClick = { open(issue) }) {
                                        Text(
                                            stringResource(KMR.strings.eggiku_rl_chapter, issue.label) + when {
                                                issue.chapter_id == null -> " · " + stringResource(KMR.strings.eggiku_rl_missing)
                                                issue.finished == 1L -> " · " + stringResource(KMR.strings.eggiku_rl_done)
                                                else -> ""
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Column {
                    TextButton(enabled = !downloading, onClick = {
                        downloading = true
                        scope.launch {
                            try {
                                val total = withContext(Dispatchers.IO) { EggikuLists.download(rows, false) }
                                Toast.makeText(context, context.stringResource(KMR.strings.eggiku_rl_queued, total), Toast.LENGTH_SHORT).show()
                            } finally {
                                downloading = false
                            }
                        }
                    }) { Text(stringResource(KMR.strings.eggiku_rl_download)) }
                    TextButton(onClick = { deleting = true }) { Text(stringResource(KMR.strings.eggiku_rl_delete), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        Button(enabled = rows.isNotEmpty(), onClick = { if (current == null) resetting = true else open(current) }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(if (current == null) stringResource(KMR.strings.eggiku_rl_restart) else stringResource(KMR.strings.eggiku_rl_continue_list) + " · " + stringResource(KMR.strings.eggiku_rl_issue, current.title, current.label))
        }
    }
    if (settings) {
        var ahead by remember { mutableStateOf(list.ahead.toString()) }
        AlertDialog(onDismissRequest = { settings = false }, title = { Text(stringResource(KMR.strings.eggiku_rl_ahead_info)) }, text = {
            Column {
                OutlinedTextField(ahead, { if (it.length <= 2 && it.all(Char::isDigit)) ahead = it }, singleLine = true)
                Text(stringResource(KMR.strings.eggiku_rl_note))
            }
        }, confirmButton = {
            TextButton(onClick = {
                scope.launch { EggikuLists.db.await { readingQueries.setAhead(ahead.toLongOrNull() ?: 0L, list.id) } }
                settings = false
            }) { Text(stringResource(KMR.strings.eggiku_rl_save)) }
        })
    }
    if (deleting || resetting) {
        AlertDialog(onDismissRequest = {
            deleting = false
            resetting = false
        }, text = { Text(if (deleting) stringResource(KMR.strings.eggiku_rl_confirm) else stringResource(KMR.strings.eggiku_rl_reset)) }, confirmButton = {
            TextButton(onClick = {
                val delete = deleting
                scope.launch {
                    EggikuLists.db.await { if (delete) readingQueries.dropList(list.id) else readingQueries.resetList(list.id) }
                    if (delete) onDeleted()
                }
                deleting = false
                resetting = false
            }) { Text(if (deleting) stringResource(KMR.strings.eggiku_rl_delete) else stringResource(KMR.strings.eggiku_rl_restart)) }
        }, dismissButton = {
            TextButton(onClick = {
                deleting = false
                resetting = false
            }) { Text(stringResource(KMR.strings.eggiku_rl_cancel)) }
        })
    }
    missing?.let { row ->
        AlertDialog(onDismissRequest = { missing = null }, title = { Text(stringResource(KMR.strings.eggiku_rl_missing)) }, text = { Text(stringResource(KMR.strings.eggiku_rl_skip_note)) }, confirmButton = {
            TextButton(onClick = {
                missing = null
                nav.push(editListEntry(list, row))
            }) { Text(stringResource(KMR.strings.eggiku_rl_repair)) }
        }, dismissButton = {
            TextButton(onClick = {
                scope.launch { EggikuLists.db.await { readingQueries.skipIssue(row.issueId) } }
                missing = null
            }) { Text(stringResource(KMR.strings.eggiku_rl_skip)) }
        })
    }
}
// KMK <--
