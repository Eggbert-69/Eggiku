package mihon.feature.migration.list

import eu.kanade.tachiyomi.data.search.EggikuCoverSize
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import mihon.domain.migration.usecases.EggikuMigrationSmarts
import mihon.feature.migration.list.MigrationListScreenModel.ChapterInfo
import mihon.feature.migration.list.models.MigratingManga
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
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

    suspend fun rank(
        current: Manga,
        found: List<Pair<Manga, ChapterInfo>>,
    ): List<Triple<Manga, ChapterInfo, MigratingManga.EggikuCandidate>> {
        if (found.isEmpty()) return emptyList()
        val oldChapters = getChaptersByMangaId.await(current.id)
        // Measure the covers first: the sharpest one breaks near-ties
        EggikuCoverSize.measure(found.map { (manga, _) -> sourceManager.get(manga.source) to manga })
        val scored = found.map { (manga, info) ->
            val newChapters = getChaptersByMangaId.await(manga.id)
            val (carried, totalRead) = EggikuMigrationSmarts.carriedReadCount(oldChapters, newChapters)
            val candidate = MigratingManga.EggikuCandidate(
                manga = manga,
                source = sourceManager.getOrStub(manga.source).getNameForMangaInfo(),
                chapterCount = info.chapterCount,
                latestChapter = info.latestChapter,
                lastUploadMillis = newChapters.maxOfOrNull { it.dateUpload } ?: 0L,
                carriedRead = carried,
                totalRead = totalRead,
                coverSize = EggikuCoverSize.get(manga)?.toString(),
            )
            Triple(manga, info, candidate)
        }
        // Read progress carried over decides first. Among those, sources within a chapter or two of the
        // newest count as tied, and the sharpest cover wins the tie
        val newestByCarried = scored.groupBy { it.third.carriedRead }
            .mapValues { (_, list) -> list.maxOf { it.second.latestChapter ?: 0.0 } }
        return scored.sortedWith(
            compareByDescending<Triple<Manga, ChapterInfo, MigratingManga.EggikuCandidate>> { it.third.carriedRead }
                .thenBy {
                    val newest = newestByCarried[it.third.carriedRead] ?: 0.0
                    if ((it.second.latestChapter ?: 0.0) >= newest - NEAR_TIE_CHAPTERS) 0 else 1
                }
                .thenByDescending { EggikuCoverSize.bucket(it.first) }
                .thenByDescending { it.second.latestChapter ?: 0.0 }
                .thenByDescending { it.third.lastUploadMillis },
        )
    }
}
// KMK <--
