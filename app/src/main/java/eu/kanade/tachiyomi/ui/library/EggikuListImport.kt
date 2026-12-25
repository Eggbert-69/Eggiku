// KMK -->
package eu.kanade.tachiyomi.ui.library

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.data.Queue
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

private class ImportModel(initial: String, private val scope: CoroutineScope, private val context: Context, var job: ImportRun?) {
    var raw by mutableStateOf(initial)
    var draft by mutableStateOf<ListDraft?>(null)
    var busy by mutableStateOf(false)
    var invalid by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var step by mutableStateOf(0)
    var browsing by mutableStateOf<String?>(null)
    val matches = mutableStateMapOf<String, ListMatch?>()
    val suggestions = mutableStateMapOf<String, ListMatch>()
    val candidates = mutableStateMapOf<String, List<Manga>>()
    val coverage = mutableStateMapOf<String, Map<Pair<Long, String>, Int>>()
    val overrides = mutableStateMapOf<Pair<Int, Int>, Long>()
    var saved by mutableStateOf<Long?>(null)

    fun runTask(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        failed = false
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = false
            }
        }
    }

    fun restore(run: ImportRun) {
        val parsed = EggikuListFormat.parse(run.raw)
        draft = parsed
        step = run.total
        runTask {
            val restored = withContext(Dispatchers.IO) {
                run.checks.mapValues { (_, check) ->
                    (check.id ?: check.suggestedId)?.let { runCatching { EggikuLists.cached(it) }.getOrNull() }
                }
            }
            restored.forEach { (title, match) ->
                val check = run.checks.getValue(title)
                if (match != null && check.suggestedId != null && check.id == null) {
                    val lines = parsed.lines.filter { it.title == title }
                    if (EggikuListMatcher(title, lines).plausible(match.manga.title) &&
                        lines.all { line -> EggikuListFormat.options(line, match.chapters).all { it.second.isNotEmpty() } }
                    ) {
                        suggestions[title] = match
                    }
                }
                matches[title] = match.takeIf { check.id != null }
            }
            run.overrides.forEach { (key, id) ->
                val i = key.substringBefore(':').toInt()
                val j = key.substringAfter(':').toInt()
                if (matches[parsed.lines[i].title]?.chapters?.any { it.id == id } == true) overrides[i to j] = id
            }
        }
    }

    fun accept(titles: List<String>) {
        val state = job ?: return
        val checks = state.checks.toMutableMap()
        for (title in titles) {
            val match = suggestions[title] ?: continue
            val check = checks.getValue(title)
            val options = draft!!.lines.filter { it.title == title }.flatMap { EggikuListFormat.options(it, match.chapters) }
            val missing = options.count { it.second.isEmpty() }
            if (titles.size > 1 && (missing != 0 || check.confidence?.bulk != true)) continue
            suggestions.remove(title)
            matches[title] = match
            checks[title] = check.copy(
                id = match.manga.id,
                problem = if (missing == 0) null else ListProblem.AMBIGUOUS,
                missing = missing,
                suggestedId = null,
                confidence = null,
            )
        }
        val next = state.copy(checks = checks)
        job = next
        EggikuImports.put(context, next)
    }

    fun checkpoint(title: String) {
        val state = job ?: return
        val match = matches[title]
        val options = draft!!.lines.mapIndexedNotNull { index, line ->
            if (line.title != title) return@mapIndexedNotNull null
            EggikuListFormat.options(line, match?.chapters.orEmpty()).ifEmpty { listOf("" to emptyList()) }
                .mapIndexed { j, pair -> pair.second.isNotEmpty() || (index to j) in overrides }
        }.flatten()
        val missing = options.count { !it }
        val reason = when {
            match != null && missing > 0 && state.checks[title]?.problem == ListProblem.AMBIGUOUS -> ListProblem.AMBIGUOUS
            match == null -> ListProblem.SKIPPED
            missing == 0 -> null
            else -> ListProblem.MISSING
        }
        val check = SeriesCheck(match?.manga?.id, reason, options.size, missing, state.checks[title]?.scan)
        val next = state.copy(
            checks = state.checks + (title to check),
            overrides = overrides.mapKeys { it.key.first.toString() + ":" + it.key.second },
        )
        job = next
        EggikuImports.put(context, next)
    }

    fun change(title: String) {
        browsing = title
        if (title in candidates) return
        runTask {
            val result = withContext(Dispatchers.IO) {
                EggikuLists.search(title, EggikuLists.mangas.getFavorites(), draft!!.lines.filter { it.title == title })
            }
            candidates[title] = result.alternatives
            coverage[title] = result.coverage
        }
    }

    fun start(old: List<Queue>, background: ((ListDraft) -> Unit)? = null) {
        val parsed = runCatching { EggikuListFormat.parse(raw) }.getOrNull()
        invalid = parsed == null || (old.isNotEmpty() && parsed.lines.size != 1)
        if (invalid || parsed == null) return
        if (background != null) {
            background(parsed)
            return
        }
        draft = parsed
        matches.clear()
        candidates.clear()
        coverage.clear()
        overrides.clear()
        step = 0
        runTask {
            val library = withContext(Dispatchers.IO) { EggikuLists.mangas.getFavorites() }
            parsed.lines.groupBy { it.title }.forEach { (title, lines) ->
                step++
                val result = withContext(Dispatchers.IO) { EggikuLists.search(title, library, lines, old.firstOrNull()?.manga_id) }
                candidates[title] = result.alternatives
                coverage[title] = result.coverage
                matches[title] = result.selected
                if (old.firstOrNull()?.title == title && old.first().requested == parsed.lines.first().range) {
                    old.forEachIndexed { i, row ->
                        row.chapter_id?.takeIf { id -> matches[title]?.chapters?.any { it.id == id } == true }?.let { overrides[0 to i] = it }
                    }
                }
            }
        }
    }

    fun select(title: String, manga: Manga?, refresh: Boolean = false) = runTask {
        val match = manga?.let { withContext(Dispatchers.IO) { EggikuLists.resolve(it, refresh) } }
        suggestions.remove(title)
        matches[title] = match
        overrides.keys.toList().filter { draft?.lines?.get(it.first)?.title == title }.forEach { overrides.remove(it) }
        checkpoint(title)
        browsing = null
    }
}

internal class EggikuListImport(private val initial: String = "", private val listId: Long = 0, private val entry: Long = 0) : Screen() {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() = Render(null) {}

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun Render(run: ImportRun?, close: () -> Unit) {
        val nav = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val model = remember(run?.key) { ImportModel(initial, scope, context.applicationContext, run).also { if (run != null) it.draft = EggikuListFormat.parse(run.raw) } }
        LaunchedEffect(run?.key) { if (run != null) model.restore(run) }
        var showAll by remember { mutableStateOf(false) }
        var expanded by remember { mutableStateOf<String?>(null) }
        val lists by EggikuLists.lists.collectAsState(emptyList())
        val existing = lists.find { it.id == listId }
        val old by produceState<List<Queue>>(emptyList(), entry) {
            if (entry != 0L) value = EggikuLists.db.awaitList { readingQueries.queue(listId) }.filter { it.entryId == entry }
        }
        val draft = model.draft
        LaunchedEffect(model.saved) {
            model.saved?.let {
                if (run != null) {
                    Toast.makeText(context, context.stringResource(KMR.strings.hub_saved), Toast.LENGTH_SHORT).show()
                    close()
                } else if (entry == 0L) {
                    nav.replace(EggikuListScreen(it))
                } else {
                    nav.pop()
                }
            }
        }
        if (draft == null) {
            val prompt = stringResource(KMR.strings.eggiku_rl_prompt)
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            ModalBottomSheet(onDismissRequest = { nav.pop() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (entry == 0L) stringResource(KMR.strings.eggiku_rl_import_list) else stringResource(KMR.strings.eggiku_rl_edit), style = MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(model.raw, { model.raw = it }, Modifier.fillMaxWidth(), minLines = 4, maxLines = 10, placeholder = { Text(stringResource(KMR.strings.eggiku_rl_example)) }, isError = model.invalid)
                    if (model.invalid) Text(stringResource(KMR.strings.eggiku_rl_invalid), color = MaterialTheme.colorScheme.error)
                    Row {
                        TextButton(onClick = { model.raw = clipboard?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty() }) { Text(stringResource(KMR.strings.eggiku_rl_paste)) }
                        TextButton(onClick = {
                            clipboard?.setPrimaryClip(ClipData.newPlainText(null, prompt))
                            Toast.makeText(context, context.stringResource(KMR.strings.eggiku_rl_copied), Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(KMR.strings.eggiku_rl_copy)) }
                    }
                    Button(onClick = {
                        if (entry != 0L) {
                            model.start(old)
                        } else {
                            model.start(old) { parsed ->
                                EggikuImports.start(context, parsed, model.raw)
                                nav.pop()
                            }
                        }
                    }, enabled = entry == 0L || old.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text(stringResource(KMR.strings.eggiku_rl_find)) }
                }
            }
            return
        }
        Scaffold(topBar = { behavior ->
            AppBar(title = stringResource(KMR.strings.eggiku_rl_review), navigateUp = {
                if (run != null) {
                    close()
                } else if (model.busy) {
                    nav.pop()
                } else {
                    model.draft = null
                }
            }, scrollBehavior = behavior)
        }) { padding ->
            Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
                val titles = draft.lines.map { it.title }.distinct()
                val requested = remember(draft) { draft.lines.groupBy { it.title }.mapValues { (_, lines) -> lines.map { it.range }.filter { it.isNotEmpty() } } }
                Text(stringResource(KMR.strings.eggiku_rl_summary, titles.size, draft.lines.size))
                if (run != null) ShareMatchReport(run)
                if (model.busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(stringResource(KMR.strings.eggiku_rl_loading, model.step, titles.size))
                }
                if (model.failed) Text(stringResource(KMR.strings.eggiku_rl_failed), color = MaterialTheme.colorScheme.error)
                val choices = remember(draft, model.matches.toMap()) {
                    draft.lines.map { line ->
                        EggikuListFormat.options(line, model.matches[line.title]?.chapters.orEmpty())
                            .ifEmpty { listOf("" to emptyList()) }
                    }
                }
                val picks = draft.lines.mapIndexed { index, line ->
                    ListPick(
                        line,
                        model.matches[line.title]?.manga,
                        choices[index].mapIndexed { pos, (label, options) ->
                            label to (model.overrides[index to pos] ?: EggikuListFormat.pick(options, model.matches[line.title]?.chapters.orEmpty())?.id)
                        },
                    )
                }
                val missing = picks.sumOf { pick -> pick.issues.count { it.second == null } }
                if (missing > 0 && !model.busy) {
                    Text(stringResource(KMR.strings.eggiku_rl_unresolved, missing), color = MaterialTheme.colorScheme.error)
                    Text(stringResource(KMR.strings.eggiku_rl_unknown))
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                    val recommended = titles.filter { title ->
                        val candidate = model.suggestions[title]
                        candidate != null && run?.checks?.get(title)?.confidence?.bulk == true &&
                            draft.lines.filter { it.title == title }.all { line ->
                                EggikuListFormat.options(line, candidate.chapters).all { it.second.size == 1 }
                            }
                    }
                    if (recommended.isNotEmpty()) {
                        item {
                            Button(onClick = { model.accept(recommended) }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(KMR.strings.rl_accept_all, recommended.size))
                            }
                        }
                    }
                    val grouped = titles.groupBy { title ->
                        if (title in model.suggestions) return@groupBy ListProblem.RECOMMENDED
                        val unresolved = picks.any { it.line.title == title && it.issues.any { issue -> issue.second == null } }
                        if (unresolved) model.job?.checks?.get(title)?.problem ?: ListProblem.MISSING else null
                    }
                    grouped.entries.sortedBy {
                        when (it.key) {
                            ListProblem.RECOMMENDED -> 0
                            null -> 2
                            else -> 1
                        }
                    }.forEach { (reason, series) ->
                        item {
                            if (reason == null && run != null) {
                                TextButton(onClick = { showAll = !showAll }) {
                                    Text(stringResource(KMR.strings.hub_verified, series.size))
                                }
                            } else if (reason != null) {
                                Text(reason.label() + "  ·  " + series.size, style = MaterialTheme.typography.titleMedium, color = if (reason == ListProblem.RECOMMENDED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            }
                        }
                        if (reason == null && !showAll && run != null) return@forEach
                        series.forEach { title ->
                            val suggestion = model.suggestions[title]
                            val match = model.matches[title] ?: suggestion
                            item {
                                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                    Column(Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            if (match != null) MangaCover.Book(data = match.manga, modifier = Modifier.width(56.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(title, style = MaterialTheme.typography.titleMedium)
                                                if (match != null) {
                                                    Text(match.manga.title + " · " + EggikuLists.sourceName(match.manga))
                                                } else if (title in model.matches) {
                                                    Text(stringResource(KMR.strings.eggiku_rl_placeholder))
                                                    val ranges = requested[title].orEmpty()
                                                    if (ranges.isNotEmpty()) Text(stringResource(KMR.strings.eggiku_rl_requested, ranges.joinToString(", ")))
                                                }
                                                if (match?.manga?.favorite == true) Text(stringResource(KMR.strings.eggiku_rl_added))
                                                if (suggestion != null) {
                                                    val label = when (run?.checks?.get(title)?.confidence) {
                                                        MatchConfidence.AGREEMENT -> KMR.strings.rl_agree
                                                        MatchConfidence.SINGLE -> KMR.strings.rl_single
                                                        MatchConfidence.ADJACENT -> KMR.strings.rl_adjacent
                                                        MatchConfidence.DUPLICATES -> KMR.strings.rl_duplicates
                                                        MatchConfidence.CONFLICT -> KMR.strings.rl_conflict
                                                        else -> KMR.strings.rl_undated
                                                    }
                                                    Text(stringResource(label), color = MaterialTheme.colorScheme.primary)
                                                    Text(stringResource(KMR.strings.eggiku_rl_requested, requested[title].orEmpty().joinToString(", ")))
                                                }
                                            }
                                        }
                                        if (suggestion != null) {
                                            TextButton(onClick = {
                                                model.accept(listOf(title))
                                                expanded = title
                                            }, enabled = !model.busy) { Text(stringResource(KMR.strings.rl_accept)) }
                                        } else if (match != null && run != null) {
                                            TextButton(onClick = { expanded = if (expanded == title) null else title }) {
                                                Text(stringResource(if (expanded == title) KMR.strings.hub_hide_details else KMR.strings.hub_details) + " · " + stringResource(KMR.strings.eggiku_rl_requested, requested[title].orEmpty().joinToString(", ").ifEmpty { stringResource(KMR.strings.eggiku_rl_all) }))
                                            }
                                        }
                                        Row {
                                            TextButton(onClick = { model.change(title) }, enabled = !model.busy) { Text(stringResource(KMR.strings.eggiku_rl_change)) }
                                            if (match != null) {
                                                TextButton(onClick = { model.select(title, null) }, enabled = !model.busy) { Text(stringResource(KMR.strings.eggiku_rl_skip)) }
                                                if (suggestion == null) TextButton(onClick = { model.select(title, match.manga, true) }, enabled = !model.busy) { Text(stringResource(KMR.strings.eggiku_rl_retry)) }
                                            }
                                        }
                                    }
                                }
                            }
                            if (match != null && suggestion == null && (run == null || expanded == title || reason == ListProblem.AMBIGUOUS)) {
                                picks.forEachIndexed { i, pick ->
                                    if (pick.line.title == title) {
                                        item { Text(pick.line.range.ifBlank { stringResource(KMR.strings.eggiku_rl_all) }, style = MaterialTheme.typography.labelLarge) }
                                        itemsIndexed(pick.issues) { j, (label, id) ->
                                            if (run != null && expanded != title && id != null) return@itemsIndexed
                                            var show by remember { mutableStateOf(false) }
                                            val selected = match.chapters.find { it.id == id }
                                            Text(
                                                label + "  ·  " + (selected?.name ?: stringResource(KMR.strings.eggiku_rl_choose)),
                                                Modifier.fillMaxWidth().clickable(enabled = !model.busy) { show = true }.padding(vertical = 8.dp),
                                                color = if (selected == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (show) {
                                                AlertDialog(onDismissRequest = { show = false }, title = { Text(stringResource(KMR.strings.eggiku_rl_choose)) }, text = {
                                                    LazyColumn {
                                                        items((choices[i][j].second + match.chapters).distinctBy { it.id }) { ch ->
                                                            Text(
                                                                listOfNotNull(ch.name, ch.scanlator).joinToString(" · "),
                                                                Modifier.fillMaxWidth().clickable {
                                                                    model.overrides[i to j] = ch.id
                                                                    model.checkpoint(title)
                                                                    show = false
                                                                }.padding(vertical = 14.dp),
                                                            )
                                                        }
                                                    }
                                                }, confirmButton = { TextButton(onClick = { show = false }) { Text(stringResource(KMR.strings.eggiku_rl_cancel)) } })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Button(
                    enabled = !model.busy && titles.all { it in model.matches } && (entry == 0L || (existing != null && old.isNotEmpty())),
                    onClick = {
                        model.runTask {
                            model.saved = withContext(Dispatchers.IO + kotlinx.coroutines.NonCancellable) {
                                EggikuLists.save(draft.name, picks, existing, old).also {
                                    model.job?.let { state -> EggikuImports.confirmed(context, state, picks) }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (entry == 0L) stringResource(KMR.strings.eggiku_rl_create) else stringResource(KMR.strings.eggiku_rl_save)) }
            }
        }
        model.browsing?.let { title ->
            var query by remember(title) { mutableStateOf(title) }
            ModalBottomSheet(onDismissRequest = { model.browsing = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                Column(Modifier.padding(16.dp).imePadding()) {
                    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(KMR.strings.eggiku_rl_search_title)) })
                    Button(enabled = !model.busy && query.isNotBlank(), onClick = {
                        model.runTask {
                            val results = withContext(Dispatchers.IO) { EggikuLists.search(query, EggikuLists.mangas.getFavorites()) }
                            model.candidates[title] = results.alternatives
                        }
                    }) { Text(stringResource(KMR.strings.eggiku_rl_search)) }
                    if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (model.candidates[title].isNullOrEmpty()) Text(stringResource(KMR.strings.eggiku_rl_no_match))
                    val total = remember(title, draft) { draft.lines.filter { it.title == title }.flatMap { it.numbers }.distinctBy { it.toDouble() }.size }
                    LazyColumn {
                        items(model.candidates[title].orEmpty()) { item ->
                            Row(Modifier.fillMaxWidth().clickable(enabled = !model.busy) { model.select(title, item) }.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MangaCover.Book(data = if (item.favorite) item else item.thumbnailUrl, modifier = Modifier.width(48.dp))
                                Column {
                                    Text(item.title + " · " + EggikuLists.sourceName(item))
                                    val found = model.coverage[title]?.get(item.source to item.url)
                                    if (found != null && total > 0) {
                                        Text(
                                            stringResource(KMR.strings.eggiku_rl_coverage, found, total),
                                            color = if (found < total) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
// KMK <--
