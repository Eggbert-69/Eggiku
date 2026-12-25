package eu.kanade.tachiyomi.ui.manga.track

import eu.kanade.tachiyomi.data.track.Tracker
import eu.kanade.tachiyomi.data.track.model.TrackSearch
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.toImmutableList
import org.junit.jupiter.api.Test
import tachiyomi.domain.track.model.Track

class EggikuTrackMathTest {

    @Test
    fun `chapters step in whole numbers and stay in range`() {
        steppedChapter(48.0, 1, 112) shouldBe 49
        steppedChapter(48.0, -1, 112) shouldBe 47
        steppedChapter(10.5, 1, 112) shouldBe 11
        steppedChapter(10.5, -1, 112) shouldBe 10
        steppedChapter(0.0, -1, 112) shouldBe 0
        steppedChapter(112.0, 1, 112) shouldBe 112
        // No total known, or already past an old total
        steppedChapter(300.0, 1, 0) shouldBe 301
        steppedChapter(115.0, 1, 112) shouldBe 115
        steppedChapter(115.0, -1, 112) shouldBe 114
    }

    private val track = Track(1, 1, 1, 1, null, "T", 0.0, 0, 0, 0.0, "", 0, 0, false)

    private fun tracker(scores: List<String>, toScore: (Int) -> Double, toTen: (Double) -> Double) = mockk<Tracker> {
        every { getScoreList() } returns scores.toImmutableList()
        every { indexToScore(any()) } answers { toScore(firstArg()) }
        every { get10PointScore(any()) } answers { toTen(firstArg<Track>().score) }
    }

    @Test
    fun `a score lands on the closest step of another scale`() {
        val stars = tracker((0..5).map { "$it ★" }, { if (it == 0) 0.0 else it * 20.0 - 10 }, { it / 10 })
        nearestScore(stars, track, 8.0) shouldBe "4 ★"
        nearestScore(stars, track, 10.0) shouldBe "5 ★"
        nearestScore(stars, track, 0.0) shouldBe "0 ★"
        // Never rounds a real score down to "no score"
        nearestScore(stars, track, 0.2) shouldBe "1 ★"
        val hundred = tracker((0..100).map { "$it" }, { it.toDouble() }, { it / 10 })
        nearestScore(hundred, track, 8.5) shouldBe "85"
        nearestScore(tracker(emptyList(), { 0.0 }, { it }), track, 5.0) shouldBe null
    }

    private fun result(name: String, chapters: Long = 0, type: String = "manga", vararg people: String) = TrackSearch().apply {
        title = name
        total_chapters = chapters
        publishing_type = type
        authors = people.toList()
        tracking_url = "https://t/$name/$type"
        remote_id = (name + type).hashCode().toLong()
    }

    @Test
    fun `finds the series among lookalikes`() {
        val novel = result("Salt & Lanterns", 0, "Light Novel", "Mori, Aya")
        val spinOff = result("Salt and Lanterns: Harbor Days", 14, "manga", "Mori Aya")
        val right = result("Salt & Lanterns!", 112, "manga", "Mori, Aya")
        val best = TrackMatch.best(listOf(novel, spinOff, right), listOf("Salt & Lanterns"), "Aya Mori", 110.0)!!
        best.result shouldBe right
        best shouldBe TrackMatch(right, sameTitle = true, sameAuthor = true, chaptersFit = true)
        best.sure shouldBe true
    }

    @Test
    fun `says nothing when nothing really fits`() {
        TrackMatch.best(listOf(result("Something Else", 40)), listOf("Salt & Lanterns"), "Aya Mori", 41.0) shouldBe null
        TrackMatch.best(emptyList(), listOf("Salt & Lanterns"), null, 0.0) shouldBe null
        // The same name alone comes first, but isn't picked for you
        TrackMatch.best(listOf(result("Salt & Lanterns", 9)), listOf("Salt & Lanterns"), null, 110.0)!!.sure shouldBe false
    }
}
