package eu.kanade.tachiyomi.ui.reader.eggiku

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

// KMK -->
class EggikuReadTimerTest {

    private val timer = EggikuReadTimer { 30_000L }

    @Test
    fun `seven minutes with regular scrolling all count`() {
        timer.start(1L, now = 0L)
        for (second in 20L..420L step 20L) timer.ping(second * 1_000)
        timer.stop(now = 420_000L) shouldBe EggikuReadTimer.Stretch(1L, 420_000L)
    }

    @Test
    fun `an untouched screen counts thirty seconds and then pauses`() {
        timer.start(now = 0L)
        timer.ping(10_000L)
        timer.peek(now = 600_000L).ms shouldBe 40_000L
        // Scrolling again picks it back up
        timer.ping(600_000L)
        timer.stop(now = 605_000L).ms shouldBe 45_000L
    }

    @Test
    fun `stopping twice does not count twice or touch the next chapter`() {
        timer.start(1L, now = 0L)
        timer.stop(now = 5_000L).ms shouldBe 5_000L
        timer.stop(now = 9_000L).ms shouldBe 0L
        timer.start(2L, now = 10_000L)
        timer.stop(now = 12_000L) shouldBe EggikuReadTimer.Stretch(2L, 2_000L)
    }

    @Test
    fun `no limit never pauses`() {
        val endless = EggikuReadTimer { 0L }
        endless.start(now = 0L)
        endless.stop(now = 3_600_000L).ms shouldBe 3_600_000L
    }
}
// KMK <--
