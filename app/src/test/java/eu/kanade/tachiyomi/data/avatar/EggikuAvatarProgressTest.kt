package eu.kanade.tachiyomi.data.avatar

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

// KMK -->
class EggikuAvatarProgressTest {

    @Test
    fun `twenty chapters earn one egg point worth of XP`() {
        val readingXp = EggikuAvatarProgress.xpForChapters(20)
        readingXp shouldBe EggikuRankTree.XP_PER_POINT
        EggikuAvatarProgress(mapOf("chapters" to 1), setOf("badge"), readingXp = readingXp).xp shouldBe 75
    }

    @Test
    fun `XP ignores negative inputs and caps at the integer limit`() {
        EggikuAvatarProgress.xpForChapters(Long.MIN_VALUE) shouldBe 0
        EggikuAvatarProgress.xpForChapters(Long.MAX_VALUE) shouldBe Int.MAX_VALUE
        EggikuAvatarProgress(mapOf("chapters" to -1), emptySet(), readingXp = -1).xp shouldBe 0
        EggikuAvatarProgress(mapOf("chapters" to Int.MAX_VALUE), emptySet(), readingXp = 40).xp shouldBe Int.MAX_VALUE
    }
}
// KMK <--
