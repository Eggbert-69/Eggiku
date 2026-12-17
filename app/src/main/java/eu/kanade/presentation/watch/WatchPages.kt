package eu.kanade.presentation.watch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import eu.kanade.tachiyomi.data.watch.JfItem
import eu.kanade.tachiyomi.data.watch.JfItems
import eu.kanade.tachiyomi.data.watch.WatchPageCursor
import kotlinx.coroutines.ensureActive

// KMK -->
internal class WatchPages {
    val items = mutableStateListOf<JfItem>()
    private val cursor = WatchPageCursor()
    var loading by mutableStateOf(true)
        private set
    var request by mutableIntStateOf(0)
        private set

    fun loadMore() {
        if (loading || !cursor.hasMore) return
        loading = true
        request++
    }

    suspend fun load(fetch: suspend (Int) -> JfItems) {
        // A fully filtered page has no last tile to trigger another load.
        do {
            val result = runCatching { fetch(cursor.offset) }
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val page = result.getOrNull() ?: break
            val visible = cursor.accept(page)
            items.addAll(visible)
        } while (visible.isEmpty() && cursor.hasMore)
        loading = false
    }
}

@Composable
internal fun rememberWatchPages(key: String, sort: Any, fetch: suspend (Int) -> JfItems): WatchPages {
    val pages = remember(key, sort) { WatchPages() }
    // Sort changes dispose the previous request and start with a fresh cursor.
    LaunchedEffect(pages, pages.request) { pages.load(fetch) }
    return pages
}
// KMK <--
