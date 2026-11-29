package tachiyomi.domain.category.interactor

import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.repository.MangaRepository

class SetMangaCategories(
    private val mangaRepository: MangaRepository,
    // KMK -->
    /** Eggiku: notes when a series' categories changed, so Fold sync can keep the newest move */
    private val onCategoriesChanged: (Long) -> Unit = {},
    // KMK <--
) {

    suspend fun await(mangaId: Long, categoryIds: List<Long>) {
        try {
            mangaRepository.setMangaCategories(mangaId, categoryIds)
            // KMK -->
            onCategoriesChanged(mangaId)
            // KMK <--
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
        }
    }
}
