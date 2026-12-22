// KMK -->
package eu.kanade.tachiyomi.ui.library

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.util.system.EggikuSuperSaver
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.kmk.KMR
import java.util.UUID

@Serializable
internal data class SeriesCheck(
    val id: Long?,
    val problem: ListProblem?,
    val issues: Int,
    val missing: Int,
    val scan: SearchEvidence? = null,
    val suggestedId: Long? = null,
    val confidence: MatchConfidence? = null,
    val guess: Boolean = false,
)

@Serializable
internal data class ImportRun(
    val key: String,
    val raw: String,
    val name: String,
    val total: Int,
    val worker: String = "",
    val checks: Map<String, SeriesCheck> = emptyMap(),
    val current: String = "",
    val paused: Boolean = false,
    val failed: Boolean = false,
    val muted: Boolean = false,
    val overrides: Map<String, Long> = emptyMap(),
    val saved: Boolean = false,
) {
    val ready get() = checks.size == total
    val running get() = !ready && !paused && !failed
    val problems get() = checks.values.count { it.problem != null }
    val fraction get() = checks.size.toFloat() / total

    fun retryErrors() = copy(checks = checks.filterValues { it.problem == null || it.problem == ListProblem.SKIPPED })
}

// Only identifiers and the original order are checkpointed. WorkManager input is limited to 10 KB.
internal object EggikuImports {
    val runs = MutableStateFlow<List<ImportRun>>(emptyList())
    val panel = MutableStateFlow<String?>(null)
    val notice = MutableStateFlow<String?>(null)
    private var loaded = false
    private fun data(context: Context) = context.getSharedPreferences("eggiku_imports", Context.MODE_PRIVATE)

    @Synchronized
    fun load(context: Context) {
        if (loaded) return
        runs.value = data(context).all.filterKeys { it.startsWith("run-") }.values.mapNotNull {
            runCatching { Json.decodeFromString<ImportRun>(it as String) }.getOrNull()
        }.sortedByDescending { it.key }
        loaded = true
    }

    @Synchronized
    fun put(context: Context, run: ImportRun, from: String? = null): Boolean {
        load(context)
        val old = runs.value.find { it.key == run.key }
        if (from != null && (old?.worker != from || !old.running)) return false
        val next = listOf(run) + runs.value.filterNot { it.key == run.key }
        val expire = next.filter { it.saved }.drop(10)
        val edit = data(context).edit().putString(run.key, Json.encodeToString(run))
        expire.forEach { edit.remove(it.key) }
        edit.apply()
        runs.value = next - expire.toSet()
        return true
    }

    fun start(context: Context, draft: ListDraft, text: String) {
        val key = "run-" + System.currentTimeMillis() + "-" + UUID.randomUUID()
        resume(context, ImportRun(key, text, draft.name, draft.lines.distinctBy { it.title }.size))
    }

    @Synchronized
    fun resume(context: Context, run: ImportRun) {
        val request = OneTimeWorkRequestBuilder<EggikuImportWorker>()
            .setInputData(workDataOf("key" to run.key))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        put(context, run.copy(worker = request.id.toString(), paused = false, failed = false, muted = false, current = ""))
        context.workManager.enqueueUniqueWork(run.key, ExistingWorkPolicy.REPLACE, request)
    }

    @Synchronized
    fun pause(context: Context, key: String) {
        val run = runs.value.find { it.key == key && it.running } ?: return
        put(context, run.copy(paused = true, current = ""))
        context.workManager.cancelUniqueWork(key)
    }

    @Synchronized
    fun discard(context: Context, key: String) {
        runs.value = runs.value.filterNot { it.key == key }
        data(context).edit().remove(key).apply()
        context.workManager.cancelUniqueWork(key)
    }

    fun preferred(context: Context, title: String) = data(context).getLong("pick-" + title, -1L).takeIf { it > 0 }

    /** Turns a finished scan into a list with nothing to press. If that fails it waits for review instead. */
    internal suspend fun create(context: Context, run: ImportRun, draft: ListDraft) {
        try {
            val matches = run.checks.mapValues { (_, check) -> check.id?.let { EggikuLists.cached(it) } }
            if (matches.values.all { it == null }) return
            val picks = draft.lines.mapIndexed { i, line ->
                val match = matches[line.title]
                val chapters = match?.chapters.orEmpty()
                val issues = EggikuListFormat.options(line, chapters).ifEmpty { listOf("" to emptyList()) }
                ListPick(
                    line,
                    match?.manga,
                    issues.mapIndexed { j, (label, options) ->
                        val chosen = run.overrides["$i:$j"]?.takeIf { id -> chapters.any { it.id == id } }
                        label to (chosen ?: EggikuListFormat.pick(options, chapters)?.id)
                    },
                )
            }
            withContext(NonCancellable) {
                EggikuLists.save(draft.name, picks, null, emptyList())
                put(context, run.copy(saved = true, muted = true, current = ""))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Couldn't create the reading list" }
        }
    }

    fun confirmed(context: Context, run: ImportRun, picks: List<ListPick>) {
        val editor = data(context).edit()
        picks.forEach { pick -> pick.manga?.let { editor.putLong("pick-" + pick.line.title, it.id) } }
        editor.apply()
        put(context, run.copy(saved = true, muted = true, current = ""))
    }
}

class EggikuImportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val key get() = inputData.getString("key")
    private val run get() = EggikuImports.runs.value.find { it.key == key && it.worker == id.toString() && it.running }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val state = run
        val notification = applicationContext.notificationBuilder(Notifications.CHANNEL_LIBRARY_PROGRESS) {
            setSmallIcon(R.drawable.ic_komikku)
            setContentTitle(applicationContext.stringResource(KMR.strings.eggiku_rl_import_list))
            if (state != null) {
                setProgress(state.total, state.checks.size, false)
                setContentText(applicationContext.stringResource(KMR.strings.eggiku_rl_loading, state.checks.size, state.total))
            }
            setOngoing(true)
            setOnlyAlertOnce(true)
        }.build()
        return ForegroundInfo(id.hashCode(), notification, if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0)
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val context = applicationContext
        EggikuImports.load(context)
        val initial = run ?: return@withContext Result.success()
        try {
            if (EggikuSuperSaver.isOn()) return@withContext Result.retry()
            setForegroundSafely()
            val draft = EggikuListFormat.parse(initial.raw)
            val library = EggikuLists.mangas.getFavorites()
            // A source that didn't answer gets one more try at the end
            val series = draft.lines.groupBy { it.title }.toList()
            val later = mutableSetOf<String>()
            for ((title, lines) in series.asSequence() + series.asSequence().filter { it.first in later }) {
                currentCoroutineContext().ensureActive()
                val state = run ?: break
                if (title in state.checks) continue
                if (EggikuSuperSaver.isOn() || EggikuCoolEgg.current(context) == EggikuCoolEgg.Heat.HOT) {
                    EggikuImports.put(context, state.copy(current = ""), state.worker)
                    return@withContext Result.retry()
                }
                if (!EggikuImports.put(context, state.copy(current = title), state.worker)) break
                val check = try {
                    val found = EggikuLists.search(title, library, lines, EggikuImports.preferred(context, title))
                    val match = found.selected
                    val options = lines.flatMap { EggikuListFormat.options(it, match?.chapters.orEmpty()).ifEmpty { listOf("" to emptyList()) } }
                    SeriesCheck(match?.manga?.id, found.problem, options.size, options.count { it.second.isEmpty() }, found.scan, found.suggestion?.manga?.id, found.confidence, found.guess)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    val count = lines.sumOf { it.numbers.size.coerceAtLeast(1) }
                    SeriesCheck(null, ListProblem.SOURCE, count, count)
                }
                if (check.problem == ListProblem.SOURCE && later.add(title)) {
                    if (!EggikuImports.put(context, state.copy(current = ""), state.worker)) break
                    continue
                }
                val next = state.copy(checks = state.checks + (title to check), current = "")
                if (!EggikuImports.put(context, next, state.worker)) break
                if (next.ready) {
                    EggikuImports.create(context, next, draft)
                    EggikuImports.notice.value = next.key
                } else {
                    runCatching { setForeground(getForegroundInfo()) }
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            run?.let { EggikuImports.put(context, it.copy(failed = true, current = ""), it.worker) }
            Result.failure()
        }
    }
}
// KMK <--
