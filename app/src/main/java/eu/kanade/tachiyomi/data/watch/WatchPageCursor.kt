package eu.kanade.tachiyomi.data.watch

// KMK -->
/** Jellyfin offsets count raw rows, including duplicates and 3D entries hidden on the phone. */
internal class WatchPageCursor {
    private val seen = hashSetOf<String>()
    var offset = 0
        private set
    var hasMore = true
        private set

    fun accept(page: JfItems): List<JfItem> {
        offset += page.items.size
        hasMore = page.items.isNotEmpty() && offset < page.totalRecordCount
        return page.items.filter { !it.is3D && seen.add(it.id) }
    }
}
// KMK <--
