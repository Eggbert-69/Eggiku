// KMK -->
package eu.kanade.tachiyomi.ui.library

import mihon.feature.migration.list.search.EggikuTitleMatch
import tachiyomi.domain.manga.model.Manga

internal enum class ListProblem { COLLECTION, EDITION, MISSING, AMBIGUOUS, SOURCE, TITLE, SKIPPED, RECOMMENDED }

internal enum class MatchConfidence {
    AGREEMENT,
    UNDATED,
    ADJACENT,
    SINGLE,
    DUPLICATES,
    CONFLICT,
    ;

    val bulk get() = this != DUPLICATES && this != CONFLICT
}

internal data class ListSearch(
    val selected: ListMatch?,
    val alternatives: List<Manga>,
    val coverage: Map<Pair<Long, String>, Int>,
    val problem: ListProblem? = null,
    val scan: SearchEvidence? = null,
    val suggestion: ListMatch? = null,
    val confidence: MatchConfidence? = null,
    /** Picked without anything to confirm it's the right run */
    val guess: Boolean = false,
)

// A series can occur many times in a list. Verify its entire requested run before accepting a source.
internal class EggikuListMatcher(private val title: String, lines: List<ListLine>) {
    private val rangesOnly = lines.all { it.numbers.isNotEmpty() }
    private val requested = lines.flatMap { it.numbers }.distinctBy { it.toDouble() }
    private val combined = ListLine(title, "", requested)
    private val name = identity(title)
    private val year = EggikuListFormat.yearOf(title)
    private val volume = volumeOf(title)
    private val total = lines.mapNotNull { it.total }.maxOrNull()
    private var blocked = false
    private var unavailable = false
    private var ambiguous: ListMatch? = null
    private val checked = mutableMapOf<Pair<Long, String>, Int>()

    private val samples = mutableMapOf<Pair<Long, String>, IssueEvidence>()
    private val failed = mutableSetOf<Pair<Long, String>>()

    private fun sameTitle(other: String): Boolean {
        if (name.isEmpty() || name != identity(other)) return false
        val otherVolume = volumeOf(other)
        return volume == otherVolume || (volume == null && year != null)
    }

    fun compatible(other: String) = sameTitle(other) && (year == null || year == EggikuListFormat.yearOf(other))

    // Fuzzy similarity is only for ordering manual alternatives. A year cannot rescue a spin-off.
    fun rank(other: String): Double = when {
        compatible(other) -> 4.0
        sameTitle(other) -> {
            val actual = EggikuListFormat.yearOf(other)
            when {
                actual == null -> 3.0
                year != null && kotlin.math.abs(year.toInt() - actual.toInt()) == 1 -> 2.5
                else -> 2.0
            }
        }
        else -> EggikuTitleMatch.score(title, other)
    }

    fun plausible(other: String): Boolean = sameTitle(other) && rank(other) >= 2.5

    suspend fun select(
        candidates: List<Manga>,
        resolve: suspend (Manga, Boolean) -> ListMatch?,
    ): ListMatch? {
        for (candidate in candidates) {
            val key = candidate.source to candidate.url
            if (key in checked || !compatible(candidate.title)) continue
            val match = resolve(candidate, false)
            if (match == null || match.chapters.isEmpty()) {
                unavailable = true
                failed += key
                continue
            }
            if (!compatible(match.manga.title)) continue
            val count = coverage(match)
            if (match.chapters.any { EggikuListFormat.excluded(title, it.name) } && (count == 0 || count < requested.size)) blocked = true
            checked[key] = count
            if (complete(match, count)) return match
            // An older library copy may predate the requested issues. Refresh it only once.
            if (requested.isNotEmpty() && match.manga.favorite && match.chapters.isNotEmpty()) {
                val updated = resolve(match.manga, true) ?: continue
                if (!compatible(updated.manga.title)) continue
                val refreshed = coverage(updated)
                checked[key] = refreshed
                if (complete(updated, refreshed)) return updated
            }
        }
        return null
    }

    private fun complete(match: ListMatch, count: Int): Boolean {
        if (count == 0 || (requested.isNotEmpty() && count != requested.size)) return false
        if (EggikuListFormat.options(combined, match.chapters).any { it.second.size > 1 }) {
            if (ambiguous == null) ambiguous = match
            return false
        }
        return true
    }

    private fun coverage(match: ListMatch): Int {
        val options = EggikuListFormat.options(combined, match.chapters)
        val count = options.count { it.second.isNotEmpty() }
        val key = match.manga.source to match.manga.url
        samples[key] = IssueEvidence(
            match.chapters.size,
            count,
            options.filter { it.second.isEmpty() }.take(12).map { reportLabel(it.first) },
            options.filter { it.second.size > 1 }.take(12).map { reportLabel(it.first) },
            match.chapters.asSequence().filter { EggikuListFormat.excluded(title, it.name) }.take(3).map { reportLabel(it.name) }.toList(),
        )
        return count
    }

    fun evidence(result: ListSearch, sourceName: (Manga) -> String): List<CandidateEvidence> {
        val selected = result.selected?.manga
        val picks = listOfNotNull(selected) + result.alternatives.filter { !it.favorite || sameTitle(it.title) }
        return picks.distinctBy { it.source to it.url }.take(6).map { item ->
            val key = item.source to item.url
            val comparison = when {
                key in failed -> "CHAPTERS_UNAVAILABLE"
                name != identity(item.title) -> "TITLE_MISMATCH"
                !sameTitle(item.title) -> "VOLUME_MISMATCH"
                year != null && EggikuListFormat.yearOf(item.title) == null -> "YEAR_ABSENT"
                !compatible(item.title) -> "YEAR_MISMATCH"
                else -> "COMPATIBLE"
            }
            CandidateEvidence(reportLabel(item.title), reportLabel(sourceName(item)), comparison, item == selected, samples[key])
        }
    }

    suspend fun result(
        selected: ListMatch?,
        candidates: List<Manga>,
        preview: suspend (Manga) -> ListMatch?,
    ): ListSearch {
        val complete = mutableListOf<ListMatch>()
        var duplicate: ListMatch? = null
        if (selected == null && requested.isNotEmpty()) {
            // Sources can use a cover year instead of a publication year. Show the evidence
            // for a few close alternatives, but leave a different edition for the user to pick.
            candidates.asSequence().filter { sameTitle(it.title) && !compatible(it.title) }.take(5).forEach { candidate ->
                val match = preview(candidate) ?: return@forEach
                if (!sameTitle(match.manga.title)) return@forEach
                val count = coverage(match)
                checked[candidate.source to candidate.url] = count
                if (!rangesOnly || !plausible(match.manga.title) || count != requested.size) return@forEach
                if (EggikuListFormat.options(combined, match.chapters).any { it.second.size > 1 }) {
                    if (duplicate == null) duplicate = match
                } else {
                    complete += match
                }
            }
        }
        val ranked = candidates.sortedByDescending { checked[it.source to it.url] ?: -1 }
        val reason = when {
            selected != null -> null
            ambiguous != null -> ListProblem.AMBIGUOUS
            blocked -> ListProblem.COLLECTION
            ranked.any { sameTitle(it.title) && !compatible(it.title) } -> ListProblem.EDITION
            checked.isNotEmpty() -> ListProblem.MISSING
            unavailable -> ListProblem.SOURCE
            else -> ListProblem.TITLE
        }
        // A fully dated match with duplicate issues is safer than a different run.
        val best = if (selected == null && ambiguous == null) choose(complete) ?: duplicate else null
        val confidence = when {
            best == null -> null
            complete.isEmpty() -> MatchConfidence.DUPLICATES
            complete.any { it.chapters.size != best.chapters.size || EggikuListFormat.yearOf(it.manga.title) != EggikuListFormat.yearOf(best.manga.title) } -> MatchConfidence.CONFLICT
            EggikuListFormat.singleIssue(combined, best.chapters) -> MatchConfidence.SINGLE
            EggikuListFormat.yearOf(best.manga.title) != null -> MatchConfidence.ADJACENT
            complete.any {
                it.manga.source != best.manga.source && EggikuListFormat.yearOf(it.manga.title) == null &&
                    it.chapters.size == best.chapters.size
            } -> MatchConfidence.AGREEMENT
            else -> MatchConfidence.UNDATED
        }
        // The list was pasted in, so nobody can be expected to know which run is right. Settle it here
        // unless the length says it's a different series.
        val settled = best?.takeIf(::rightLength)
        return ListSearch(
            selected = selected ?: ambiguous ?: settled,
            alternatives = ranked,
            coverage = checked.toMap(),
            problem = reason.takeIf { selected == null && ambiguous == null && settled == null },
            suggestion = best.takeIf { settled == null },
            confidence = confidence,
            guess = settled != null && !confirmed(settled, confidence),
        )
    }

    /** How many different issues a series has, leaving out repeats and collections */
    private fun length(match: ListMatch): Int = match.chapters.filterNot { EggikuListFormat.excluded(title, it.name) }
        .distinctBy { if (it.chapterNumber >= 0) it.chapterNumber else it.name }.size

    private fun choose(matches: List<ListMatch>): ListMatch? {
        if (total != null) return matches.minByOrNull { kotlin.math.abs(length(it) - total) }
        // With nothing to go on, take the length most sources agree on
        val votes = matches.groupingBy(::length).eachCount()
        return matches.maxByOrNull { votes.getValue(length(it)) }
    }

    private fun rightLength(match: ListMatch): Boolean {
        val length = length(match)
        if (total != null) return length <= total + maxOf(3, total / 2)
        return length <= (requested.maxOfOrNull { it.toDouble() } ?: 0.0) + 40
    }

    private fun confirmed(match: ListMatch, confidence: MatchConfidence?): Boolean = when {
        total != null -> length(match) == total
        length(match) == requested.size -> confidence != MatchConfidence.CONFLICT
        else -> confidence == MatchConfidence.AGREEMENT || confidence == MatchConfidence.SINGLE
    }

    private companion object {
        val date = Regex("""\((?:19|20)\d{2}(?:\s*[-–—]\s*(?:\d{4}|present|ongoing)?)?\)""", RegexOption.IGNORE_CASE)
        val edition = Regex("""(?i)\bvol(?:ume)?\.?\s*(\d+)\b""")
        val punctuation = Regex("""[^\p{L}\p{N}]+""")
        val suffix = Regex("""\s+(?:comics?|digital|official|english)$""")

        fun volumeOf(raw: String) = edition.find(raw)?.groupValues?.get(1)

        // Retain meaningful subtitles, including bracketed ones, and numbers like 2099 or II.
        fun identity(raw: String): String = raw.lowercase()
            .replace(date, " ")
            .replace(edition, " ")
            .replace("&", " and ")
            .replace(punctuation, " ")
            .trim()
            .removePrefix("the ")
            .replace(suffix, "")
            .replace(" ", "")
    }
}
// KMK <--
