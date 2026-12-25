// KMK -->
package eu.kanade.tachiyomi.ui.library

import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.util.storage.getUriCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.i18n.stringResource
import java.io.File

// Only these fields may leave the app. Never serialize a Manga, request, exception or ImportRun.
@Serializable
internal data class IssueEvidence(
    val chapters: Int,
    val covered: Int,
    val missingSample: List<String>,
    val duplicateSample: List<String>,
    val excludedSample: List<String>,
)

@Serializable
internal data class CandidateEvidence(
    val title: String,
    val source: String,
    val comparison: String,
    val selected: Boolean,
    val issues: IssueEvidence?,
)

@Serializable
internal data class SearchEvidence(
    val query: String,
    val sourcesTried: Int,
    val failedSearches: Int,
    val failedSourceSample: List<String>,
    val emptySearches: Int,
    val candidates: List<CandidateEvidence>,
    val scanProblem: ListProblem?,
)

@Serializable
private data class SeriesReport(
    val requested: String,
    val ranges: List<String>,
    val issueCount: Int?,
    val unresolved: Int?,
    val problem: ListProblem?,
    val scan: SearchEvidence?,
)

@Serializable
private data class MatchReport(val exportBuild: String, val series: List<SeriesReport>)

private val link = Regex("""(?i)(?:[a-z][a-z0-9+.-]*://|www\.|\S+@|\S*[?&]\w+=)\S+""")

internal fun reportLabel(value: String) = link.replace(value, "…").take(120)

internal fun ImportRun.matchReport(build: String): String {
    val entries = EggikuListFormat.parse(raw).lines.groupBy { it.title }.map { (title, lines) ->
        val check = checks[title]
        SeriesReport(reportLabel(title), lines.map { it.range }, check?.issues, check?.missing, check?.problem, check?.scan)
    }
    return Json { prettyPrint = true }.encodeToString(MatchReport(build, entries))
}

@Composable
internal fun ShareMatchReport(run: ImportRun) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val title = stringResource(KMR.strings.rl_share_report)
    TextButton(enabled = !busy, onClick = { confirm = true }) { Text(title) }
    if (!confirm) return
    AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(title) },
        text = {
            val older = run.checks.values.any { it.scan == null }
            Text(stringResource(KMR.strings.rl_report_info) + if (older) "\n\n" + stringResource(KMR.strings.rl_report_older) else "")
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(KMR.strings.eggiku_rl_cancel)) } },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                busy = true
                scope.launch {
                    try {
                        val uri = withContext(Dispatchers.IO) {
                            val folder = File(context.cacheDir, "reading-reports").apply { mkdirs() }
                            folder.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86400000L }?.forEach { it.delete() }
                            val file = File.createTempFile("Eggiku-matches-", ".txt", folder)
                            file.writeText(run.matchReport(BuildConfig.COMMIT_SHA))
                            file.getUriCompat(context)
                        }
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            clipData = ClipData.newRawUri(title, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(send, title))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        Toast.makeText(context, context.stringResource(KMR.strings.rl_report_failed), Toast.LENGTH_LONG).show()
                    } finally {
                        busy = false
                    }
                }
            }) { Text(title) }
        },
    )
}
// KMK <--
