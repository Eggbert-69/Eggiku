package eu.kanade.tachiyomi.data.offline

import android.content.Context
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import eu.kanade.tachiyomi.util.system.activeNetworkState
import eu.kanade.tachiyomi.util.system.isConnectedToWifi
import eu.kanade.tachiyomi.util.system.networkStateFlow
import exh.log.xLogE
import exh.source.MERGED_SOURCE_ID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import okhttp3.Request
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.source.local.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.TimeUnit

// KMK -->

/**
 * Eggiku Offline mode: notices when the internet drops (or is too slow to load anything), and swaps
 * the library for the Offline shelf, which only shows what's downloaded. When the connection comes
 * back it sums up what happened and tops up series that are running low on downloads.
 */
object EggikuOffline {

    enum class Mode { ASK, SWITCH, NEVER }

    enum class Sort { RECENT, MOST_DOWNLOADED, FEWEST_DOWNLOADED, MOST_LEFT, TITLE }

    data class Recap(val chaptersRead: Int, val newChapters: Int, val toppingUp: Int)

    sealed interface Notice {
        /** Mode is Ask: offer the Offline shelf */
        data object Ask : Notice

        /** Mode is Switch: the shelf opened by itself, say so briefly */
        data object Switched : Notice

        data class BackOnline(val recap: Recap) : Notice
    }

    /** One series on the Offline shelf */
    data class ShelfEntry(
        val item: LibraryManga,
        val downloaded: Int,
        val unreadDownloaded: Int,
        /** First unread downloaded chapter, in reading order */
        val next: Chapter?,
        /** Unread chapters that aren't downloaded yet, in reading order */
        val missing: List<Chapter>,
    )

    private const val SLOW_TIMEOUT_SECONDS = 8L
    private const val PROBE_EVERY_MS = 60_000L
    private const val OFFLINE_AFTER_MS = 3_000L
    private const val ONLINE_AFTER_MS = 2_000L
    private const val TOP_UP_CHAPTERS = 5
    private const val TOP_UP_READ_WITHIN_MS = 30L * 24 * 60 * 60 * 1000
    private const val PROBE_URL = "https://connectivitycheck.gstatic.com/generate_204"

    private val store: PreferenceStore by lazy { Injekt.get() }

    fun mode() = store.getEnum("eggiku_offline_mode", Mode.ASK)
    fun slowAsOffline() = store.getBoolean("eggiku_offline_slow", true)
    fun showSleeping() = store.getBoolean("eggiku_offline_sleeping", false)
    fun lowWarning() = store.getInt("eggiku_offline_low", 3)
    fun topUpOnReturn() = store.getBoolean("eggiku_offline_top_up", true)
    fun shelfSort() = store.getEnum("eggiku_offline_sort", Sort.RECENT)

    fun sorted(entries: List<ShelfEntry>, sort: Sort): List<ShelfEntry> = when (sort) {
        // Loaded this way: anything left to read first, then most recently read
        Sort.RECENT -> entries
        Sort.MOST_DOWNLOADED -> entries.sortedWith(
            compareByDescending<ShelfEntry> { it.downloaded }.thenByDescending { it.item.lastRead },
        )
        Sort.FEWEST_DOWNLOADED -> entries.sortedWith(
            compareBy<ShelfEntry> { it.downloaded }.thenByDescending { it.item.lastRead },
        )
        Sort.MOST_LEFT -> entries.sortedWith(
            compareByDescending<ShelfEntry> { it.unreadDownloaded }.thenByDescending { it.item.lastRead },
        )
        Sort.TITLE -> entries.sortedBy { it.item.manga.title.lowercase() }
    }

    private val _online = MutableStateFlow(true)
    val online: StateFlow<Boolean> = _online.asStateFlow()

    private val _shelfActive = MutableStateFlow(false)
    val shelfActive: StateFlow<Boolean> = _shelfActive.asStateFlow()

    private val _notice = MutableStateFlow<Notice?>(null)
    val notice: StateFlow<Notice?> = _notice.asStateFlow()

    /** Chapters read in total when the connection dropped */
    @Volatile
    private var chaptersAtDrop: Int? = null

    fun openShelf() {
        _shelfActive.value = true
        _notice.value = null
    }

    fun closeShelf() {
        _shelfActive.value = false
    }

    fun dismissNotice() {
        _notice.value = null
    }

    /** Watches the connection until cancelled; run it while the app is open */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun watch(context: Context) {
        val app = context.applicationContext
        app.networkStateFlow()
            .map { it.isOnline }
            .onStart { emit(app.activeNetworkState().isOnline) }
            .distinctUntilChanged()
            .transformLatest { up ->
                if (!up) {
                    // Brief drops (switching towers, Wi-Fi to data) don't count
                    delay(OFFLINE_AFTER_MS)
                    emit(false)
                    return@transformLatest
                }
                delay(ONLINE_AFTER_MS)
                if (!slowAsOffline().get()) {
                    emit(true)
                    return@transformLatest
                }
                // Connected, but can anything actually load? Two misses in a row count as offline
                var misses = 0
                while (true) {
                    if (probe()) {
                        misses = 0
                        emit(true)
                    } else {
                        misses++
                        if (misses >= 2) emit(false)
                    }
                    delay(if (misses == 1) 5_000L else PROBE_EVERY_MS)
                }
            }
            .distinctUntilChanged()
            .collect { up -> onConnectionChanged(app, up) }
    }

    private suspend fun probe(): Boolean = withIOContext {
        try {
            val client = Injekt.get<NetworkHelper>().client.newBuilder()
                .callTimeout(SLOW_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
            client.newCall(Request.Builder().url(PROBE_URL).head().build()).execute().use {
                it.code in 200..399
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun onConnectionChanged(context: Context, up: Boolean) {
        if (up == _online.value) return
        _online.value = up
        if (!up) {
            chaptersAtDrop = totalChaptersRead()
            when (mode().get()) {
                Mode.NEVER -> Unit
                Mode.SWITCH -> {
                    _shelfActive.value = true
                    _notice.value = Notice.Switched
                }
                Mode.ASK -> if (!_shelfActive.value) _notice.value = Notice.Ask
            }
            return
        }

        val atDrop = chaptersAtDrop
        chaptersAtDrop = null
        if (_notice.value == Notice.Ask || _notice.value == Notice.Switched) _notice.value = null
        if (!_shelfActive.value) return

        val read = atDrop?.let { (totalChaptersRead() - it).coerceAtLeast(0) } ?: 0
        val toppingUp = if (topUpOnReturn().get() && context.isConnectedToWifi()) topUp() else 0
        val newChapters = Injekt.get<LibraryPreferences>().newUpdatesCount().get()
        _notice.value = Notice.BackOnline(Recap(read, newChapters, toppingUp))
    }

    private fun totalChaptersRead(): Int = try {
        EggikuReadingLog.all().values.sumOf { it.chapters }
    } catch (_: Exception) {
        0
    }

    fun isRunningLow(entry: ShelfEntry, threshold: Int = lowWarning().get()): Boolean =
        entry.unreadDownloaded <= threshold && entry.missing.isNotEmpty()

    /** Downloads the next few chapters of series you've read lately that are nearly out */
    private suspend fun topUp(): Int = withIOContext {
        try {
            val downloadManager = Injekt.get<DownloadManager>()
            val threshold = lowWarning().get()
            val now = System.currentTimeMillis()
            val low = loadShelf(Injekt.get<GetLibraryManga>().await())
                .filter { now - it.item.lastRead < TOP_UP_READ_WITHIN_MS }
                .filter { isRunningLow(it, threshold) }
            low.forEach { downloadManager.downloadChapters(it.item.manga, it.missing.take(TOP_UP_CHAPTERS)) }
            low.size
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            xLogE("Eggiku offline top up failed", e)
            0
        }
    }

    /** Series in [library] with at least one chapter downloaded, most recently read first */
    suspend fun loadShelf(library: List<LibraryManga>): List<ShelfEntry> = withIOContext {
        val downloadManager = Injekt.get<DownloadManager>()
        val getChapters = Injekt.get<GetChaptersByMangaId>()
        library
            .asSequence()
            .filterNot { it.manga.source == MERGED_SOURCE_ID }
            // Locked categories stay locked: they never show on the shelf
            .filterNot { EggikuCategoryLock.isPrivate(it.categories) }
            .filter { it.manga.isLocal() || downloadManager.getDownloadCount(it.manga) > 0 }
            .toList()
            .mapNotNull { item ->
                val manga = item.manga
                // Oldest first: the source lists newest chapters first. Only the scanlators you kept count
                val chapters = getChapters.await(manga.id, applyFilter = true).sortedByDescending { it.sourceOrder }
                val isLocal = manga.isLocal()
                val downloadedIds = chapters
                    .filter { chapter ->
                        isLocal || downloadManager.isChapterDownloaded(
                            chapterName = chapter.name,
                            chapterScanlator = chapter.scanlator,
                            chapterUrl = chapter.url,
                            mangaTitle = manga.ogTitle,
                            sourceId = manga.source,
                        )
                    }
                    .map { it.id }
                    .toSet()
                if (downloadedIds.isEmpty()) return@mapNotNull null
                val unread = chapters.filterNot { it.read }
                val (ready, missing) = unread.partition { it.id in downloadedIds }
                ShelfEntry(
                    item = item,
                    downloaded = downloadedIds.size,
                    unreadDownloaded = ready.size,
                    next = ready.firstOrNull(),
                    missing = if (isLocal) emptyList() else missing,
                )
            }
            .sortedWith(
                compareByDescending<ShelfEntry> { it.unreadDownloaded > 0 }
                    .thenByDescending { it.item.lastRead },
            )
    }
}
// KMK <--
