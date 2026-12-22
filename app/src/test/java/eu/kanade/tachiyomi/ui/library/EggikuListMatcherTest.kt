// KMK -->
package eu.kanade.tachiyomi.ui.library

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga

class EggikuListMatcherTest {
    private val avengers = "Avengers (2012)"
    private val lines = EggikuListFormat.parse("List: Test\n$avengers | 35-39\n$avengers | 40-44").lines

    private fun book(title: String, source: Long = 1L) = Manga.create().copy(ogTitle = title, source = source, url = "/series")
    private fun issues(manga: Manga, numbers: List<Int>) =
        ListMatch(manga, numbers.map { Chapter.create().copy(chapterNumber = it.toDouble()) })

    @Test
    fun ambiguousSourcesYieldToUniqueMatches() = runBlocking<Unit> {
        val matcher = EggikuListMatcher(avengers, lines)
        val books = listOf(book(avengers), book(avengers, 2))
        val selected = matcher.select(books) { item, _ ->
            issues(item, (35..44).toList() + if (item.source == 1L) listOf(35) else emptyList())
        }
        selected?.manga shouldBe books.last()
    }

    @Test
    fun annualsAndCollectedIssuesCannotFillGaps() = runBlocking<Unit> {
        val matcher = EggikuListMatcher(avengers, lines)
        val item = book(avengers)
        val chapters = issues(item, (35..43).toList()).chapters
        val specials = listOf("Annual #44", "TBD #44", "TPB 44", "Issues 44–48", "Omnibus #44")
            .map { Chapter.create().copy(chapterNumber = 44.0, name = it) }
        matcher.select(listOf(item)) { _, _ -> ListMatch(item, chapters + specials) } shouldBe null
        matcher.result(null, listOf(item)) { null }.problem shouldBe ListProblem.COLLECTION
        EggikuListFormat.excluded("Avengers Annual (2012)", "Annual #1") shouldBe false
        EggikuListFormat.excluded(avengers, "Issue 44 (2015-04-29)") shouldBe false
    }

    @Test
    fun retryKeepsResolvedSeriesAndUserSkips() {
        val run = ImportRun(
            "run",
            "",
            "Test",
            3,
            checks = mapOf(
                "A" to SeriesCheck(1, null, 1, 0),
                "B" to SeriesCheck(null, ListProblem.SKIPPED, 1, 1),
                "C" to SeriesCheck(null, ListProblem.SOURCE, 1, 1),
            ),
        )
        run.ready shouldBe true
        run.retryErrors().checks.keys shouldBe setOf("A", "B")
        run.retryErrors().ready shouldBe false
    }

    @Test
    fun reportExplainsYearAndIssueMismatchesWithoutPrivateData() = runBlocking<Unit> {
        val matcher = EggikuListMatcher(avengers, lines)
        val item = book("Avengers").copy(url = "/private?secret=123")
        val result = matcher.result(null, listOf(item)) {
            val annual = Chapter.create().copy(name = "Annual #44 https://example.org/private", chapterNumber = 44.0)
            ListMatch(it, issues(it, (35..43).toList() + 35).chapters + annual)
        }
        val picks = matcher.evidence(result) { "Source" }
        picks.single().comparison shouldBe "YEAR_ABSENT"
        picks.single().issues?.missingSample shouldBe listOf("44")
        picks.single().issues?.duplicateSample shouldBe listOf("35")
        val scan = SearchEvidence("Avengers", 2, 1, listOf("Offline"), 0, picks, result.problem)
        val check = SeriesCheck(null, result.problem, 10, 10, scan)
        val run = ImportRun("private", "List: private\n$avengers | 35-44", "private", 1, checks = mapOf(avengers to check))
        val report = run.matchReport("test")
        report.contains("private") shouldBe false
        report.contains("YEAR_ABSENT") shouldBe true
        report.contains("Annual #44") shouldBe true
        report.contains("Offline") shouldBe true
    }

    @Test
    fun undatedSeriesAreSettledOnlyWithCompleteCoverageAndAnExactName() = runBlocking<Unit> {
        val candidates = listOf(book("Avengers"), book("The Avengers Comic", 2))
        val result = EggikuListMatcher(avengers, lines).result(null, candidates) { issues(it, (35..44).toList()) }
        result.selected?.manga shouldBe candidates.first()
        result.problem shouldBe null
        result.confidence shouldBe MatchConfidence.AGREEMENT
        result.guess shouldBe false
        val wrong = listOf(book("Avengers Assemble"), book("Avengers (2018)", 2))
        EggikuListMatcher(avengers, lines).result(null, wrong) { issues(it, (35..44).toList()) }.selected shouldBe null
        EggikuListMatcher(avengers, lines).result(null, candidates) { issues(it, (35..43).toList()) }.selected shouldBe null
    }

    @Test
    fun conflictingAndDuplicateEditionsAreSettledAndMarked() = runBlocking<Unit> {
        val candidates = listOf(book("Avengers (2013)"), book("Avengers (2013)", 2))
        val conflict = EggikuListMatcher(avengers, lines).result(null, candidates) { issues(it, (35..(43 + it.source.toInt())).toList()) }
        conflict.confidence shouldBe MatchConfidence.CONFLICT
        conflict.selected?.manga shouldBe candidates.first()
        conflict.guess shouldBe true
        val duplicate = EggikuListMatcher(avengers, lines).result(null, candidates) { issues(it, (35..44).toList() + 36) }
        duplicate.confidence shouldBe MatchConfidence.DUPLICATES
        duplicate.selected?.manga shouldBe candidates.first()
        val adjacent = EggikuListMatcher(avengers, lines).result(null, candidates) { issues(it, (35..44).toList()) }
        adjacent.confidence shouldBe MatchConfidence.ADJACENT
        adjacent.selected?.manga shouldBe candidates.first()
    }

    @Test
    fun seriesLengthTellsSameNamedRunsApart() = runBlocking<Unit> {
        val title = "Spider-Woman (2014)"
        val books = listOf(book("Spider-Woman (2015-)"), book("Spider-Woman (2015)", 2), book("Spider-Woman (2015)", 3))
        fun run(line: String) = EggikuListFormat.parse("List: Test\n$title | $line").lines
        suspend fun pick(line: String) = EggikuListMatcher(title, run(line)).result(null, books) { issues(it, (1..(if (it.source == 1L) 17 else 10)).toList()) }
        pick("10 | 10").let {
            it.selected?.manga shouldBe books[1]
            it.guess shouldBe false
        }
        pick("10 | 17").selected?.manga shouldBe books[0]
        // No length given: most sources say ten
        pick("10").let {
            it.selected?.manga shouldBe books[1]
            it.guess shouldBe true
        }
    }

    @Test
    fun farLongerSeriesAreNeverSettled() = runBlocking<Unit> {
        val long = listOf(book("Avengers"))
        val result = EggikuListMatcher(avengers, lines).result(null, long) { issues(it, (1..402).toList()) }
        result.selected shouldBe null
        result.suggestion?.manga shouldBe long.single()
    }

    @Test
    fun repeatedIssuesPickTheOneNamedLikeTheRest() {
        fun chapter(name: String, n: Int) = Chapter.create().copy(name = name, chapterNumber = n.toDouble())
        val run = listOf(chapter("Issue #1", 1), chapter("Issue #1 Director's Cut", 1), chapter("Issue #2", 2), chapter("Secret Wars 1", 1))
        EggikuListFormat.pick(run.filter { it.chapterNumber == 1.0 }, run) shouldBe run.first()
        EggikuListFormat.pick(emptyList(), run) shouldBe null
    }

    @Test
    fun oneShotsAndSpellingVariants() {
        val line = ListLine("Secret Love (2015)", "1", listOf("1"))
        fun covered(label: String, n: Double = -1.0) = EggikuListFormat.options(line, listOf(Chapter.create().copy(name = label, chapterNumber = n))).single().second.size
        covered("One-Shot") shouldBe 1
        covered("Secret Love") shouldBe 1
        covered("Annual #1") shouldBe 0
        covered("TPB") shouldBe 0
        covered("TBD") shouldBe 0
        covered("Issue #2") shouldBe 0
        covered("Issue #0", 0.0) shouldBe 0
        EggikuListFormat.alternateQueries("M.O.D.O.K.: Assassin").contains("MODOK Assassin") shouldBe true
        EggikuListFormat.alternateQueries("Captain Marvel and the Carol Corps").contains("Captain Marvel & the Carol Corps") shouldBe true
        EggikuListFormat.alternateQueries("1602: Witch Hunter Angela").contains("1602 Witch Hunter Angela") shouldBe true
    }

    @Test
    fun unrelatedTitlesNeverTriggerChapterLookups() = runBlocking<Unit> {
        val matcher = EggikuListMatcher(avengers, lines)
        val wrong = listOf("Avengers Assemble (2012) Comic", "New Avengers (2012)", "Avengers (Academy) (2012)")
        matcher.select(wrong.map { book(it) }) { _, _ -> error("Wrong series") } shouldBe null
        val spider = EggikuListMatcher("Spider-Woman (2014)", emptyList())
        spider.compatible("Spider-Man") shouldBe false
        spider.compatible("Spider-Man (2014)") shouldBe false
        spider.compatible("Spider Woman (2014) Comic") shouldBe true
        spider.compatible("Spider-Woman (2015)") shouldBe false
    }

    @Test
    fun fullRunWinsOverShortAndGappedEditions() = runBlocking<Unit> {
        val matcher = EggikuListMatcher(avengers, lines)
        val short = book(avengers)
        val gapped = book(avengers, 2)
        val complete = book("The Avengers Vol. 5 (2012-2015) Comic", 3)
        matcher.select(listOf(short)) { item, _ -> issues(item, (1..39).toList()) } shouldBe null
        val selected = matcher.select(listOf(short, gapped, complete)) { item, _ ->
            when (item) {
                gapped -> issues(item, (1..55).filterNot { it == 41 } + 35)
                complete -> issues(item, (35..44).toList())
                else -> error("Already checked")
            }
        }
        selected?.manga shouldBe complete
        val result = matcher.result(selected, listOf(short, gapped, complete)) { error("Unexpected preview") }
        result.coverage.values.toList() shouldBe listOf(5, 9, 10)
        result.alternatives.first() shouldBe complete
    }

    @Test
    fun completeNeighbouringEditionBeatsAnIncompleteExactOne() = runBlocking<Unit> {
        val matcher = EggikuListMatcher(avengers, lines)
        val choices = listOf(book(avengers), book("Avengers (2013)", 2))
        val selected = matcher.select(choices) { item, _ -> issues(item, (1..20).toList()) }
        val result = matcher.result(selected, choices) { issues(it, (35..44).toList()) }
        result.selected?.manga shouldBe choices.last()
        result.alternatives.first() shouldBe choices.last()
        result.coverage[2L to "/series"] shouldBe 10
    }

    @Test
    fun wholeSeriesAndExplicitNumbersNeedRealChapters() = runBlocking<Unit> {
        val item = book("Armor Wars (2015)")
        val request = EggikuListFormat.parse("List: Test\nArmor Wars (2015) | 0.5,1-2").lines
        val matcher = EggikuListMatcher(item.title, request)
        val half = Chapter.create().copy(chapterNumber = -1.0, name = "Issue #0.5")
        val selected = matcher.select(listOf(item)) { _, _ -> ListMatch(item, issues(item, listOf(1, 2)).chapters + half) }
        selected?.manga shouldBe item
        val whole = EggikuListMatcher(item.title, listOf(ListLine(item.title, "", emptyList())))
        whole.select(listOf(item)) { _, _ -> ListMatch(item, emptyList()) } shouldBe null
        whole.select(listOf(book(item.title, 2))) { candidate, _ -> issues(candidate, listOf(1)) }?.manga?.source shouldBe 2L
    }

    @Test
    fun preservesSeriesIdentifiersAndRejectsChangedDetails() = runBlocking<Unit> {
        EggikuListMatcher("Civil War (2015)", emptyList()).compatible("Civil War II (2015)") shouldBe false
        EggikuListMatcher("Secret Wars (2015)", emptyList()).compatible("Secret Wars 2099 (2015)") shouldBe false
        EggikuListMatcher("Avengers Vol. 5", emptyList()).compatible("Avengers Vol. 4") shouldBe false
        val matcher = EggikuListMatcher(avengers, lines)
        matcher.select(listOf(book(avengers))) { _, _ -> issues(book("Avengers Assemble (2012)"), (35..44).toList()) } shouldBe null
    }
}
// KMK <--
