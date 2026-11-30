package mihon.feature.migration.list

import eu.kanade.tachiyomi.data.search.EggikuCoverSize
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import kotlinx.coroutines.CancellationException
import mihon.domain.migration.usecases.EggikuMigrationMemory
import mihon.domain.migration.usecases.EggikuMigrationSmarts
import mihon.feature.migration.list.MigrationListScreenModel.ChapterInfo
import mihon.feature.migration.list.models.MigratingManga
import mihon.feature.migration.list.search.EggikuCoverHash
import mihon.feature.migration.list.search.EggikuMatchLevels
import mihon.feature.migration.list.search.EggikuTitleMatch
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/**
 * Eggiku: orders the sources a series was found on, best first. Shared by the migration screen and
 * background migrations so both always pick the same way.
 */
object EggikuMigrationRanking {

    /** Sources this many chapters apart count as tied, so the cover can decide */
    private const val NEAR_TIE_CHAPTERS = 2.0

    private val getChaptersByMangaId: GetChaptersByMangaId by lazy { Injekt.get() }
    private val sourceManager: SourceManager by lazy { Injekt.get() }

    private val getManga: GetManga by lazy { Injekt.get() }

    /**
     * Ranks what was found, best first, each with a confidence (0..1) that it's really the same
     * series. [titleScores] are the search's title scores by manga id, when the search had them.
     */
    suspend fun rank(
        current: Manga,
        found: List<Pair<Manga, ChapterInfo>>,
        titleScores: Map<Long, Double> = emptyMap(),
    ): List<Triple<Manga, ChapterInfo, MigratingManga.EggikuCandidate>> {
        if (found.isEmpty()) return emptyList()
        val oldChapters = getChaptersByMangaId.await(current.id)
        // Measure the covers first: the sharpest one breaks near-ties
        EggikuCoverSize.measure(found.map { (manga, _) -> sourceManager.get(manga.source) to manga })
        val scored = found.map { (manga, info) ->
            val newChapters = getChaptersByMangaId.await(manga.id)
            val (carried, totalRead) = EggikuMigrationSmarts.carriedReadCount(oldChapters, newChapters)
            val fresh = getManga.await(manga.id) ?: manga
            val confidence = confidence(
                current = current,
                target = fresh,
                titleScore = titleScores[manga.id],
                oldCount = oldChapters.size,
                newCount = newChapters.size,
                carried = carried,
                totalRead = totalRead,
            )
            val candidate = MigratingManga.EggikuCandidate(
                manga = manga,
                source = sourceManager.getOrStub(manga.source).getNameForMangaInfo(),
                chapterCount = info.chapterCount,
                latestChapter = info.latestChapter,
                lastUploadMillis = newChapters.maxOfOrNull { it.dateUpload } ?: 0L,
                carriedRead = carried,
                totalRead = totalRead,
                coverSize = EggikuCoverSize.get(manga)?.toString(),
                confidence = confidence,
            )
            Triple(manga, info, candidate)
        }
        // Sure matches come first. Then read progress carried over decides; among those, sources within
        // a chapter or two of the newest count as tied, a source you've picked before gets the edge,
        // and the sharpest cover wins what's left
        val newestByCarried = scored.groupBy { it.third.carriedRead }
            .mapValues { (_, list) -> list.maxOf { it.second.latestChapter ?: 0.0 } }
        return scored.sortedWith(
            compareByDescending<Triple<Manga, ChapterInfo, MigratingManga.EggikuCandidate>> {
                it.third.confidence >= EggikuMatchLevels.SURE
            }
                .thenByDescending { it.third.carriedRead }
                .thenBy {
                    val newest = newestByCarried[it.third.carriedRead] ?: 0.0
                    if ((it.second.latestChapter ?: 0.0) >= newest - NEAR_TIE_CHAPTERS) 0 else 1
                }
                .thenByDescending { EggikuMigrationMemory.preference(it.first.source) }
                .thenByDescending { EggikuCoverSize.bucket(it.first) }
                .thenByDescending { it.second.latestChapter ?: 0.0 }
                .thenByDescending { it.third.confidence }
                .thenByDescending { it.third.lastUploadMillis },
        )
    }

    /**
     * How sure we are that [target] is the same series as [current], 0..1:
     * mostly the title (best of all its names), then whether your read chapters exist there, plus a
     * nudge for a matching author or cover. A far shorter chapter list never counts as sure.
     */
    suspend fun confidence(
        current: Manga,
        target: Manga,
        titleScore: Double?,
        oldCount: Int,
        newCount: Int,
        carried: Int,
        totalRead: Int,
    ): Double {
        val title = titleScore ?: EggikuTitleMatch.score(current.title, target.title)
        val chapterFit = when {
            totalRead > 0 -> carried.toDouble() / totalRead
            oldCount > 0 -> minOf(1.0, newCount.toDouble() / oldCount)
            else -> 1.0
        }
        var score = TITLE_WEIGHT * title + (1 - TITLE_WEIGHT) * chapterFit
        authorsAgree(current.author, target.author)?.let { agree -> score += if (agree) AUTHOR_BONUS else -AUTHOR_PENALTY }
        val cover = try {
            EggikuCoverHash.similarity(current, target)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (cover != null && cover >= SAME_COVER) score += COVER_BONUS
        if (oldCount >= 10 && newCount < oldCount / 2) score = minOf(score, EggikuMatchLevels.SURE - 0.01)
        return score.coerceIn(0.0, 1.0)
    }

    private val nameSplit = Regex("""[,;/&]|\band\b""")

    /** True or false when both have authors listed; null when either is missing */
    private fun authorsAgree(a: String?, b: String?): Boolean? {
        fun names(s: String?) = s.orEmpty().lowercase().split(nameSplit)
            .map { EggikuTitleMatch.clean(it).replace(" ", "") }
            .filter { it.length >= 2 }
            .toSet()
        val x = names(a)
        val y = names(b)
        if (x.isEmpty() || y.isEmpty()) return null
        // Same name written in another order ("Oda Eiichiro" vs "Eiichiro Oda") still counts
        return x.any { n -> y.any { m -> n == m || (n.toSet() == m.toSet() && n.length == m.length) } }
    }

    private const val TITLE_WEIGHT = 0.6
    private const val AUTHOR_BONUS = 0.08
    private const val AUTHOR_PENALTY = 0.12
    private const val COVER_BONUS = 0.07
    private const val SAME_COVER = 0.88
}
// KMK <--
