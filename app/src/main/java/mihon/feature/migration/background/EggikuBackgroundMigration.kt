package mihon.feature.migration.background

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.source.Source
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import mihon.domain.migration.usecases.EggikuMigrationSmarts
import mihon.domain.migration.usecases.EggikuMigrationUndo
import mihon.domain.migration.usecases.MigrateMangaUseCase
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.feature.migration.list.EggikuMigrationRanking
import mihon.feature.migration.list.MigrationListScreenModel.ChapterInfo
import mihon.feature.migration.list.search.SmartSourceSearchEngine
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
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
    const val ID_PROGRESS = -1901
    const val ID_DONE = -1902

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

    @Synchronized
    internal fun takeRequest(): Request? {
        val queue = loadQueue()
        if (queue.isEmpty()) return null
        queuePref().set(json.encodeToString(requestsSerializer, queue.drop(1)))
        return queue.first()
    }

    /** Moves a held match after you've checked it; it joins the same undo batch as the run */
    suspend fun confirmHeld(pair: Move): Boolean {
        val getManga = Injekt.get<GetManga>()
        val current = getManga.await(pair.oldId) ?: return false
        val target = getManga.await(pair.newId) ?: return false
        val batch = _report.value.startedAt
        EggikuMigrationUndo.currentBatch = batch
        try {
            Injekt.get<MigrateMangaUseCase>()(current = current, target = target, replace = true)
        } finally {
            EggikuMigrationUndo.currentBatch = 0L
        }
        updateReport { it.copy(held = it.held - pair, moved = it.moved + pair) }
        return true
    }

    fun skipHeld(pair: Move) = updateReport { it.copy(held = it.held - pair, notFound = it.notFound + pair.oldId) }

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
                    val request = takeRequest() ?: break
                    run(request)
                }
            } catch (e: CancellationException) {
                withContext(NonCancellable) {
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
            val startedAt = System.currentTimeMillis()
            setReport(Report(startedAt = startedAt, total = request.mangaIds.size))
            // One batch, so "Undo last migration" brings the whole run back
            EggikuMigrationUndo.currentBatch = startedAt
            EggikuMigrationSmarts.offsetsApplied.set(0)
            throttleManager.resetThrottle()
            val engine = SmartSourceSearchEngine(request.extraSearchQuery)
            val sources = sourcePreferences.migrationSources().get().mapNotNull { sourceManager.get(it) }
            val byChapters = sourcePreferences.migrationPrioritizeByChapters().get()
            val deep = sourcePreferences.migrationDeepSearchMode().get()

            request.mangaIds.forEach { id ->
                currentCoroutineContext().ensureActive()
                waitWhileHot()
                val current = getManga.await(id)
                // Gone, or already moved somewhere else since it was queued
                if (current == null || !current.favorite) {
                    updateReport { it.copy(done = it.done + 1) }
                    return@forEach
                }
                updateReport { it.copy(current = current.title) }
                notifyProgress()
                try {
                    val target = request.picked[id]?.let { getManga.await(it) }
                        ?: find(current, sources, engine, byChapters, deep)
                    val pair = target?.let { Move(current.id, it.id) }
                    when {
                        target == null || pair == null -> updateReport { it.copy(notFound = it.notFound + id) }
                        id !in request.confirmed && isUnsure(current, target) -> updateReport { it.copy(held = it.held + pair) }
                        else -> {
                            migrateManga(
                                current = current,
                                target = target,
                                replace = true,
                                throttleFunc = throttleManager::throttle,
                            )
                            updateReport { it.copy(moved = it.moved + pair) }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    xLogE("Eggiku: background migration failed for ${current.title}", e)
                    updateReport { it.copy(failed = it.failed + id) }
                }
                updateReport { it.copy(done = it.done + 1) }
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

        private suspend fun isUnsure(current: Manga, target: Manga): Boolean {
            val currentChapters = getChaptersByMangaId.await(current.id).size
            val targetChapters = getChaptersByMangaId.await(target.id).size
            return EggikuMigrationSmarts.isUnsure(
                currentTitle = current.title,
                currentChapters = currentChapters,
                targetTitle = target.title,
                targetChapters = targetChapters,
            )
        }

        /** Same search as the migration screen: every source ranked, or the first source with a match */
        private suspend fun find(
            current: Manga,
            sources: List<Source>,
            engine: SmartSourceSearchEngine,
            byChapters: Boolean,
            deep: Boolean,
        ): Manga? {
            val target = if (byChapters) {
                val semaphore = Semaphore(5)
                val found = coroutineScope {
                    sources.map { source ->
                        async {
                            semaphore.withPermit {
                                search(current, source, engine, deep)?.takeIf { it.second.chapterCount > 0 }
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
                EggikuMigrationRanking.rank(current, found).firstOrNull()?.first
            } else {
                sources.firstNotNullOfOrNull { search(current, it, engine, deep) }?.first
            } ?: return null
            if (target.thumbnailUrl == null) {
                try {
                    updateMangaFromRemote(target, fetchDetails = true, manualFetch = true)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
            return getManga.await(target.id) ?: target
        }

        private suspend fun search(
            current: Manga,
            source: Source,
            engine: SmartSourceSearchEngine,
            deep: Boolean,
        ): kotlin.Pair<Manga, ChapterInfo>? = try {
            val found = if (deep) engine.deepSearch(source, current.title) else engine.regularSearch(source, current.title)
            if (found == null || (found.url == current.url && source.id == current.source)) {
                null
            } else {
                val local = networkToLocalManga(found)
                try {
                    updateMangaFromRemote(
                        manga = local,
                        fetchChapters = true,
                        throttleFunc = throttleManager::throttle,
                    ).getOrThrow()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
                val chapters = getChaptersByMangaId.await(local.id)
                local to ChapterInfo(
                    latestChapter = chapters.maxOfOrNull { it.chapterNumber },
                    chapterCount = chapters.size,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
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
