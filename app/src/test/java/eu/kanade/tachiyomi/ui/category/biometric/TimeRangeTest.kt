package eu.kanade.tachiyomi.ui.category.biometric

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class TimeRangeTest {

    private val night = TimeRange(22.hours, 7.hours)
    private val school = TimeRange(8.hours, 15.hours)

    @Test
    fun `a range past midnight locks on both sides of it`() {
        listOf(22.hours, 23.hours + 30.minutes, 0.hours, 6.hours, 7.hours).forEach { (it in night) shouldBe true }
        listOf(7.hours + 1.minutes, 12.hours, 21.hours).forEach { (it in night) shouldBe false }
        night.minutes().sumOf { it.last - it.first } shouldBe 9 * 60
        TimeRange(22.hours, 0.hours).minutes().sumOf { it.last - it.first } shouldBe 2 * 60
    }

    @Test
    fun `a daytime range works like before`() {
        (12.hours in school) shouldBe true
        (7.hours in school) shouldBe false
        school.minutes().sumOf { it.last - it.first } shouldBe 7 * 60
    }

    @Test
    fun `overlaps are caught however they lie`() {
        school.conflictsWith(night) shouldBe false
        school.conflictsWith(TimeRange(14.hours, 16.hours)) shouldBe true
        // One around the other, both ways
        school.conflictsWith(TimeRange(9.hours, 10.hours)) shouldBe true
        TimeRange(9.hours, 10.hours).conflictsWith(school) shouldBe true
        night.conflictsWith(TimeRange(1.hours, 2.hours)) shouldBe true
        TimeRange(6.hours, 9.hours).conflictsWith(night) shouldBe true
    }
}
