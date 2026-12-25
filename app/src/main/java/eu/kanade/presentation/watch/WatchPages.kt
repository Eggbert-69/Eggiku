package eu.kanade.presentation.watch

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cafe.adriel.voyager.core.model.ScreenModel
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import eu.kanade.tachiyomi.data.watch.JfItem
import eu.kanade.tachiyomi.data.watch.JfItems
import eu.kanade.tachiyomi.data.watch.WatchPageCursor
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/** One endless list. It outlives the screen showing it, so coming back from a movie keeps your place. */
internal class WatchPages {
    val items = mutableStateListOf<JfItem>()
    val grid = LazyGridState()
    private var cursor = WatchPageCursor()
    var loading by mutableStateOf(true)
        private set

    /** Pulled down for a fresh list; the old one stays up until the new one arrives */
    var refreshing by mutableStateOf(false)
        private set

    /** The last page didn't arrive. It isn't tried again by itself. */
    var failed by mutableStateOf(false)
        private set
    var request by mutableIntStateOf(0)
        private set

    fun loadMore() {
        if (loading || failed || !cursor.hasMore) return
        loading = true
        request++
    }

    fun retry() {
        if (loading) return
        failed = false
        loading = true
        request++
    }

    fun refresh() {
        if (refreshing) return
        refreshing = true
        failed = false
        loading = true
        request++
    }

    suspend fun load(fetch: suspend (Int) -> JfItems) {
        // Back on this screen with nothing left to do
        if (!loading) return
        val source = if (refreshing) WatchPageCursor() else cursor
        // A fully filtered page has no last tile to trigger another load.
        do {
            val result = runCatching { fetch(source.offset) }
            currentCoroutineContext().ensureActive()
            val page = result.getOrNull()
            if (page == null) {
                failed = true
                break
            }
            val visible = source.accept(page)
            if (source !== cursor) {
                cursor = source
                items.clear()
            }
            items.addAll(visible)
        } while (visible.isEmpty() && source.hasMore)
        loading = false
        refreshing = false
    }

    /** Watched marks and progress may have changed on a title's own page */
    fun freshen(known: (String) -> JfItem?) {
        for (i in items.indices) {
            val data = known(items[i].id)?.userData ?: continue
            if (data != items[i].userData) items[i] = items[i].copy(userData = data)
        }
    }
}

/** Keeps a screen's lists while it's in the back stack */
internal class WatchPagesModel : ScreenModel {
    val lists = mutableMapOf<String, WatchPages>()
}

@Composable
internal fun rememberWatchPages(
    lists: MutableMap<String, WatchPages>,
    key: String,
    sort: Any,
    fetch: suspend (Int) -> JfItems,
): WatchPages {
    val jellyfin = rememberJellyfin()
    // Another account sees other things
    val account = remember { Injekt.get<EggikuWatchPreferences>().userId().get() }
    val pages = remember(lists, key, sort, account) { lists.getOrPut("$account|$key|$sort") { WatchPages() } }
    // Sort changes dispose the previous request and start with a fresh cursor.
    LaunchedEffect(pages, pages.request) { pages.load(fetch) }
    LaunchedEffect(pages) { pages.freshen(jellyfin::cachedItem) }
    return pages
}
// KMK <--
