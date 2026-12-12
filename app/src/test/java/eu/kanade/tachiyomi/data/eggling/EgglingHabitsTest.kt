package eu.kanade.tachiyomi.data.eggling

import eu.kanade.tachiyomi.data.stats.EggikuReadingLog.DayStats
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.LocalDate

// KMK -->
class EgglingHabitsTest {

    /** A Wednesday */
    private val today = LocalDate.of(2026, 12, 9)

    private fun facts(vararg days: Pair<Long, DayStats>) =
        EgglingHabits.Facts(today, days.associate { (ago, stats) -> today.minusDays(ago) to stats })

    private fun day(chapters: Int = 1, hour: Int = 15, seconds: Long = 600) =
        DayStats(chapters = chapters, seconds = seconds, hours = mapOf(hour to seconds))

    @Test
    fun `no reading earns nothing`() {
        EgglingHabits.met(facts()).shouldBeEmpty()
        EgglingHabits.genre(emptyList()) shouldBe null
        EgglingHabits.pick(emptySet(), null, today) shouldBe null
    }

    @Test
    fun `genre needs enough chapters and a clear favourite`() {
        val horror = listOf("Horror", "Drama")
        val romance = listOf("Romance")
        EgglingHabits.genre(List(4) { horror }) shouldBe null
        EgglingHabits.genre(List(5) { horror }) shouldBe EgglingForm.HORROR
        EgglingHabits.genre(List(3) { horror } + List(7) { romance }) shouldBe EgglingForm.ROMANCE
        EgglingHabits.genre(List(3) { horror } + List(7) { listOf("Doujinshi") }) shouldBe null
    }

    @Test
    fun `narrower genre wins a tie`() {
        EgglingHabits.genre(List(6) { listOf("Action", "Fantasy", "Sports") }) shouldBe EgglingForm.SPORTS
    }

    @Test
    fun `coming back after two weeks away`() {
        EgglingHabits.met(facts(0L to day(), 14L to day())) shouldContain EgglingForm.BACK_AFTER_BREAK
        EgglingHabits.met(facts(0L to day(), 13L to day())) shouldNotContain EgglingForm.BACK_AFTER_BREAK
        EgglingHabits.met(facts(0L to day())) shouldNotContain EgglingForm.BACK_AFTER_BREAK
    }

    @Test
    fun `bingeing counts today and yesterday`() {
        EgglingHabits.met(facts(1L to day(chapters = 30))) shouldContain EgglingForm.BINGE_READER
        EgglingHabits.met(facts(2L to day(chapters = 30))) shouldNotContain EgglingForm.BINGE_READER
        EgglingHabits.met(facts(0L to day(chapters = 29))) shouldNotContain EgglingForm.BINGE_READER
    }

    @Test
    fun `thirty day streak`() {
        val days = (0L until 30L).map { it to day() }.toTypedArray()
        EgglingHabits.met(facts(*days)) shouldContain EgglingForm.STREAK_KEEPER
        EgglingHabits.met(facts(*days.drop(1).toTypedArray())) shouldNotContain EgglingForm.STREAK_KEEPER
    }

    @Test
    fun `time of day needs three hours of reading`() {
        EgglingHabits.met(facts(1L to day(hour = 0, seconds = 11_000))) shouldContain EgglingForm.NIGHT_READER
        EgglingHabits.met(facts(1L to day(hour = 6, seconds = 11_000))) shouldContain EgglingForm.EARLY_BIRD
        EgglingHabits.met(facts(1L to day(hour = 0, seconds = 3_600))) shouldNotContain EgglingForm.NIGHT_READER
        EgglingHabits.met(facts(1L to day(hour = 4, seconds = 11_000))) shouldNotContain EgglingForm.NIGHT_READER
    }

    @Test
    fun `weekend reading`() {
        // Three and four days before the Wednesday
        val weekend = arrayOf(3L to day(seconds = 6_000), 4L to day(seconds = 6_000))
        EgglingHabits.met(facts(*weekend)) shouldContain EgglingForm.WEEKEND_READER
        EgglingHabits.met(facts(*weekend, 1L to day(seconds = 12_000))) shouldNotContain EgglingForm.WEEKEND_READER
    }

    @Test
    fun `library and download habits`() {
        val facts = EgglingHabits.Facts(
            today = today,
            chapterTimes = List(10) { 12 * 60 * 1000L },
            newSeries = 5,
            caughtUp = 3,
            finished = 10,
            saved = 100,
            rereading = true,
        )
        EgglingHabits.met(facts).sorted().shouldContainExactly(
            EgglingForm.SERIES_HOPPER,
            EgglingForm.RE_READER,
            EgglingForm.SLOW_READER,
            EgglingForm.CLIFFHANGER,
            EgglingForm.COMPLETIONIST,
            EgglingForm.HOARDER,
        )
    }

    @Test
    fun `something that just happened shows first, the rest take turns`() {
        val ongoing = setOf(EgglingForm.HOARDER)
        EgglingHabits.pick(ongoing + EgglingForm.BINGE_READER, EgglingForm.HORROR, today) shouldBe
            EgglingForm.BINGE_READER
        val shown = (0L..1L).map { EgglingHabits.pick(ongoing, EgglingForm.HORROR, today.plusDays(it)) }.toSet()
        shown shouldBe setOf(EgglingForm.HORROR, EgglingForm.HOARDER)
    }
}
// KMK <--
