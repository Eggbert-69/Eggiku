package eu.kanade.tachiyomi.data.watch

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

// KMK -->

/** Everything you've watched on your server, added up. A title counts once, on the day it was last watched. */
data class EggikuWatchStats(
    val totalMs: Long,
    val movies: Int,
    val episodes: Int,
    /** The last seven days, oldest first */
    val week: List<Pair<LocalDate, Long>>,
    /** The last twelve months, oldest first */
    val months: List<Pair<YearMonth, Long>>,
    /** Most time first */
    val shows: List<Show>,
    /** Hours by genre, movies only: Jellyfin doesn't put genres on episodes */
    val genres: List<Pair<String, Long>>,
    val binge: Binge?,
) {
    data class Show(val name: String, val sample: JfItem, val episodes: Int, val ms: Long)

    /** The most episodes of one show in a day */
    data class Binge(val show: String, val episodes: Int, val day: LocalDate)

    val showCount: Int get() = shows.size
    val isEmpty: Boolean get() = movies == 0 && episodes == 0

    companion object {
        /** Marking a whole show as watched puts it all on one day; that isn't a binge */
        private const val LONGEST_DAY_MS = 24 * 60 * 60 * 1000L

        fun of(watched: List<JfItem>, today: LocalDate, zone: ZoneId): EggikuWatchStats {
            val items = watched.distinctBy { it.id }
            val episodes = items.filter { it.isEpisode }
            val movies = items.filter { !it.isEpisode }
            val days = items.associate { it.id to day(it, zone) }
            val byDay = items.groupBy { days[it.id] }
            // A day with more than 24 hours on it was marked by hand, so it isn't a day's watching
            val realDays = byDay.filterKeys { it != null }.filterValues { list -> list.sumOf { it.runtimeMs } <= LONGEST_DAY_MS }
            val msByDay = realDays.entries.associate { (date, list) -> date!! to list.sumOf { it.runtimeMs } }

            val week = (6L downTo 0L).map { today.minusDays(it) }.map { it to (msByDay[it] ?: 0L) }
            val thisMonth = YearMonth.from(today)
            val byMonth = msByDay.entries.groupBy({ YearMonth.from(it.key) }, { it.value })
            val months = (11L downTo 0L).map { thisMonth.minusMonths(it) }.map { it to (byMonth[it]?.sum() ?: 0L) }

            val shows = episodes.groupBy { it.seriesId ?: it.seriesName.orEmpty() }
                .map { (_, list) -> Show(list.first().seriesName.orEmpty(), list.first(), list.size, list.sumOf { it.runtimeMs }) }
                .filter { it.name.isNotBlank() }
                .sortedWith(compareByDescending<Show> { it.ms }.thenBy { it.name })

            val genres = movies.flatMap { movie -> movie.genres.map { it to movie.runtimeMs } }
                .groupBy({ it.first }, { it.second })
                .map { (genre, times) -> genre to times.sum() }
                .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })

            val binge = realDays.entries.flatMap { (date, list) ->
                list.filter { it.isEpisode && !it.seriesName.isNullOrBlank() }.groupBy { it.seriesName!! }.map { (show, eps) -> Binge(show, eps.size, date!!) }
            }.filter { it.episodes >= 3 }.maxWithOrNull(compareBy<Binge> { it.episodes }.thenBy { it.day })

            return EggikuWatchStats(
                totalMs = items.sumOf { it.runtimeMs },
                movies = movies.size,
                episodes = episodes.size,
                week = week,
                months = months,
                shows = shows,
                genres = genres,
                binge = binge,
            )
        }

        private fun day(item: JfItem, zone: ZoneId): LocalDate? = item.userData?.lastPlayedDate
            ?.let { runCatching { Instant.parse(it) }.getOrNull() }
            ?.atZone(zone)?.toLocalDate()
    }
}
// KMK <--
