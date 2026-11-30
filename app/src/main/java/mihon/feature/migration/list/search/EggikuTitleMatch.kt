package mihon.feature.migration.list.search

import com.aallam.similarity.NormalizedLevenshtein
import java.text.Normalizer

// KMK -->
/**
 * Eggiku: how alike two series titles are, for migration. Works in every script (Korean, Japanese,
 * Chinese and Cyrillic titles keep their letters), ignores the noise sources add ("(Official)",
 * "[Colored]", "Webtoon", "The"), and treats "Season 2" / "S2" / "II" the same. It also refuses to
 * call a novel and a comic, or two different seasons, the same series.
 */
object EggikuTitleMatch {

    private val levenshtein = NormalizedLevenshtein()

    // Every bracket escaped: Android's regex engine rejects a bare ] or }
    private val brackets = Regex("""\(.*?\)|\[.*?\]|\{.*?\}|【.*?】|<.*?>""")
    private val marks = Regex("""\p{Mn}+""")
    private val nonWord = Regex("""[^\p{L}\p{N}]+""")
    private val spaces = Regex("""\s+""")
    private val noise = Regex(
        """\b(official|colou?red|full colou?r|raw|uncensored|digital|english|eng|webtoon|manhwa|manhua|manga|comics?|""" +
            """scans?|remastered|hd)\b""",
    )
    private val leadingArticle = Regex("""^(the|a|an)\s+""")
    private val season = Regex("""\b(season|part|s)\s*(\d+)\b""")
    private val romanEnd = Regex("""\s(ii|iii|iv|v)$""")
    private val novelWords = Regex("""\b(novel|light novel|ln|web novel|wn)\b""")
    private val seasonToken = Regex("""\bs(\d+)\b""")

    /** Lowercased, accent-free, noise-free words, with seasons written as "s2" */
    fun clean(title: String): String {
        val lower = Normalizer.normalize(title.lowercase(), Normalizer.Form.NFKD).replace(marks, "")
        // Drop bracketed extras, unless that leaves (almost) nothing
        val unbracketed = lower.replace(brackets, " ").takeIf { it.count(Char::isLetterOrDigit) >= 2 } ?: lower
        var text = unbracketed.replace("&", " and ").replace(nonWord, " ").replace(spaces, " ").trim()
        text = text.replace(season) { "s${it.groupValues[2]}" }
        text = text.replace(romanEnd) { " s" + ROMAN.getValue(it.groupValues[1]) }
        text = text.replace(leadingArticle, "")
        val withoutNoise = text.replace(noise, " ").replace(spaces, " ").trim()
        return withoutNoise.ifEmpty { text }
    }

    private fun isNovel(raw: String): Boolean = novelWords.containsMatchIn(raw.lowercase())

    private fun seasonOf(cleaned: String): Int? =
        seasonToken.findAll(cleaned).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()

    /** 0..1: 1 means the same title once the noise is gone */
    fun score(a: String, b: String): Double {
        val x = clean(a)
        val y = clean(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0

        // A novel is never the comic it's based on
        if (isNovel(a) != isNovel(b)) return minOf(raw(x, y), NOVEL_CAP)

        val sx = seasonOf(x)
        val sy = seasonOf(y)
        val cap = when {
            sx != null && sy != null && sx != sy -> SEASON_CAP
            (sx ?: 1) != (sy ?: 1) -> MISSING_SEASON_CAP
            else -> 1.0
        }
        return minOf(raw(x, y), cap)
    }

    private fun raw(x: String, y: String): Double {
        if (x == y) return 1.0
        val compactX = x.replace(" ", "")
        val compactY = y.replace(" ", "")
        if (compactX == compactY) return 1.0
        val letters = levenshtein.similarity(compactX, compactY)
        val wordsX = x.split(' ').filter { it.isNotEmpty() }.toSet()
        val wordsY = y.split(' ').filter { it.isNotEmpty() }.toSet()
        val shared = wordsX.intersect(wordsY).size
        val words = if (wordsX.isEmpty() || wordsY.isEmpty()) 0.0 else shared.toDouble() / maxOf(wordsX.size, wordsY.size)
        // One title inside the other ("Solo Leveling" in "Solo Leveling Ragnarok") is often a spin-off,
        // so it only counts as a maybe
        val inside = if (minOf(compactX.length, compactY.length) >= 6 &&
            (compactX.contains(compactY) || compactY.contains(compactX))
        ) {
            CONTAINED
        } else {
            0.0
        }
        return maxOf(letters, words * WORDS_WEIGHT, inside)
    }

    /** The best score between any of the series' names and any of the candidate's names */
    fun best(titles: Collection<String>, candidate: Collection<String>): Double =
        titles.maxOfOrNull { t -> candidate.maxOfOrNull { c -> score(t, c) } ?: 0.0 } ?: 0.0

    private val ROMAN = mapOf("ii" to 2, "iii" to 3, "iv" to 4, "v" to 5)
    private const val NOVEL_CAP = 0.3
    private const val SEASON_CAP = 0.4
    private const val MISSING_SEASON_CAP = 0.6
    private const val CONTAINED = 0.75
    private const val WORDS_WEIGHT = 0.95
}
// KMK <--
