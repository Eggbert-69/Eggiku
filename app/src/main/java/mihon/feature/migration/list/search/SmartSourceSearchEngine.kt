package mihon.feature.migration.list.search

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.SManga
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.util.QuerySanitizer.sanitize
import tachiyomi.domain.manga.model.Manga
import java.util.concurrent.ConcurrentHashMap

class SmartSourceSearchEngine(
    // KMK -->
    private val extraSearchParams: String?,
    // KMK <--
) : BaseSmartSearchEngine<SManga>(extraSearchParams) {

    override fun getTitle(result: SManga) = result.originalTitle

    suspend fun regularSearch(source: Source, title: String): Manga? {
        return regularSearch(makeSearchAction(source), title).let {
            it?.toDomainManga(source.id)
        }
    }

    suspend fun deepSearch(source: Source, title: String): Manga? {
        return deepSearch(makeSearchAction(source), title).let {
            it?.toDomainManga(source.id)
        }
    }

    private fun makeSearchAction(source: Source): SearchAction<SManga> = { query ->
        source.getSearchManga(1, query, source.getFilterList()).mangas
    }

    // KMK -->
    /** Eggiku: one source's best match for a series, and how alike its title is (0..1) */
    data class Hit(val source: Source, val manga: SManga, val titleScore: Double)

    /** Searches already done in this run, so retries and second passes don't search again */
    private val cache = ConcurrentHashMap<String, List<SManga>>()

    private suspend fun cachedSearch(source: Source, query: String): List<SManga> {
        val built = (if (extraSearchParams.isNullOrBlank()) query else "$query ${extraSearchParams.trim()}").sanitize()
        if (built.isBlank()) return emptyList()
        val key = "${source.id}|$built"
        cache[key]?.let { return it }
        val found = source.getSearchManga(1, built, source.getFilterList()).mangas
        cache[key] = found
        return found
    }

    /**
     * Eggiku migration search, in stages: the series' own names first (title and other names), and
     * only if nothing looks like a strong match, the broader word searches (deep search). Every
     * result is scored against all the series' names, so a lone search result is never taken on
     * trust. Null when nothing reaches [EggikuMatchLevels.ACCEPT].
     */
    suspend fun bestMatch(source: Source, titles: List<String>, deep: Boolean): Hit? {
        val names = titles.filter { it.isNotBlank() }.distinctBy { EggikuTitleMatch.clean(it) }
        if (names.isEmpty()) return null
        var best: Hit? = null
        fun consider(results: List<SManga>) {
            results.forEach { result ->
                val score = EggikuTitleMatch.best(names, listOf(result.originalTitle, result.title))
                if (score > (best?.titleScore ?: -1.0)) best = Hit(source, result, score)
            }
        }
        for (name in names) {
            consider(cachedSearch(source, name))
            if ((best?.titleScore ?: 0.0) >= EggikuMatchLevels.STRONG) return best
        }
        if (deep) {
            val main = EggikuTitleMatch.clean(names.first())
            val words = main.split(' ').filter { it.length > 1 }
            val broader = listOf(
                words.sortedByDescending { it.length }.take(2),
                words.take(2),
                words.sortedByDescending { it.length }.take(1),
            ).map { it.joinToString(" ") }.filter { it.isNotBlank() && it != main }.distinct()
            for (query in broader) {
                consider(cachedSearch(source, query))
                if ((best?.titleScore ?: 0.0) >= EggikuMatchLevels.STRONG) return best
            }
        }
        return best?.takeIf { it.titleScore >= EggikuMatchLevels.ACCEPT }
    }
    // KMK <--
}

// KMK -->
/** Eggiku: where match scores count as strong, acceptable, or worth a second look */
object EggikuMatchLevels {
    /** A title this alike stops the search early */
    const val STRONG = 0.9

    /** Below this a search result isn't a match at all */
    const val ACCEPT = 0.6

    /** Overall confidence at or above this migrates on its own */
    const val SURE = 0.8

    /** Overall confidence below this counts as not found */
    const val NOT_FOUND = 0.5
}
// KMK <--
