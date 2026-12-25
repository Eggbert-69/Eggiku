package eu.kanade.presentation.watch

import eu.kanade.tachiyomi.data.watch.JfItem
import eu.kanade.tachiyomi.data.watch.JfItems
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException

class WatchPagesTest {

    private fun page(vararg ids: String, total: Int) = JfItems(items = ids.map { JfItem(id = it, name = it) }, totalRecordCount = total)

    private val WatchPages.ids get() = items.map { it.id }

    @Test
    fun `coming back to a list doesn't load it again`() = runTest {
        val pages = WatchPages()
        var calls = 0
        pages.load {
            calls++
            page("a", "b", total = 4)
        }
        pages.load {
            calls++
            page("c", "d", total = 4)
        }
        calls shouldBe 1
        pages.ids shouldBe listOf("a", "b")
    }

    @Test
    fun `a failed page can be tried again from the same spot`() = runTest {
        val pages = WatchPages()
        pages.load { page("a", "b", total = 4) }
        pages.loadMore()
        pages.load { throw IOException("offline") }
        pages.failed shouldBe true
        pages.ids shouldBe listOf("a", "b")
        // Scrolling doesn't hammer the server; the button does the asking
        pages.loadMore()
        pages.loading shouldBe false
        pages.retry()
        pages.load { offset ->
            offset shouldBe 2
            page("c", "d", total = 4)
        }
        pages.failed shouldBe false
        pages.ids shouldBe listOf("a", "b", "c", "d")
    }

    @Test
    fun `refreshing keeps the old list until the new one arrives`() = runTest {
        val pages = WatchPages()
        pages.load { page("a", "b", total = 2) }
        pages.refresh()
        pages.load { throw IOException("offline") }
        pages.ids shouldBe listOf("a", "b")
        pages.refresh()
        pages.load { offset ->
            offset shouldBe 0
            pages.ids shouldBe listOf("a", "b")
            page("new", "a", total = 2)
        }
        pages.ids shouldBe listOf("new", "a")
        pages.refreshing shouldBe false
    }
}
