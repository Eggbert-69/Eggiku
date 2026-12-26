package eu.kanade.tachiyomi.data.watch

import eu.kanade.tachiyomi.data.watch.EggikuWatchSmartPlan.Entry
import eu.kanade.tachiyomi.data.watch.EggikuWatchSmartPlan.GB
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// KMK -->
class EggikuWatchSmartPlanTest {
    private fun episode(id: String, gb: Long? = 2) =
        JfItem(id, type = "Episode", mediaSources = listOf(JfMediaSource(id, size = gb?.let { it * GB })))

    private fun choose(
        vararg shows: List<JfItem>,
        budget: Long = 100,
        onPhone: Set<String> = emptySet(),
        skipped: Set<String> = emptySet(),
    ) = EggikuWatchSmartPlan.choose(shows.toList(), onPhone, skipped, budget * GB).map { it.item.id }

    @Test
    fun `every show gets its next episode before any gets a second`() {
        val a = listOf(episode("a1"), episode("a2"))
        val b = listOf(episode("b1"), episode("b2"))
        assertEquals(listOf("a1", "b1", "a2", "b2"), choose(a, b))
        assertEquals(listOf("a1", "b1"), choose(a, b, budget = 5))
    }

    @Test
    fun `a show stops at an episode that does not fit instead of leaving a gap`() {
        val a = listOf(episode("a1"), episode("a2", gb = 50), episode("a3"))
        val b = listOf(episode("b1"), episode("b2"), episode("b3"))
        assertEquals(listOf("a1", "b1", "b2", "b3"), choose(a, b, budget = 10))
    }

    @Test
    fun `episodes on the phone or removed by hand are left out`() {
        val a = listOf(episode("a1"), episode("a2"), episode("a3"))
        assertEquals(listOf("a3"), choose(a, onPhone = setOf("a1"), skipped = setOf("a2"), budget = 2))
    }

    @Test
    fun `an unknown size is counted as a big file`() {
        assertEquals(emptyList<String>(), choose(listOf(episode("a1", gb = null)), budget = 3))
        assertEquals(listOf("a1"), choose(listOf(episode("a1", gb = null)), budget = 4))
    }

    @Test
    fun `nothing to watch means nothing to download`() {
        assertEquals(emptyList<String>(), choose())
        assertEquals(emptyList<String>(), choose(emptyList()))
    }

    @Test
    fun `the budget respects the limit, the free space and downloads still running`() {
        assertEquals(15 * GB, EggikuWatchSmartPlan.budget(25 * GB, 10 * GB, 200 * GB, 0))
        assertEquals(5 * GB, EggikuWatchSmartPlan.budget(25 * GB, 4 * GB, 19 * GB, 4 * GB))
        assertEquals(0L, EggikuWatchSmartPlan.budget(25 * GB, 30 * GB, 200 * GB, 0))
        assertEquals(0L, EggikuWatchSmartPlan.budget(25 * GB, 0, 5 * GB, 0))
    }

    @Test
    fun `only old episodes nobody is about to watch are stale`() {
        val entry = Entry("a1", GB, at = 0)
        val later = EggikuWatchSmartPlan.STALE_AFTER_MS + 1
        assertTrue(EggikuWatchSmartPlan.isStale(entry, emptySet(), later))
        assertFalse(EggikuWatchSmartPlan.isStale(entry, setOf("a1"), later))
        assertFalse(EggikuWatchSmartPlan.isStale(entry, emptySet(), later - 1))
    }

    @Test
    fun `finished means the last tenth`() {
        assertTrue(EggikuWatchSmartPlan.isFinished(90, 100))
        assertFalse(EggikuWatchSmartPlan.isFinished(89, 100))
        assertFalse(EggikuWatchSmartPlan.isFinished(10, 0))
        // ExoPlayer's "unknown length" is a large negative number
        assertFalse(EggikuWatchSmartPlan.isFinished(10, Long.MIN_VALUE + 1))
    }

    @Test
    fun `records survive being saved and broken ones are dropped`() {
        val entry = Entry("abc123", 3 * GB, 1_700_000_000_000)
        assertEquals(entry, Entry.parse(entry.toString()))
        assertNull(Entry.parse(""))
        assertNull(Entry.parse("abc123"))
        assertNull(Entry.parse("abc123:x:1"))
    }
}
// KMK <--
