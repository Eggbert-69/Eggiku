package mihon.feature.migration.background

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.EggikuEggLoader
import eu.kanade.presentation.components.EggikuLoaderJob
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import mihon.domain.migration.usecases.EggikuMigrationUndo
import mihon.feature.migration.config.MigrationConfigScreen
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/** Eggiku: how the background migration is going, and the matches that need a look */
class EggikuBackgroundMigrationScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val report by EggikuBackgroundMigration.report.collectAsState()
        var busy by remember { mutableStateOf(false) }

        val ids = remember(report.held, report.notFound, report.failed) {
            (report.held.flatMap { listOf(it.oldId, it.newId) } + report.notFound + report.failed).distinct()
        }
        val mangas by produceState(emptyMap<Long, Manga>(), ids) {
            value = withIOContext {
                val getManga = Injekt.get<GetManga>()
                ids.mapNotNull { id -> getManga.await(id)?.let { id to it } }.toMap()
            }
        }
        val sourceManager = remember { Injekt.get<SourceManager>() }
        fun sourceName(manga: Manga?) = manga?.let { sourceManager.getOrStub(it.source).name } ?: ""

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.eggiku_bg_migration_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            if (report.startedAt == 0L) {
                EmptyScreen(stringRes = KMR.strings.eggiku_bg_migration_none, modifier = Modifier.padding(padding))
                return@Scaffold
            }
            LazyColumn(contentPadding = padding) {
                item {
                    StatusCard(
                        report = report,
                        busy = busy,
                        onStop = { EggikuBackgroundMigration.cancel(context) },
                        onUndo = {
                            busy = true
                            scope.launch {
                                val undone = EggikuMigrationUndo.undoLast()
                                EggikuBackgroundMigration.updateReport { it.copy(moved = emptyList()) }
                                context.toast(context.stringResource(KMR.strings.migration_undone, undone))
                                busy = false
                            }
                        },
                    )
                }

                item {
                    val notifyDone by remember { EggikuBackgroundMigration.doneNotificationPref() }.collectAsState()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { EggikuBackgroundMigration.doneNotificationPref().set(!notifyDone) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(KMR.strings.eggiku_bg_migration_done_notify))
                            Text(
                                text = stringResource(KMR.strings.eggiku_bg_migration_done_notify_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = notifyDone,
                            onCheckedChange = { EggikuBackgroundMigration.doneNotificationPref().set(it) },
                        )
                    }
                }

                if (report.held.isNotEmpty()) {
                    item { Header(stringResource(KMR.strings.eggiku_bg_migration_held, report.held.size)) }
                    item {
                        Hint(stringResource(KMR.strings.eggiku_bg_migration_held_hint))
                    }
                    items(report.held, key = { "held-${it.oldId}" }) { move ->
                        val old = mangas[move.oldId]
                        val new = mangas[move.newId]
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            MangaRow(old, sourceName(old)) { navigator.push(MangaScreen(move.oldId)) }
                            Text(
                                text = "↓",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(start = 18.dp),
                            )
                            MangaRow(new, sourceName(new)) { navigator.push(MangaScreen(move.newId)) }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(
                                    enabled = !busy && !report.running,
                                    onClick = { EggikuBackgroundMigration.skipHeld(move) },
                                ) { Text(stringResource(KMR.strings.eggiku_bg_migration_skip)) }
                                FilledTonalButton(
                                    enabled = !busy && !report.running,
                                    onClick = {
                                        busy = true
                                        scope.launch {
                                            val done = withIOContext { EggikuBackgroundMigration.confirmHeld(move) }
                                            busy = false
                                            if (!done) context.toast(KMR.strings.eggiku_migration_failed)
                                        }
                                    },
                                ) { Text(stringResource(KMR.strings.eggiku_bg_migration_confirm)) }
                            }
                        }
                    }
                }

                val missing = report.notFound + report.failed
                if (missing.isNotEmpty()) {
                    item { Header(stringResource(KMR.strings.eggiku_bg_migration_not_found, missing.size)) }
                    items(missing.distinct(), key = { "missing-$it" }) { id ->
                        val manga = mangas[id]
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            MangaRow(manga, sourceName(manga)) { navigator.push(MangaScreen(id)) }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                enabled = !report.running,
                                onClick = { EggikuBackgroundMigration.clearNotFound() },
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(KMR.strings.eggiku_bg_migration_clear)) }
                            FilledTonalButton(
                                enabled = !report.running,
                                onClick = { navigator.push(MigrationConfigScreen(missing.distinct())) },
                                modifier = Modifier.weight(1f),
                            ) { Text(stringResource(KMR.strings.eggiku_bg_migration_search_manually)) }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun StatusCard(report: EggikuBackgroundMigration.Report, busy: Boolean, onStop: () -> Unit, onUndo: () -> Unit) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (report.running) {
                    // The shared egg loader, wearing the migrate arrows
                    EggikuEggLoader(
                        job = EggikuLoaderJob.MIGRATE,
                        title = if (report.paused) {
                            stringResource(KMR.strings.eggiku_bg_migration_paused)
                        } else {
                            stringResource(KMR.strings.loader_migrating)
                        },
                        detail = stringResource(KMR.strings.loader_migrating_detail, report.done, report.total),
                        progress = if (report.total > 0) report.done.toFloat() / report.total else 0f,
                        eggSize = 64.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (report.current.isNotBlank()) {
                        Text(
                            text = report.current,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(KMR.strings.eggiku_bg_migration_keep_reading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(KMR.strings.eggiku_bg_migration_stop))
                    }
                } else {
                    Text(
                        text = stringResource(
                            if (report.cancelled) KMR.strings.eggiku_bg_migration_stopped else KMR.strings.eggiku_bg_migration_done,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(
                            KMR.strings.eggiku_bg_migration_summary,
                            report.moved.size,
                            report.held.size,
                            report.notFound.size + report.failed.size,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (report.moved.isNotEmpty()) {
                        OutlinedButton(enabled = !busy, onClick = onUndo, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(KMR.strings.eggiku_bg_migration_undo, report.moved.size))
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Header(text: String) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        )
    }

    @Composable
    private fun Hint(text: String) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }

    @Composable
    private fun MangaRow(manga: Manga?, source: String, onClick: () -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = manga != null, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (manga != null) MangaCover.Book(data = manga, modifier = Modifier.width(40.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = manga?.title ?: "…",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = source,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
// KMK <--
