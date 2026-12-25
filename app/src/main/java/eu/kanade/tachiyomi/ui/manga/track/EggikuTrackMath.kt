package eu.kanade.tachiyomi.ui.manga.track

import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.model.TrackSearch
import tachiyomi.domain.track.model.Track
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

// KMK -->
// The thinking behind the tracker sheet, kept away from the screens so it can be tested

/** [by] whole chapters on from [now]. Halves go to the next whole one, and it stops at the last chapter when that's known. */
internal fun steppedChapter(now: Double, by: Int, total: Long): Int {
    val next = (if (by > 0) floor(now) else ceil(now)).toInt() + by
    return next.coerceIn(0, if (total > 0) maxOf(total.toInt(), now.toInt()) else Int.MAX_VALUE)
}

/** The score on [tracker]'s own scale closest to [outOfTen]: stars, tens and hundreds don't line up one to one */
internal fun nearestScore(tracker: Tracker, track: Track, outOfTen: Double): String? {
    val scores = tracker.getScoreList()
    if (scores.isEmpty()) return null
    // The first one always means "no score"
    if (outOfTen <= 0.0) return scores.first()
    return (1..scores.lastIndex)
        .minByOrNull { abs(tracker.get10PointScore(track.copy(score = tracker.indexToScore(it))) - outOfTen) }
        ?.let(scores::get)
}

/** Why a search result looks like the series you're on */
data class TrackMatch(val result: TrackSearch, val sameTitle: Boolean, val sameAuthor: Boolean, val chaptersFit: Boolean) {
    /** Sure enough to have it picked already; you still tap Track */
    val sure: Boolean get() = sameTitle && (sameAuthor || chaptersFit)

    companion object {

        fun best(results: List<TrackSearch>, titles: List<String>, authors: String?, latestChapter: Double): TrackMatch? {
            val names = titles.map(::plain).filter { it.isNotEmpty() }.toSet()
            val people = words(authors.orEmpty())
            return results
                .map { result ->
                    val match = TrackMatch(
                        result = result,
                        sameTitle = plain(result.title) in names,
                        sameAuthor = (result.authors + result.artists).any { person ->
                            // "Oda, Eiichiro" and "Eiichiro Oda" are the same person
                            words(person).let { it.isNotEmpty() && people.containsAll(it) }
                        },
                        chaptersFit = result.total_chapters > 0 && latestChapter > 0 &&
                            abs(result.total_chapters - latestChapter) <= maxOf(3.0, result.total_chapters * 0.1),
                    )
                    match to match.weight()
                }
                // The first of equals: the tracker's own order
                .maxByOrNull { it.second }
                ?.takeIf { it.second >= 3 }
                ?.first
        }

        private fun TrackMatch.weight(): Int {
            // Novels share a title and an author with their comic
            val novel = "novel" in result.publishing_type.lowercase()
            return (if (sameTitle) 3 else 0) + (if (sameAuthor) 2 else 0) + (if (chaptersFit) 1 else 0) - (if (novel) 3 else 0)
        }

        private fun plain(title: String) = title.lowercase().filter { it.isLetterOrDigit() }

        private fun words(text: String) = text.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.length > 1 }.toSet()
    }
}
// KMK <--
