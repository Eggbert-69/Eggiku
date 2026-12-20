// KMK -->
package eu.kanade.tachiyomi.ui.library

import android.content.Context
import android.content.Intent
import eu.kanade.domain.manga.interactor.UpdateManga
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.data.sync.EggikuCategoryStamps
import eu.kanade.tachiyomi.extension.EggikuNsfwOverride
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.util.system.EggikuSuperSaver
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import mihon.domain.manga.model.toDomainManga
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.Queue
import tachiyomi.data.Reading_list
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.repository.ChapterRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.repository.MangaRepository
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

internal data class ListMatch(val manga: Manga, val chapters: List<Chapter>)
internal data class ListPick(val line: ListLine, val manga: Manga?, val issues: List<Pair<String, Long?>>)

internal object EggikuLists {
    const val LIST = "eggiku_list"
    const val ISSUE = "eggiku_issue"
    val repair = kotlinx.coroutines.flow.MutableStateFlow<Pair<Long, Long>?>(null)
    val db by lazy { Injekt.get<DatabaseHandler>() }
    val mangas by lazy { Injekt.get<MangaRepository>() }
    private val chapters by lazy { Injekt.get<ChapterRepository>() }
    private val sources by lazy { Injekt.get<SourceManager>() }
    val lists = db.subscribeToList { readingQueries.lists() }
    fun queue(id: Long) = db.subscribeToList { readingQueries.queue(id) }
    fun sourceName(item: Manga) = sources.getOrStub(item.source).name

    fun intent(context: Context, id: Long, row: Queue): Intent {
        require(row.chapter_id != null && row.manga_id != null)
        return ReaderActivity.newIntent(context, row.manga_id, row.chapter_id, if (row.finished == 1L) 0 else row.progress.toInt())
            .putExtra(LIST, id).putExtra(ISSUE, row.issueId)
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        withTimeoutOrNull(12000) { block() }
    } catch (_: Exception) {
        currentCoroutineContext().ensureActive()
        null
    }

    suspend fun search(
        title: String,
        library: List<Manga>,
        lines: List<ListLine> = emptyList(),
        preferred: Long? = null,
    ): ListSearch = coroutineScope {
        sources.isInitialized.first { it }
        val prefs = Injekt.get<SourcePreferences>()
        val excluded = if (prefs.eggikuHideNsfw().get()) {
            Injekt.get<ExtensionManager>().installedExtensionsFlow.value.filter { EggikuNsfwOverride.isNsfw(it) }
                .flatMap { it.sources }.map { it.id }.toSet()
        } else {
            emptySet()
        }
        val year = EggikuListFormat.yearOf(title)
        val comics = year != null && lines.any { it.numbers.isNotEmpty() }
        val pins = prefs.pinnedSources().get()
        fun priority(name: String): Int = when {
            !comics -> 0
            name.equals("XOXO Comics", true) -> 2
            name.equals("ComicHubFree", true) -> 1
            else -> 0
        }
        val enabled = sources.getVisibleSources().filter {
            it.lang in prefs.enabledLanguages().get() && it.id.toString() !in prefs.disabledSources().get() && it.id !in excluded
        }.sortedWith(compareByDescending<eu.kanade.tachiyomi.source.Source> { it.id.toString() in pins }.thenByDescending { priority(it.name) })
        val matcher = EggikuListMatcher(title, lines)
        val manual = lines.isEmpty()
        val locked = EggikuCategoryLock.lockedCategories().get()
        val hidden = if (locked.isEmpty() || EggikuCategoryLock.isUnlocked()) {
            emptySet()
        } else {
            mangas.getLibraryManga().filter { it.categories.any { category -> category.toString() in locked } }
                .map { it.manga.source to it.manga.url }.toSet()
        }
        val found = linkedMapOf<Pair<Long, String>, Pair<Manga, Double>>()
        suspend fun consider(items: List<Manga>, fromLibrary: Boolean = false): ListMatch? {
            val added = mutableListOf<Manga>()
            for (item in items) {
                val key = item.source to item.url
                if (key in hidden || key in found || item.source in excluded) continue
                val score = matcher.rank(item.title)
                if ((fromLibrary || !manual) && score < 0.6) continue
                found[key] = item to score
                added += item
            }
            if (manual) return null
            return matcher.select(added.sortedByDescending { it.id == preferred }) { candidate, refresh ->
                attempt { resolve(candidate, refresh) }
            }
        }
        var contacted = false
        var tried = 0
        var empty = 0
        val failures = mutableListOf<String>()
        var selected = consider(library, fromLibrary = true)
        val query = if (year != null) title.substringBefore("($year").trim().ifBlank { title } else title
        val variants = EggikuListFormat.alternateQueries(query)
        val limited = EggikuSuperSaver.isOn() || EggikuCoolEgg.enabled().get()
        for (batch in enabled.chunked(4)) {
            if (selected != null) break
            val pages = batch.map { source ->
                async {
                    val page = attempt { source.getSearchManga(1, query, source.getFilterList()) }
                    source to page
                }
            }.awaitAll()
            tried += pages.size
            for ((source, page) in pages) {
                if (page == null) {
                    failures += reportLabel(source.name)
                } else if (page.mangas.isEmpty()) {
                    empty++
                }
            }
            if (pages.any { it.second != null }) contacted = true
            selected = consider(pages.flatMap { (source, page) -> page?.mangas.orEmpty().map { it.toDomainManga(source.id) } })
            if (selected != null) break
            // Broad searches like "Avengers" often put the requested run beyond the first page.
            val alternate = if (limited && comics && found.values.none { matcher.plausible(it.first.title) }) variants.firstOrNull() else null
            val more = pages.filter { it.second?.hasNextPage == true }.map { (source, _) ->
                async {
                    attempt {
                        val page = if (query == title) 2 else 1
                        source.getSearchManga(page, alternate ?: title, source.getFilterList()).mangas.map { it.toDomainManga(source.id) }
                    }.orEmpty()
                }
            }.awaitAll().flatten()
            selected = consider(more)
        }
        if (comics && selected == null && found.values.none { matcher.plausible(it.first.title) } &&
            !limited
        ) {
            val retrySources = enabled.filter { priority(it.name) > 0 }.ifEmpty { enabled }.take(3)
            for (variant in variants) {
                val extra = retrySources.map { source ->
                    async {
                        attempt { source.getSearchManga(1, variant, source.getFilterList()) }
                            ?.mangas.orEmpty().map { it.toDomainManga(source.id) }
                    }
                }.awaitAll().flatten()
                selected = consider(extra)
                if (selected != null || found.values.any { matcher.plausible(it.first.title) }) break
            }
        }
        val ranked = found.values.sortedWith(
            compareByDescending<Pair<Manga, Double>> { it.second }
                .thenByDescending { it.first.id == preferred }
                .thenByDescending { it.first.source.toString() in pins }
                .thenByDescending { if (comics) priority(sourceName(it.first)) else 0 },
        )
        val result = matcher.result(selected, ranked.map { it.first }) { attempt { resolve(it) } }
        if (manual) return@coroutineScope result
        val problem = if (!contacted && result.problem == ListProblem.TITLE) ListProblem.SOURCE else result.problem
        result.copy(
            problem = problem,
            scan = SearchEvidence(reportLabel(query), tried, failures.size, failures.take(8), empty, matcher.evidence(result, ::sourceName), problem),
        )
    }

    suspend fun cached(id: Long): ListMatch? {
        val manga = mangas.getMangaById(id)
        val locked = EggikuCategoryLock.lockedCategories().get()
        if (locked.isNotEmpty() && !EggikuCategoryLock.isUnlocked() &&
            mangas.getLibraryManga().any { it.manga.id == id && it.categories.any { category -> category.toString() in locked } }
        ) {
            return null
        }
        if (Injekt.get<SourcePreferences>().eggikuHideNsfw().get() &&
            Injekt.get<ExtensionManager>().installedExtensionsFlow.value.any { ext ->
                EggikuNsfwOverride.isNsfw(ext) && ext.sources.any { it.id == manga.source }
            }
        ) {
            return null
        }
        return ListMatch(manga, chapters.getChapterByMangaId(id))
    }

    suspend fun resolve(candidate: Manga, refresh: Boolean = false): ListMatch {
        val item = if (candidate.favorite) candidate else Injekt.get<NetworkToLocalManga>()(candidate, updateInfo = false)
        val cached = chapters.getChapterByMangaId(item.id)
        if (refresh || cached.isEmpty()) {
            attempt {
                Injekt.get<mihon.domain.source.interactor.UpdateMangaFromRemote>()(
                    item,
                    fetchDetails = !item.initialized,
                    fetchChapters = true,
                ).getOrThrow()
            }
        }
        return if (refresh || cached.isEmpty()) {
            ListMatch(mangas.getMangaById(item.id), chapters.getChapterByMangaId(item.id))
        } else {
            ListMatch(item, cached)
        }
    }

    suspend fun save(name: String, picks: List<ListPick>, existing: Reading_list?, old: List<Queue>): Long {
        val members = picks.mapNotNull { it.manga }.distinctBy { it.id }
        val sort = Injekt.get<LibraryPreferences>().sortingMode().get()
        val result = db.await(true) {
            fun last() = categoriesQueries.selectLastInsertedRowId().executeAsOne()
            val category = existing?.category_id ?: run {
                val categories = categoriesQueries.getCategories().executeAsList()
                var unique = name
                var suffix = 2
                while (categories.any { it.name.equals(unique, true) }) unique = "$name (${suffix++})"
                categoriesQueries.insert(unique, (categories.maxOfOrNull { it.order } ?: -1L) + 1, sort.type.flag or sort.direction.flag, 0L)
                last()
            }
            val id = existing?.id ?: run {
                readingQueries.createList(name, category, System.currentTimeMillis())
                last()
            }
            if (existing != null && existing.category_id == null) readingQueries.link(category, id)
            members.forEach { item ->
                if (!item.favorite) check(Injekt.get<UpdateManga>().awaitUpdateFavorite(item.id, true))
                readingQueries.addMember(item.id, category)
            }
            val previous = old.firstOrNull()
            if (previous != null) readingQueries.dropEntry(previous.entryId)
            picks.forEachIndexed { index, pick ->
                readingQueries.addEntry(id, previous?.ordinal ?: index.toLong(), pick.manga?.id, pick.line.title, pick.line.range)
                val entry = last()
                val past = old.groupBy { it.label }.mapValues { it.value.iterator() }
                pick.issues.forEachIndexed { pos, (label, chapter) ->
                    val prior = past[label]?.takeIf { it.hasNext() }?.next()?.takeIf { it.chapter_id == chapter && chapter != null }
                    readingQueries.addIssue(entry, pos.toLong(), label, chapter, prior?.progress ?: 0L, prior?.finished ?: 0L)
                }
            }
            id
        }
        members.forEach { EggikuCategoryStamps.touch(it.id) }
        return result
    }

    suspend fun move(a: Queue, b: Queue) = db.await(true) {
        readingQueries.moveEntry(b.ordinal, a.entryId)
        readingQueries.moveEntry(a.ordinal, b.entryId)
    }

    fun canPrefetch() = !EggikuSuperSaver.isOn() && !EggikuCoolEgg.enabled().get()

    suspend fun download(rows: List<Queue>, automatic: Boolean): Int {
        val manager = Injekt.get<DownloadManager>()
        var count = 0
        rows.distinctBy { it.chapter_id }.groupBy { it.manga_id }.forEach { (id, items) ->
            if (id == null || (automatic && !canPrefetch())) return@forEach
            val manga = mangas.getMangaById(id)
            if (manga.source == exh.source.MERGED_SOURCE_ID || sources.get(manga.source) !is eu.kanade.tachiyomi.source.online.HttpSource) return@forEach
            val byId = chapters.getChapterByMangaId(id).associateBy { it.id }
            val wanted = items.mapNotNull { byId[it.chapter_id] }.filter {
                manager.getQueuedDownloadOrNull(it.id) == null &&
                    !manager.isChapterDownloaded(it.name, it.scanlator, it.url, manga.ogTitle, manga.source)
            }
            if (wanted.isNotEmpty() && (!automatic || canPrefetch())) {
                manager.downloadChapters(manga, wanted)
                count += wanted.size
            }
        }
        return count
    }
}
// KMK <--
