// KMK -->
package eu.kanade.tachiyomi.ui.library

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import androidx.work.WorkQuery
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.data.watch.EggikuWatchDownloads
import eu.kanade.tachiyomi.data.watch.EggikuWatchPlayer
import eu.kanade.tachiyomi.extension.EggikuMissingExtensions
import eu.kanade.tachiyomi.util.system.EggikuSuperSaver
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.feature.migration.background.EggikuBackgroundMigration
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

internal val restoreDetail = MutableStateFlow("")
internal val chapterProgress = MutableStateFlow<Float?>(null)

@Composable
internal fun ListProblem.label() = stringResource(
    when (this) {
        ListProblem.COLLECTION -> KMR.strings.hub_collection
        ListProblem.EDITION -> KMR.strings.hub_edition
        ListProblem.MISSING -> KMR.strings.hub_missing
        ListProblem.AMBIGUOUS -> KMR.strings.hub_ambiguous
        ListProblem.SOURCE -> KMR.strings.hub_source
        ListProblem.TITLE -> KMR.strings.hub_name
        ListProblem.SKIPPED -> KMR.strings.hub_skipped
        ListProblem.RECOMMENDED -> KMR.strings.rl_recommended
    },
)

private data class ActivityRow(val title: String, val progress: Float? = null, val detail: String = "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EggikuTaskHub(restore: Float?, sync: Float?, update: Float?, indexing: Boolean) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { EggikuImports.load(context) } }
    val mode by EggikuWatchPlayer.mode.collectAsState()
    val pip by EggikuWatchPlayer.inPictureInPicture.collectAsState()
    if (mode == EggikuWatchPlayer.Mode.FULL || pip) return
    val work by remember(context) {
        context.workManager.getWorkInfosFlow(WorkQuery.fromStates(WorkInfo.State.RUNNING))
    }.collectAsState(emptyList())
    val migration by EggikuBackgroundMigration.report.collectAsState()
    val videos by EggikuWatchDownloads.states.collectAsState()
    val installs by EggikuMissingExtensions.active.collectAsState()
    val summary by EggikuMissingExtensions.summary.collectAsState()
    val detail by restoreDetail.collectAsState()
    val pages by chapterProgress.collectAsState()
    val runs by EggikuImports.runs.collectAsState()
    val panel by EggikuImports.panel.collectAsState()
    val notice by EggikuImports.notice.collectAsState()
    val active = runs.filterNot { it.muted }.sortedByDescending { it.running }
    val rows = mutableListOf<ActivityRow>()
    if (restore != null) rows += ActivityRow(stringResource(KMR.strings.hub_restore), restore, detail)
    if (sync != null) rows += ActivityRow(stringResource(KMR.strings.hub_sync), sync)
    if (update != null) rows += ActivityRow(stringResource(KMR.strings.hub_library), update)
    if (indexing) rows += ActivityRow(stringResource(KMR.strings.hub_index))
    if (installs > 0) rows += ActivityRow(stringResource(KMR.strings.hub_extensions), detail = installs.toString())
    if (migration.running) {
        val status = if (migration.paused) stringResource(KMR.strings.hub_paused) else migration.current
        rows += ActivityRow(
            stringResource(KMR.strings.hub_migration),
            migration.done.toFloat() / migration.total.coerceAtLeast(1),
            stringResource(KMR.strings.hub_count, migration.done, migration.total) + "  " + status,
        )
    }
    videos.values.filterIsInstance<EggikuWatchDownloads.State.Downloading>().forEach {
        rows += ActivityRow(stringResource(KMR.strings.hub_video), it.progress)
    }
    work.forEach { job ->
        val tags = job.tags.map { it.substringAfterLast('.').substringAfterLast('$') }
        val label = when {
            "EggikuImportWorker" in tags -> return@forEach
            // The server widget checking in isn't something to show
            job.tags.any { "EggikuMissionControl" in it } -> return@forEach
            "MigrationWorker" in tags && migration.running -> return@forEach
            "MigrationWorker" in tags -> KMR.strings.hub_migration
            "BackupRestoreJob" in tags -> if (restore != null) return@forEach else KMR.strings.hub_restore
            "LibraryUpdateJob" in tags -> if (update != null) return@forEach else KMR.strings.hub_library
            "SyncDataJob" in tags -> if (sync != null) return@forEach else KMR.strings.hub_sync
            "BackupCreateJob" in tags -> KMR.strings.hub_backup
            "DownloadJob" in tags -> KMR.strings.hub_chapter
            "MetadataUpdateJob" in tags -> KMR.strings.hub_metadata
            "DelayedTrackingUpdateJob" in tags -> KMR.strings.hub_tracking
            "AppUpdateJob" in tags || "AppUpdateDownloadJob" in tags -> KMR.strings.hub_update
            "EggikuExtensionInstallWorker" in tags -> KMR.strings.install_missing_extensions
            job.tags.any { it.contains("EggikuExtensionAutoUpdate") } -> KMR.strings.hub_extensions
            else -> KMR.strings.hub_other
        }
        val total = job.progress.getInt("total", 0)
        val done = job.progress.getInt("done", 0)
        val detail = if (total > 0) stringResource(KMR.strings.hub_count, done, total) + "  " + job.progress.getString("name").orEmpty() else ""
        rows += ActivityRow(
            stringResource(label),
            if ("DownloadJob" in tags) {
                pages
            } else if (total > 0) {
                done.toFloat() / total
            } else {
                null
            },
            detail,
        )
    }
    val report = !migration.running && !migration.cardDismissed && (migration.needsLook || migration.failed.isNotEmpty())
    val count = active.size + rows.size + listOf(report, summary != null).count { it }
    val prompt = runs.find { it.key == notice && it.ready }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(5500)
            EggikuImports.notice.compareAndSet(notice, null)
        }
    }
    if (panel == null) {
        if (count > 0) {
            val scan = active.firstOrNull()
            val progress = if (scan?.running == true) scan.fraction else rows.firstOrNull()?.progress
            ActivityBubble(count, progress, rows.isEmpty() && scan?.running != true)
        }
        if (prompt != null) {
            Box(Modifier.fillMaxWidth().safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.TopCenter) {
                Surface(onClick = { EggikuImports.panel.value = if (prompt.saved) "" else prompt.key }, shape = MaterialTheme.shapes.large, tonalElevation = 8.dp, shadowElevation = 4.dp) {
                    val found = prompt.checks.values.count { it.id != null }
                    Text(
                        if (prompt.saved) stringResource(KMR.strings.hub_created, prompt.name, found, prompt.total) else stringResource(KMR.strings.hub_ready, prompt.name),
                        Modifier.padding(16.dp),
                    )
                }
            }
        }
        return
    }
    LaunchedEffect(panel, runs.any { it.key == panel && it.saved }) {
        if (runs.any { it.key == panel && it.saved }) {
            android.widget.Toast.makeText(context, context.stringResource(KMR.strings.hub_saved), android.widget.Toast.LENGTH_SHORT).show()
            EggikuImports.panel.value = null
        }
    }
    val review = runs.find { it.key == panel && it.ready && !it.saved }
    val close = { EggikuImports.panel.value = null }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        if (review != null) {
            Box(Modifier.fillMaxHeight(0.9f)) {
                remember(review.key) { EggikuListImport() }.Render(review) { EggikuImports.panel.value = "" }
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item { Text(stringResource(KMR.strings.hub_title), style = MaterialTheme.typography.headlineSmall) }
                if (count == 0 && runs.isEmpty()) item { Text(stringResource(KMR.strings.hub_empty)) }
                items(rows) { row ->
                    Column {
                        Text(row.title, style = MaterialTheme.typography.titleMedium)
                        if (row.detail.isNotBlank()) Text(row.detail)
                        row.progress?.takeIf { it.isFinite() }?.let {
                            LinearProgressIndicator(progress = { it.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                summary?.let { message ->
                    item {
                        Text(message)
                        TextButton(onClick = { EggikuMissingExtensions.summary.value = null }) { Text(stringResource(KMR.strings.hub_done)) }
                    }
                }
                if (report) {
                    item {
                        Text(stringResource(KMR.strings.hub_migration), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(KMR.strings.hub_migration_summary, migration.held.size, migration.notFound.size, migration.failed.size))
                        TextButton(onClick = { EggikuBackgroundMigration.dismissCard() }) { Text(stringResource(KMR.strings.hub_later)) }
                    }
                }
                if (runs.any { !it.saved }) item { Text(stringResource(KMR.strings.hub_activity), style = MaterialTheme.typography.titleLarge) }
                items(runs.filterNot { it.saved }, key = { it.key }) { ImportActivity(it) }
                if (runs.any { it.saved }) item { Text(stringResource(KMR.strings.hub_history), style = MaterialTheme.typography.titleLarge) }
                items(runs.filter { it.saved }, key = { it.key }) { ImportActivity(it) }
                item { TextButton(onClick = close) { Text(stringResource(KMR.strings.hub_done)) } }
            }
        }
    }
}

@Composable
private fun ImportActivity(run: ImportRun) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(run.name, style = MaterialTheme.typography.titleMedium)
        if (!run.saved) {
            LinearProgressIndicator(progress = { run.fraction }, modifier = Modifier.fillMaxWidth())
            Text(stringResource(KMR.strings.eggiku_rl_loading, run.checks.size, run.total))
            when {
                run.failed -> Text(stringResource(KMR.strings.hub_failed))
                run.paused -> Text(stringResource(KMR.strings.hub_paused))
                run.running -> Text(run.current.ifBlank { stringResource(KMR.strings.hub_waiting) })
                else -> Text(stringResource(KMR.strings.hub_problems, run.problems))
            }
        }
        run.checks.values.mapNotNull { if (it.suggestedId != null) ListProblem.RECOMMENDED else it.problem }.groupingBy { it }.eachCount().forEach { (reason, number) ->
            Text(reason.label() + "  ·  " + number, color = if (reason == ListProblem.RECOMMENDED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }
        val guesses = run.checks.filterValues { it.guess }.keys
        if (guesses.isNotEmpty()) Text(stringResource(KMR.strings.hub_guesses, guesses.joinToString(", ")))
        val absent = run.checks.filterValues { it.id == null }.keys
        if (run.saved && absent.isNotEmpty()) Text(stringResource(KMR.strings.hub_absent, absent.joinToString(", ")))
        FlowRow {
            when {
                run.saved -> Unit
                run.running -> TextButton(onClick = { EggikuImports.pause(context, run.key) }) { Text(stringResource(KMR.strings.hub_pause)) }
                run.ready -> {
                    TextButton(onClick = { EggikuImports.panel.value = run.key }) { Text(stringResource(KMR.strings.hub_review)) }
                    if (!run.retryErrors().ready) {
                        TextButton(onClick = { EggikuImports.resume(context, run.retryErrors()) }) { Text(stringResource(KMR.strings.hub_retry)) }
                    }
                }
                else -> TextButton(onClick = { EggikuImports.resume(context, run) }) { Text(stringResource(KMR.strings.hub_resume)) }
            }
            if (run.ready) ShareMatchReport(run)
            if (!run.running && !run.muted) {
                TextButton(onClick = { EggikuImports.put(context, run.copy(muted = true)) }) { Text(stringResource(KMR.strings.hub_later)) }
            }
            TextButton(onClick = { confirm = true }) { Text(stringResource(KMR.strings.hub_discard)) }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            text = { Text(stringResource(KMR.strings.hub_confirm, run.name)) },
            confirmButton = { TextButton(onClick = { EggikuImports.discard(context, run.key) }) { Text(stringResource(KMR.strings.hub_discard)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(KMR.strings.eggiku_rl_cancel)) } },
        )
    }
}

@Composable
private fun ActivityBubble(count: Int, fraction: Float?, attention: Boolean) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("eggiku_bubble", 0) }
    val description = stringResource(KMR.strings.hub_active, count)
    val motion = LocalEggikuMotion.current
    val scope = rememberCoroutineScope()
    val still = motion.still || EggikuCoolEgg.enabled().get() || EggikuSuperSaver.isOn()
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(10.dp)) {
        val slot = if (maxWidth >= 600.dp) "wide" else "compact"
        val diameter = with(LocalDensity.current) { 56.dp.toPx() }
        val w = (constraints.maxWidth - diameter).coerceAtLeast(1f)
        val h = (constraints.maxHeight - diameter).coerceAtLeast(1f)
        var x by remember(slot) { mutableFloatStateOf(prefs.getFloat("x" + slot, 1f)) }
        var y by remember(slot) { mutableFloatStateOf(prefs.getFloat("y" + slot, 0.62f)) }
        val value = fraction?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        Surface(
            onClick = { EggikuImports.panel.value = "" },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = 6.dp,
            modifier = Modifier.absoluteOffset { IntOffset((x * w).roundToInt(), (y * h).roundToInt()) }
                .size(56.dp).semantics { contentDescription = description }.pointerInput(slot, w, h) {
                    detectDragGestures(
                        onDragEnd = {
                            // Glides to the nearest side instead of jumping there
                            val side = if (x < 0.5f) 0f else 1f
                            prefs.edit().putFloat("x" + slot, side).putFloat("y" + slot, y).apply()
                            if (still || motion.reduceMotion) {
                                x = side
                            } else {
                                scope.launch { animate(x, side, animationSpec = motion.spring()) { value, _ -> x = value.coerceIn(0f, 1f) } }
                            }
                        },
                    ) { change, delta ->
                        change.consume()
                        x = (x + delta.x / w).coerceIn(0f, 1f)
                        y = (y + delta.y / h).coerceIn(0f, 1f)
                    }
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (value != null || still || attention) {
                    CircularProgressIndicator(progress = { value ?: 1f }, modifier = Modifier.size(48.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
                } else {
                    CircularProgressIndicator(modifier = Modifier.size(48.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text(
                    when {
                        count > 1 -> count.toString()
                        attention -> "!"
                        value == null -> "•••"
                        else -> (value * 100).toInt().toString() + "%"
                    },
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
// KMK <--
