package mihon.feature.migration.background

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.main.EggikuOpen
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.workManager
import exh.log.xLogE
import exh.util.ThrottleManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import mihon.domain.migration.usecases.EggikuMigrationMemory
import mihon.domain.migration.usecases.EggikuMigrationSmarts
import mihon.domain.migration.usecases.EggikuMigrationUndo
import mihon.domain.migration.usecases.MigrateMangaUseCase
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.feature.migration.list.EggikuMigrationFinder
import mihon.feature.migration.list.EggikuMigrationRanking
import mihon.feature.migration.list.MigrationListScreenModel.ChapterInfo
import mihon.feature.migration.list.search.EggikuMatchLevels
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/**
 * Eggiku: mass migrations that keep running after you leave the screen, so you can read meanwhile.
 * Matches that might be the wrong series aren't moved; they wait in the summary for a tap.
 */
object EggikuBackgroundMigration {

    @Serializable
    data class Request(
        val mangaIds: List<Long>,
        val extraSearchQuery: String? = null,
        /** Matches already found on the migration screen: old id to new id */
        val picked: Map<Long, Long> = emptyMap(),
        /** Unsure matches you already confirmed there, so they aren't held again */
        val confirmed: List<Long> = emptyList(),
        /** When it began; 0 = not yet. A run Android stopped partway picks up again under the same start */
        val startedAt: Long = 0L,
    )

    @Serializable
    data class Move(val oldId: Long, val newId: Long)

    @Serializable
    data class Report(
        val startedAt: Long = 0L,
        val finishedAt: Long = 0L,
        val total: Int = 0,
        val done: Int = 0,
        val current: String = "",
        val paused: Boolean = false,
        val cancelled: Boolean = false,
        val moved: List<Move> = emptyList(),
        val held: List<Move> = emptyList(),
        val notFound: List<Long> = emptyList(),
        val failed: List<Long> = emptyList(),
        /** You closed the status card on the errors screen for this run */
        val cardDismissed: Boolean = false,
    ) {
        val running: Boolean get() = startedAt > 0 && finishedAt == 0L
        val needsLook: Boolean get() = held.isNotEmpty() || notFound.isNotEmpty()
    }

    private const val WORK_NAME = "eggiku_background_migration"
    const val ID_PROGRESS = -1930
    const val ID_DONE = -1931

    private val json = Json { ignoreUnknownKeys = true }
    private val requestsSerializer = ListSerializer(Request.serializer())
    private val preferenceStore: PreferenceStore by lazy { Injekt.get() }
    private fun queuePref() = preferenceStore.getString("eggiku_bg_migration_queue", "[]")
    private fun reportPref() = preferenceStore.getString("eggiku_bg_migration_report", "")

    private val _report = MutableStateFlow(loadReport())
    val report: StateFlow<Report> = _report.asStateFlow()

    private fun loadReport(): Report {
        val saved = try {
            reportPref().get().takeIf { it.isNotBlank() }?.let { json.decodeFromString(Report.serializer(), it) } ?: Report()
        } catch (_: Exception) {
            Report()
        }
        // A run that was still going when the app was closed didn't finish
        return if (saved.running) saved.copy(finishedAt = System.currentTimeMillis(), cancelled = true, paused = false) else saved
    }

    @Synchronized
    internal fun setReport(report: Report) {
        _report.value = report
        reportPref().set(json.encodeToString(Report.serializer(), report))
    }

    @Synchronized
    internal fun updateReport(block: (Report) -> Report) = setReport(block(_report.value))

    /** Queues the series and starts (or lines up behind) the background run */
    fun start(context: Context, request: Request) {
        if (request.mangaIds.isEmpty()) return
        synchronized(this) {
            val queue = loadQueue() + request
            queuePref().set(json.encodeToString(requestsSerializer, queue))
        }
        val work = OneTimeWorkRequestBuilder<MigrationWorker>().addTag(WORK_NAME).build()
        context.workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, work)
    }

    fun cancel(context: Context) {
        context.workManager.cancelUniqueWork(WORK_NAME)
        synchronized(this) { queuePref().set("[]") }
    }

    private fun loadQueue(): List<Request> = try {
        json.decodeFromString(requestsSerializer, queuePref().get())
    } catch (_: Exception) {
        emptyList()
    }

    /** The run to work on now. It stays in the queue until [finishRequest], so being stopped partway doesn't lose the rest. */
    @Synchronized
    internal fun currentRequest(): Request? {
        val queue = loadQueue()
        val first = queue.firstOrNull() ?: return null
        if (first.startedAt != 0L) return first
        val begun = first.copy(startedAt = System.currentTimeMillis())
        queuePref().set(json.encodeToString(requestsSerializer, listOf(begun) + queue.drop(1)))
        return begun
    }

    @Synchronized
    internal fun finishRequest(request: Request) {
        queuePref().set(json.encodeToString(requestsSerializer, loadQueue().filterNot { it.startedAt == request.startedAt }))
    }

    /** Moves a held match after you've checked it; it joins the same undo batch as the run */
    suspend fun confirmHeld(pair: Move): Boolean {
        val getManga = Injekt.get<GetManga>()
        val current = getManga.await(pair.oldId) ?: return false
        val target = getManga.await(pair.newId) ?: return false
        val batch = _report.value.startedAt
        EggikuMigrationUndo.currentBatch = batch
        val done = try {
            Injekt.get<MigrateMangaUseCase>()(current = current, target = target, replace = true)
        } finally {
            EggikuMigrationUndo.currentBatch = 0L
        }
        if (!done) return false
        EggikuMigrationMemory.picked(target.source)
        updateReport { it.copy(held = it.held - pair, moved = it.moved + pair) }
        return true
    }

    fun skipHeld(pair: Move) {
        // KMK -->
        // Skipping turns the match down, so a later run won't suggest it again
        launchIO {
            val target = Injekt.get<GetManga>().await(pair.newId)
            if (target != null) EggikuMigrationMemory.reject(pair.oldId, target.source, target.url)
        }
        // KMK <--
        updateReport { it.copy(held = it.held - pair, notFound = it.notFound + pair.oldId) }
    }

    fun clearNotFound() = updateReport { it.copy(notFound = emptyList()) }

    fun dismissCard() = updateReport { it.copy(cardDismissed = true) }

    /** "Background migration done" notification; the progress one has to stay while it runs (Android rule) */
    fun doneNotificationPref() = preferenceStore.getBoolean("eggiku_bg_migration_done_notify", true)

    class MigrationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

        private val sourcePreferences: SourcePreferences = Injekt.get()
        private val sourceManager: SourceManager = Injekt.get()
        private val getManga: GetManga = Injekt.get()
        private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get()
        private val networkToLocalManga: NetworkToLocalManga = Injekt.get()
        private val updateMangaFromRemote: UpdateMangaFromRemote = Injekt.get()
        private val migrateManga: MigrateMangaUseCase = Injekt.get()
        private val throttleManager = ThrottleManager()

        override suspend fun doWork(): Result {
            setForegroundSafely()
            try {
                while (true) {
                    val request = currentRequest() ?: break
                    run(request)
                    finishRequest(request)
                }
            } catch (e: CancellationException) {
                withContext(NonCancellable) {
                    // Stopped by you: drop the rest. Stopped by Android: it starts this again later and carries on
                    val byAndroid = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        stopReason != WorkInfo.STOP_REASON_CANCELLED_BY_APP && stopReason != WorkInfo.STOP_REASON_NOT_STOPPED
                    if (byAndroid) return@withContext
                    synchronized(EggikuBackgroundMigration) { queuePref().set("[]") }
                    updateReport { it.copy(cancelled = true, finishedAt = System.currentTimeMillis(), paused = false) }
                    showDone()
                }
                throw e
            } finally {
                EggikuMigrationUndo.currentBatch = 0L
                applicationContext.cancelNotification(ID_PROGRESS)
            }
            return Result.success()
        }

        override suspend fun getForegroundInfo(): ForegroundInfo = ForegroundInfo(
            ID_PROGRESS,
            progressNotification(_report.value).build(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )

        private suspend fun run(request: Request) {
            val startedAt = request.startedAt
            val before = _report.value.takeIf { it.startedAt == startedAt }
            // Carrying on: what's settled stays settled, what failed gets another go
            val settled = before?.let { r -> r.moved.map { it.oldId } + r.held.map { it.oldId } + r.notFound }.orEmpty().toSet()
            val left = request.mangaIds.filterNot { it in settled }
            setReport(
                before?.copy(finishedAt = 0L, cancelled = false, paused = false, failed = emptyList(), done = request.mangaIds.size - left.size)
                    ?: Report(startedAt = startedAt, total = request.mangaIds.size),
            )
            // One batch, so "Undo last migration" brings the whole run back
            EggikuMigrationUndo.currentBatch = startedAt
            EggikuMigrationSmarts.offsetsApplied.set(0)
            throttleManager.resetThrottle()
            // One finder for the run: its search cache and slow-source tracking carry across series
            val finder = EggikuMigrationFinder(request.extraSearchQuery)
            val sources = sourcePreferences.migrationSources().get().mapNotNull { sourceManager.get(it) }
            val byChapters = sourcePreferences.migrationPrioritizeByChapters().get()
            val deep = sourcePreferences.migrationDeepSearchMode().get()
            // Searching runs a few series at once; the moves themselves go one at a time
            val seriesLimit = Semaphore(EggikuMigrationFinder.SERIES_AT_ONCE)
            val moveLock = Mutex()

            suspend fun one(id: Long) {
                val current = getManga.await(id)
                // Gone, or already moved somewhere else since it was queued
                if (current == null || !current.favorite) return
                updateReport { it.copy(current = current.title) }
                notifyProgress()
                try {
                    val pickedTarget = request.picked[id]?.let { getManga.await(it) }
                    val found = if (pickedTarget == null) {
                        finder.find(current, sources, byChapters, deep, throttleManager::throttle)
                    } else {
                        null
                    }
                    val target = pickedTarget ?: found?.target?.let { getManga.await(it.id) ?: it }
                    val pair = target?.let { Move(current.id, it.id) }
                    // Only sure matches move on their own, including ones carried over from the screen
                    val sure = if (pickedTarget != null) {
                        val chapters = getChaptersByMangaId.await(pickedTarget.id)
                        val info = ChapterInfo(
                            latestChapter = chapters.maxOfOrNull { it.chapterNumber },
                            chapterCount = chapters.size,
                        )
                        EggikuMigrationRanking.rank(current, listOf(pickedTarget to info))
                            .firstOrNull()?.third?.confidence?.let { it >= EggikuMatchLevels.SURE } == true
                    } else {
                        found?.sure == true
                    }
                    when {
                        target == null || pair == null -> updateReport { it.copy(notFound = it.notFound + id) }
                        id !in request.confirmed && !sure -> updateReport { it.copy(held = it.held + pair) }
                        else -> {
                            if (target.thumbnailUrl == null) {
                                try {
                                    updateMangaFromRemote(target, fetchDetails = true, manualFetch = true)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                }
                            }
                            val done = moveLock.withLock {
                                migrateManga(
                                    current = current,
                                    target = target,
                                    replace = true,
                                    throttleFunc = throttleManager::throttle,
                                )
                            }
                            updateReport { if (done) it.copy(moved = it.moved + pair) else it.copy(failed = it.failed + id) }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    xLogE("Eggiku: background migration failed for ${current.title}", e)
                    updateReport { it.copy(failed = it.failed + id) }
                }
            }

            coroutineScope {
                left.forEach { id ->
                    currentCoroutineContext().ensureActive()
                    waitWhileHot()
                    seriesLimit.acquire()
                    launch {
                        try {
                            one(id)
                        } finally {
                            updateReport { it.copy(done = it.done + 1) }
                            notifyProgress()
                            seriesLimit.release()
                        }
                    }
                }
            }
            updateReport { it.copy(finishedAt = System.currentTimeMillis(), current = "", paused = false) }
            EggikuMigrationUndo.currentBatch = 0L
            showDone()
        }

        /** Cool egg mode: wait for the phone to cool down before searching more */
        private suspend fun waitWhileHot() {
            while (EggikuCoolEgg.current(applicationContext) == EggikuCoolEgg.Heat.HOT) {
                if (!_report.value.paused) {
                    updateReport { it.copy(paused = true) }
                    notifyProgress()
                }
                delay(30_000)
            }
            if (_report.value.paused) updateReport { it.copy(paused = false) }
        }

        private fun progressNotification(report: Report): NotificationCompat.Builder {
            val context = applicationContext
            return context.notificationBuilder(Notifications.CHANNEL_COMMON) {
                setSmallIcon(R.drawable.ic_komikku)
                setContentTitle(
                    if (report.paused) {
                        context.stringResource(KMR.strings.eggiku_bg_migration_paused)
                    } else {
                        context.stringResource(KMR.strings.eggiku_bg_migration_progress, report.done, report.total)
                    },
                )
                if (report.current.isNotBlank()) setContentText(report.current)
                setProgress(report.total, report.done, report.total == 0)
                setOngoing(true)
                setOnlyAlertOnce(true)
                setContentIntent(EggikuOpen.pendingIntent(context, ID_PROGRESS, EggikuOpen.BG_MIGRATION))
                addAction(
                    R.drawable.ic_close_24dp,
                    context.stringResource(KMR.strings.eggiku_bg_migration_stop),
                    WorkManager.getInstance(context).createCancelPendingIntent(id),
                )
            }
        }

        private fun notifyProgress() {
            applicationContext.notify(ID_PROGRESS, progressNotification(_report.value).build())
        }

        private fun showDone() {
            val context = applicationContext
            val report = _report.value
            context.cancelNotification(ID_PROGRESS)
            if (!doneNotificationPref().get()) return
            context.notify(
                ID_DONE,
                context.notificationBuilder(Notifications.CHANNEL_COMMON) {
                    setSmallIcon(R.drawable.ic_komikku)
                    setContentTitle(
                        context.stringResource(
                            if (report.cancelled) KMR.strings.eggiku_bg_migration_stopped else KMR.strings.eggiku_bg_migration_done,
                        ),
                    )
                    setContentText(
                        context.stringResource(
                            KMR.strings.eggiku_bg_migration_summary,
                            report.moved.size,
                            report.held.size,
                            report.notFound.size + report.failed.size,
                        ),
                    )
                    setAutoCancel(true)
                    setContentIntent(EggikuOpen.pendingIntent(context, ID_DONE, EggikuOpen.BG_MIGRATION))
                }.build(),
            )
        }
    }
}
// KMK <--
