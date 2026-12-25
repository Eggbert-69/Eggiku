package mihon.feature.migration.list

import android.app.Application
import android.widget.Toast
import androidx.annotation.FloatRange
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import eu.kanade.tachiyomi.util.system.toast
import exh.source.MERGED_SOURCE_ID
import exh.util.ThrottleManager
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import logcat.LogPriority
import mihon.domain.migration.usecases.EggikuMigrationMemory
import mihon.domain.migration.usecases.EggikuMigrationSmarts
import mihon.domain.migration.usecases.EggikuMigrationUndo
import mihon.domain.migration.usecases.MigrateMangaUseCase
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.feature.migration.background.EggikuBackgroundMigration
import mihon.feature.migration.list.models.MigratingManga
import mihon.feature.migration.list.models.MigratingManga.SearchResult
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class MigrationListScreenModel(
    mangaIds: Collection<Long>,
    extraSearchQuery: String?,
    // KMK -->
    runManually: Boolean = false,
    // KMK <--
    val preferences: SourcePreferences = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val getManga: GetManga = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get(),
    private val migrateManga: MigrateMangaUseCase = Injekt.get(),
    private val updateMangaFromRemote: UpdateMangaFromRemote = Injekt.get(),
) : StateScreenModel<MigrationListScreenModel.State>(State()) {

    // KMK -->
    // One finder for the whole run, so its search cache and slow-source tracking carry across series
    private val finder = EggikuMigrationFinder(extraSearchQuery)
    // KMK <--

    // KMK -->
    private val eggikuExtraSearchQuery = extraSearchQuery
    // KMK <--

    // SY -->
    private val throttleManager = ThrottleManager()
    // SY <--

    val items
        inline get() = state.value.items

    private var hideUnmatched = preferences.migrationHideUnmatched().get()
    private var hideWithoutUpdates = preferences.migrationHideWithoutUpdates().get()
    // KMK -->
    private var prioritizeByChapters = preferences.migrationPrioritizeByChapters().get()
    private var deepSearchMode = preferences.migrationDeepSearchMode().get()
    // KMK <--

    private val navigateBackChannel = Channel<Unit>()
    val navigateBackEvent = navigateBackChannel.receiveAsFlow()

    private var migrateJob: Job? = null

    init {
        screenModelScope.launchIO {
            val manga = mangaIds
                .map {
                    async {
                        val manga = getManga.await(it) ?: return@async null
                        val chapterInfo = getChapterInfo(it)
                        MigratingManga(
                            manga = manga,
                            chapterCount = chapterInfo.chapterCount,
                            latestChapter = chapterInfo.latestChapter,
                            source = sourceManager.getOrStub(manga.source).getNameForMangaInfo(
                                // KMK -->
                                if (manga.source == MERGED_SOURCE_ID) {
                                    sourceManager.getMergedSources(manga.id)
                                } else {
                                    null
                                },
                                // KMK <--
                            ),
                            parentContext = screenModelScope.coroutineContext,
                            // KMK -->
                        ).apply {
                            if (runManually) searchResult.value = SearchResult.NotFound
                            // KMK <--
                        }
                    }
                }
                .awaitAll()
                .filterNotNull()
            mutableState.update { it.copy(items = manga.toImmutableList()) }
            // KMK -->
            if (runManually) return@launchIO
            // KMK <--
            runMigrations(manga)
        }
    }

    private suspend fun getChapterInfo(id: Long) = getChaptersByMangaId.await(id).let { chapters ->
        ChapterInfo(
            latestChapter = chapters.maxOfOrNull { it.chapterNumber },
            chapterCount = chapters.size,
        )
    }

    private suspend fun Manga.toSuccessSearchResult(): SearchResult.Success {
        val chapterInfo = getChapterInfo(id)
        val source = sourceManager.getOrStub(source).getNameForMangaInfo()
        return SearchResult.Success(
            manga = this,
            chapterCount = chapterInfo.chapterCount,
            latestChapter = chapterInfo.latestChapter,
            source = source,
        )
    }

    private suspend fun runMigrations(mangas: List<MigratingManga>) {
        // SY -->
        throttleManager.resetThrottle()
        // SY <--
        // KMK -->
        // val prioritizeByChapters = preferences.migrationPrioritizeByChapters().get()
        // val deepSearchMode = preferences.migrationDeepSearchMode().get()
        // KMK <--

        // KMK -->
        // Up to three series are searched at once; the finder caps how hard each source gets hit
        val seriesLimit = Semaphore(EggikuMigrationFinder.SERIES_AT_ONCE)
        coroutineScope {
            for (manga in mangas) {
                if (!currentCoroutineContext().isActive) break
                if (manga.manga.id !in state.value.mangaIds) continue
                if (manga.searchResult.value != SearchResult.Searching) continue
                if (!manga.migrationScope.isActive) continue
                seriesLimit.acquire()
                launch {
                    try {
                        eggikuSearchOne(manga)
                    } finally {
                        seriesLimit.release()
                    }
                }
            }
        }
        // KMK <--
    }

    // KMK -->
    private suspend fun eggikuSearchOne(manga: MigratingManga) {
        if (manga.manga.id !in state.value.mangaIds) return
        if (manga.searchResult.value != SearchResult.Searching) return
        if (!manga.migrationScope.isActive) return
        val sources = preferences.migrationSources().get().mapNotNull { sourceManager.get(it) }

        val found = try {
            val job = manga.migrationScope.async {
                // A search that goes wrong counts as not found instead of closing the app
                try {
                    finder.find(
                        current = manga.manga,
                        sources = sources,
                        byChapters = prioritizeByChapters,
                        deep = deepSearchMode,
                        throttle = throttleManager::throttle,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    logcat(LogPriority.ERROR, e) { "Eggiku: migration search failed for ${manga.manga.title}" }
                    null
                }
            }
            manga.searchingJob = job
            job.await()
        } catch (_: CancellationException) {
            return
        }

        if (found != null && found.target.thumbnailUrl == null) {
            try {
                updateMangaFromRemote(found.target, fetchDetails = true, manualFetch = true).getOrThrow().manga
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }

        manga.eggikuCandidates.value = found?.candidates.orEmpty()
        manga.searchResult.value = found?.target?.toSuccessSearchResult() ?: SearchResult.NotFound
        manga.eggikuConfirmed.value = false
        manga.eggikuUnsure.value = found != null && !found.sure

        if (found == null && hideUnmatched) {
            removeManga(manga)
        }
        if (found != null &&
            hideWithoutUpdates &&
            (found.info.latestChapter ?: 0.0) <= (manga.latestChapter ?: 0.0)
        ) {
            removeManga(manga)
        }

        updateMigrationProgress()
    }
    // KMK <--

    private suspend fun updateMigrationProgress() {
        mutableState.update { state ->
            state.copy(
                // KMK -->
                finishedCount = state.items.count { it.searchResult.value != SearchResult.Searching },
                migrationComplete = state.migrationComplete(),
                // KMK <--
            )
        }
        if (items.isEmpty()) {
            navigateBack()
        }
    }

    // KMK -->
    private fun State.migrationComplete() =
        // KMK <--
        items.all { it.searchResult.value != SearchResult.Searching } &&
            items.any { it.searchResult.value is SearchResult.Success }

    /** Set a manga picked from manual search to be used as migration target */
    fun useMangaForMigration(current: Long, target: Long, onMissingChapters: () -> Unit) {
        val migratingManga = items.find { it.manga.id == current } ?: return
        // KMK -->
        // Picking something else turns down the match it found, so it won't suggest that one again
        (migratingManga.searchResult.value as? SearchResult.Success)?.manga
            ?.takeIf { it.id != target }
            ?.let { EggikuMigrationMemory.reject(current, it.source, it.url) }
        // KMK <--
        migratingManga.searchResult.value = SearchResult.Searching
        screenModelScope.launchIO {
            val result = migratingManga.migrationScope.async {
                val manga = getManga.await(target) ?: return@async null
                try {
                    val source = sourceManager.get(manga.source)!!
                    updateMangaFromRemote(
                        source = source,
                        manga = manga,
                        fetchChapters = true,
                        // SY -->
                        throttleFunc = throttleManager::throttle,
                        // SY <--
                    ).getOrThrow().manga
                } catch (_: Exception) {
                    null
                }
            }
                .await()

            if (result == null) {
                migratingManga.searchResult.value = SearchResult.NotFound
                withUIContext { onMissingChapters() }
                return@launchIO
            }

            migratingManga.searchResult.value = result.toSuccessSearchResult()
            // KMK -->
            // Picked by hand, so it's the right one, and that source gets a little preference
            migratingManga.eggikuUnsure.value = false
            EggikuMigrationMemory.picked(result.source)
            // KMK <--
            updateMigrationProgress()
        }
    }

    // KMK -->
    /**
     * Hands every series still on this screen to a background migration, keeping the matches already
     * found (and the unsure ones you confirmed), then leaves the screen so you can read.
     */
    fun eggikuFinishInBackground(context: android.content.Context) {
        val current = items
        if (current.isEmpty()) return
        val picked = current.mapNotNull { item ->
            (item.searchResult.value as? SearchResult.Success)?.let { item.manga.id to it.manga.id }
        }.toMap()
        val confirmed = current.filter { it.eggikuConfirmed.value }.map { it.manga.id }
        current.forEach { it.migrationScope.cancel() }
        EggikuBackgroundMigration.start(
            context,
            EggikuBackgroundMigration.Request(
                mangaIds = current.map { it.manga.id },
                extraSearchQuery = eggikuExtraSearchQuery,
                picked = picked,
                confirmed = confirmed,
            ),
        )
        context.toast(context.stringResource(KMR.strings.eggiku_bg_migration_started, current.size))
        screenModelScope.launchIO { navigateBack() }
    }

    /** True when this item will be left out of "migrate all" until it's confirmed */
    private fun MigratingManga.eggikuHeldBack() = eggikuUnsure.value && !eggikuConfirmed.value

    fun eggikuConfirm(mangaId: Long) {
        val item = items.find { it.manga.id == mangaId } ?: return
        item.eggikuConfirmed.value = true
        (item.searchResult.value as? SearchResult.Success)?.manga?.let { EggikuMigrationMemory.picked(it.source) }
    }

    fun eggikuPickCandidate(mangaId: Long, targetId: Long) {
        useMangaForMigration(mangaId, targetId) {}
    }
    // KMK <--

    fun migrateMangas() {
        migrateMangas(replace = true)
    }

    fun copyMangas() {
        migrateMangas(replace = false)
    }

    private fun migrateMangas(replace: Boolean) {
        migrateJob = screenModelScope.launchIO {
            mutableState.update { it.copy(dialog = Dialog.Progress(0f)) }
            val items = items
            // KMK -->
            // One batch, so "Undo last migration" brings the whole batch back
            EggikuMigrationUndo.currentBatch = System.currentTimeMillis()
            var moved = 0
            var notFound = 0
            var heldBack = 0
            var failed = 0
            EggikuMigrationSmarts.offsetsApplied.set(0)
            // KMK <--
            try {
                items.forEachIndexed { index, manga ->
                    try {
                        ensureActive()
                        // KMK -->
                        // Unsure matches wait until they're confirmed
                        if (manga.eggikuHeldBack()) heldBack++
                        // KMK <--
                        val target = manga.searchResult.value.let {
                            if (it is SearchResult.Success /* KMK --> */ && !manga.eggikuHeldBack() /* KMK <-- */) {
                                it.manga
                            } else {
                                null
                            }
                        }
                        if (target != null) {
                            val done = migrateManga(
                                current = manga.manga,
                                target = target,
                                replace = replace,
                                // SY -->
                                throttleFunc = throttleManager::throttle,
                                // SY <--
                            )
                            // KMK -->
                            if (done) moved++ else failed++
                        } else if (!manga.eggikuHeldBack()) {
                            notFound++
                            // KMK <--
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        logcat(LogPriority.WARN, throwable = e)
                    }
                    mutableState.update {
                        it.copy(dialog = Dialog.Progress((index.toFloat() / items.size).coerceAtMost(1f)))
                    }
                }

                // KMK -->
                // A short report of how the batch went
                withUIContext {
                    val app = Injekt.get<Application>()
                    val report = buildString {
                        append(app.stringResource(KMR.strings.migration_report, moved, notFound))
                        if (failed > 0) append(" ").append(app.stringResource(KMR.strings.eggiku_migration_failed_count, failed))
                        if (heldBack > 0) append(" ").append(app.stringResource(KMR.strings.eggiku_migration_held_back, heldBack))
                        val lined = EggikuMigrationSmarts.offsetsApplied.get()
                        if (lined > 0) append(" ").append(app.stringResource(KMR.strings.eggiku_migration_lined_up, lined))
                    }
                    app.toast(report, Toast.LENGTH_LONG)
                }
                // KMK <--
                navigateBack()
            } finally {
                // KMK -->
                EggikuMigrationUndo.currentBatch = 0L
                // KMK <--
                mutableState.update { it.copy(dialog = null) }
                migrateJob = null
            }
        }
    }

    fun cancelMigrate() {
        migrateJob?.cancel()
        migrateJob = null
    }

    private suspend fun navigateBack() {
        navigateBackChannel.send(Unit)
    }

    fun migrateNow(mangaId: Long, replace: Boolean) {
        screenModelScope.launchIO {
            val manga = items.find { it.manga.id == mangaId } ?: return@launchIO
            val target = (manga.searchResult.value as? SearchResult.Success)?.manga ?: return@launchIO
            val done = migrateManga(current = manga.manga, target = target, replace = replace)
            // KMK -->
            // It stays on the list when it didn't work, so you can try again
            if (!done) {
                withUIContext { Injekt.get<Application>().toast(KMR.strings.eggiku_migration_failed, Toast.LENGTH_LONG) }
                return@launchIO
            }
            // KMK <--

            removeManga(mangaId)
        }
    }

    // KMK -->
    /** Cancel searching without remove it from list so user can perform manual search */
    fun cancelManga(mangaId: Long) {
        screenModelScope.launchIO {
            val item = items.find { it.manga.id == mangaId } ?: return@launchIO
            item.searchingJob?.cancel()
            item.searchingJob = null
            item.searchResult.value = SearchResult.NotFound
            updateMigrationProgress()
        }
    }
    // KMK <--

    fun removeManga(mangaId: Long) {
        screenModelScope.launchIO {
            val item = items.find { it.manga.id == mangaId } ?: return@launchIO
            removeManga(item)
            item.migrationScope.cancel()
            updateMigrationProgress()
        }
    }

    private fun removeManga(item: MigratingManga) {
        mutableState.update { it.copy(items = items.toPersistentList().remove(item)) }
    }

    override fun onDispose() {
        super.onDispose()
        items.forEach {
            it.migrationScope.cancel()
        }
    }

    fun showMigrateDialog(copy: Boolean) {
        mutableState.update { state ->
            state.copy(
                dialog = Dialog.Migrate(
                    copy = copy,
                    // KMK -->
                    totalCount = state.items.size,
                    skippedCount = state.items.count {
                        it.searchResult.value == SearchResult.NotFound || it.eggikuHeldBack()
                    },
                    // KMK <--
                ),
            )
        }
    }

    fun showExitDialog() {
        mutableState.update {
            it.copy(dialog = Dialog.Exit)
        }
    }

    fun dismissDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    // KMK -->
    fun openOptionsDialog() {
        mutableState.update {
            it.copy(dialog = Dialog.Options)
        }
    }

    fun updateOptions() {
        hideUnmatched = preferences.migrationHideUnmatched().get()
        hideWithoutUpdates = preferences.migrationHideWithoutUpdates().get()
        prioritizeByChapters = preferences.migrationPrioritizeByChapters().get()
        deepSearchMode = preferences.migrationDeepSearchMode().get()
    }
    // KMK <--

    data class ChapterInfo(
        val latestChapter: Double?,
        val chapterCount: Int,
    )

    sealed interface Dialog {
        data class Migrate(val copy: Boolean, val totalCount: Int, val skippedCount: Int) : Dialog
        data class Progress(@FloatRange(0.0, 1.0) val progress: Float) : Dialog
        data object Exit : Dialog

        // KMK -->
        data object Options : Dialog
        // KMK <--
    }

    data class State(
        val items: ImmutableList<MigratingManga> = persistentListOf(),
        val finishedCount: Int = 0,
        val migrationComplete: Boolean = false,
        val dialog: Dialog? = null,
    ) {
        val mangaIds: List<Long> = items.map { it.manga.id }
    }
}
