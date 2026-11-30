package mihon.feature.migration.list

import eu.kanade.tachiyomi.data.search.EggikuAltTitles
import eu.kanade.tachiyomi.source.Source
import exh.log.xLogE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import mihon.domain.manga.model.toDomainManga
import mihon.domain.migration.usecases.EggikuMigrationMemory
import mihon.domain.source.interactor.UpdateMangaFromRemote
import mihon.feature.migration.list.MigrationListScreenModel.ChapterInfo
import mihon.feature.migration.list.models.MigratingManga
import mihon.feature.migration.list.search.EggikuMatchLevels
import mihon.feature.migration.list.search.EggikuTitleMatch
import mihon.feature.migration.list.search.SmartSourceSearchEngine
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.track.interactor.GetTracks
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

// KMK -->
/**
 * Eggiku: finds where a series should move to. Shared by the migration screen and background
 * migrations, and meant to be used for one whole run so its search cache and slow-source tracking
 * carry across series.
 *
 * 1. Search every source for the series' names (title plus tracker titles), stopping a source
 *    early on a strong title match. Sources that keep timing out are skipped for the rest of the run.
 * 2. Nothing strong? Look up other names on AniList and search those too.
 * 3. Only the few best title matches get their chapter lists fetched.
 * 4. Those are ranked, and the winner comes with a confidence score.
 */
class EggikuMigrationFinder(extraSearchQuery: String?) {

    data class Found(
        val target: Manga,
        val info: ChapterInfo,
        /** 0..1 how sure it is that [target] is the same series */
        val confidence: Double,
        val candidates: List<MigratingManga.EggikuCandidate>,
    ) {
        val sure: Boolean get() = confidence >= EggikuMatchLevels.SURE
    }

    private val engine = SmartSourceSearchEngine(extraSearchQuery)
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get()
    private val updateMangaFromRemote: UpdateMangaFromRemote = Injekt.get()
    private val getChaptersByMangaId: GetChaptersByMangaId = Injekt.get()
    private val getTracks: GetTracks = Injekt.get()

    /** At most this many searches going to one source at once, across every series in the run */
    private val perSource = ConcurrentHashMap<Long, Semaphore>()
    private val timeouts = ConcurrentHashMap<Long, AtomicInteger>()

    private fun limitFor(source: Source) = perSource.getOrPut(source.id) { Semaphore(PER_SOURCE) }
    private fun isSkipped(source: Source) = (timeouts[source.id]?.get() ?: 0) >= MAX_TIMEOUTS

    /** Sources skipped this run for being too slow */
    val skippedSources: Int get() = timeouts.values.count { it.get() >= MAX_TIMEOUTS }

    suspend fun find(
        current: Manga,
        sources: List<Source>,
        byChapters: Boolean,
        deep: Boolean,
        throttle: suspend () -> Unit = {},
    ): Found? {
        val names = namesOf(current)
        var hits = search(current, sources, names, byChapters, deep)
        if ((hits.maxOfOrNull { it.titleScore } ?: 0.0) < EggikuMatchLevels.STRONG) {
            val others = try {
                EggikuAltTitles.find(current.title, max = OTHER_NAMES)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }.filter { other -> names.none { EggikuTitleMatch.clean(it) == EggikuTitleMatch.clean(other) } }
            if (others.isNotEmpty()) {
                // Earlier names come back from the cache, so only the new names cost a search
                val more = search(current, sources, names + others, byChapters, deep)
                hits = (hits + more)
                    .groupBy { it.source.id }
                    .map { (_, perSource) -> perSource.maxBy { it.titleScore } }
                    .sortedBy { hit -> sources.indexOfFirst { it.id == hit.source.id } }
            }
        }
        if (hits.isEmpty()) return null

        return if (byChapters) {
            val shortlist = hits.sortedByDescending { it.titleScore }.take(SHORTLIST)
            val fetched = coroutineScope {
                shortlist.map { hit -> async { fetch(hit, throttle) } }.awaitAll().filterNotNull()
            }.filter { (manga, info) -> info.chapterCount > 0 && manga.id != current.id }
            pick(current, fetched)
        } else {
            // Your source order decides: the first source with a believable match wins
            hits.firstNotNullOfOrNull { hit ->
                val fetched = fetch(hit, throttle)?.takeIf { it.first.id != current.id } ?: return@firstNotNullOfOrNull null
                pick(current, listOf(fetched))
            }
        }
    }

    private suspend fun pick(current: Manga, fetched: List<Pair<Manga, ChapterInfo>>): Found? {
        if (fetched.isEmpty()) return null
        val ranked = EggikuMigrationRanking.rank(
            current = current,
            found = fetched,
            titleScores = fetched.associate { (manga, _) -> manga.id to (scores[manga.id] ?: 0.0) },
        )
        val best = ranked.firstOrNull() ?: return null
        if (best.third.confidence < EggikuMatchLevels.NOT_FOUND) return null
        return Found(best.first, best.second, best.third.confidence, ranked.map { it.third })
    }

    /** Title scores of everything fetched, by local manga id */
    private val scores = ConcurrentHashMap<Long, Double>()

    private suspend fun namesOf(current: Manga): List<String> {
        val tracked = try {
            getTracks.await(current.id).map { it.title }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        return (listOf(current.title) + tracked)
            .filter { it.isNotBlank() }
            .distinctBy { EggikuTitleMatch.clean(it) }
            .take(MAX_NAMES)
    }

    private suspend fun search(
        current: Manga,
        sources: List<Source>,
        names: List<String>,
        byChapters: Boolean,
        deep: Boolean,
    ): List<SmartSourceSearchEngine.Hit> {
        suspend fun one(source: Source): SmartSourceSearchEngine.Hit? {
            if (isSkipped(source)) return null
            return limitFor(source).withPermit {
                val outcome = try {
                    withTimeoutOrNull(SOURCE_TIMEOUT_MS) { Result.success(engine.bestMatch(source, names, deep)) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure<SmartSourceSearchEngine.Hit?>(e)
                }
                when {
                    outcome == null -> {
                        timeouts.getOrPut(source.id) { AtomicInteger() }.incrementAndGet()
                        null
                    }
                    else -> outcome.getOrNull()
                }
            }?.takeIf { hit ->
                !(hit.manga.url == current.url && source.id == current.source) &&
                    !EggikuMigrationMemory.isRejected(current.id, source.id, hit.manga.url)
            }
        }
        return if (byChapters) {
            val seriesLimit = Semaphore(SOURCES_AT_ONCE)
            coroutineScope {
                sources.map { source -> async { seriesLimit.withPermit { one(source) } } }.awaitAll().filterNotNull()
            }
        } else {
            // First-source mode stops at the first good match, so search in your order
            val found = mutableListOf<SmartSourceSearchEngine.Hit>()
            for (source in sources) {
                val hit = one(source) ?: continue
                found += hit
                if (hit.titleScore >= EggikuMatchLevels.STRONG) break
            }
            found
        }
    }

    private suspend fun fetch(hit: SmartSourceSearchEngine.Hit, throttle: suspend () -> Unit): Pair<Manga, ChapterInfo>? = try {
        val local = networkToLocalManga(hit.manga.toDomainManga(hit.source.id))
        try {
            updateMangaFromRemote(manga = local, fetchChapters = true, throttleFunc = throttle).getOrThrow()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            xLogE("Eggiku: couldn't fetch chapters for ${local.title}", e)
        }
        scores[local.id] = hit.titleScore
        val chapters = getChaptersByMangaId.await(local.id)
        local to ChapterInfo(
            latestChapter = chapters.maxOfOrNull { it.chapterNumber },
            chapterCount = chapters.size,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    companion object {
        /** Series searched at the same time in one run */
        const val SERIES_AT_ONCE = 3
        private const val SOURCES_AT_ONCE = 5
        private const val PER_SOURCE = 2
        private const val SOURCE_TIMEOUT_MS = 20_000L
        private const val MAX_TIMEOUTS = 2
        private const val SHORTLIST = 3
        private const val MAX_NAMES = 3
        private const val OTHER_NAMES = 4
    }
}
// KMK <--
