package mihon.domain.migration

import io.kotest.matchers.shouldBe
import mihon.domain.migration.usecases.EggikuSeriesMove
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryUpdate
import java.util.Date

class EggikuSeriesMoveTest {

    private fun chapter(id: Long, number: Double, read: Boolean = false, page: Long = 0, bookmark: Boolean = false) =
        Chapter.create().copy(id = id, chapterNumber = number, read = read, lastPageRead = page, bookmark = bookmark)

    private fun read(chapter: Long, at: Long, time: Long) =
        chapter to History.create().copy(chapterId = chapter, readAt = Date(at), readDuration = time)

    /** What the history table does with these: dates are replaced, times are added */
    private fun after(start: Map<Long, History>, updates: List<HistoryUpdate>): Map<Long, Pair<Long, Long>> {
        val rows = start.mapValues { (it.value.readAt?.time ?: 0L) to it.value.readDuration }.toMutableMap()
        updates.forEach { rows[it.chapterId] = it.readAt.time to (rows[it.chapterId]?.second ?: 0L) + it.sessionReadDuration }
        return rows
    }

    @Test
    fun `reading any scanlator's copy counts as read`() {
        val old = listOf(chapter(1, 5.0), chapter(2, 5.0, read = true), chapter(3, 6.0, page = 9))
        val new = listOf(chapter(10, 5.0), chapter(11, 6.0), chapter(12, 7.0))
        val updates = EggikuSeriesMove.progress(old, new).associateBy { it.id }
        updates[10]!!.read shouldBe true
        updates[11]!!.lastPageRead shouldBe 9
        updates.keys shouldBe setOf(10L, 11L)
    }

    @Test
    fun `it never takes a read mark away`() {
        EggikuSeriesMove.progress(listOf(chapter(1, 5.0)), listOf(chapter(10, 5.0, read = true, bookmark = true))) shouldBe emptyList()
    }

    @Test
    fun `decimals and shifted numbering still line up`() {
        val old = listOf(chapter(1, 10.1, read = true), chapter(2, 0.0, read = true))
        val new = listOf(chapter(10, 11.1), chapter(11, 1.0))
        EggikuSeriesMove.progress(old, new, offset = 1.0).map { it.id }.toSet() shouldBe setOf(10L, 11L)
    }

    @Test
    fun `reading time is moved, not counted twice`() {
        val old = listOf(chapter(1, 5.0, read = true), chapter(2, 5.0, read = true), chapter(3, 6.0, read = true))
        val new = listOf(chapter(10, 5.0), chapter(11, 5.0), chapter(12, 6.0))
        val before = mapOf(read(1, 100, 60), read(2, 200, 30), read(3, 300, 10))
        val rows = after(before, EggikuSeriesMove.history(old, new, before))
        rows.values.sumOf { it.second } shouldBe 100L
        rows[10] shouldBe (200L to 90L)
        rows[11] shouldBe (200L to 0L)
        rows[12] shouldBe (300L to 10L)
        listOf(1L, 2L, 3L).forEach { rows[it] shouldBe (0L to 0L) }
    }

    @Test
    fun `undoing puts it back`() {
        val old = listOf(chapter(1, 5.0, read = true), chapter(3, 6.0, read = true))
        val new = listOf(chapter(10, 5.0), chapter(12, 6.0))
        val before = mapOf(read(1, 100, 60), read(3, 300, 10))
        val moved = after(before, EggikuSeriesMove.history(old, new, before))
        val history = moved.mapValues { (id, row) -> read(id, row.first, row.second).second }
        val back = after(history, EggikuSeriesMove.history(new, old, history.filterKeys { it >= 10 }))
        back.filterKeys { it < 10 } shouldBe mapOf(1L to (100L to 60L), 3L to (300L to 10L))
        back.values.sumOf { it.second } shouldBe 70L
    }

    @Test
    fun `a copy leaves the old entry's time alone`() {
        val before = mapOf(read(1, 100, 60))
        val rows = after(before, EggikuSeriesMove.history(listOf(chapter(1, 5.0, read = true)), listOf(chapter(10, 5.0)), before, keepOld = true))
        rows shouldBe mapOf(1L to (100L to 60L), 10L to (100L to 0L))
    }
}
