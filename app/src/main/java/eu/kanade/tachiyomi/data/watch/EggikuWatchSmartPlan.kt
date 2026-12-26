package eu.kanade.tachiyomi.data.watch

// KMK -->

/** Decides which episodes EggFlix smart downloads fetch and clear. No Android or network in here, so it can be tested. */
object EggikuWatchSmartPlan {

    /** An episode smart downloads fetched, with its file size and when it was asked for */
    data class Entry(val id: String, val bytes: Long, val at: Long) {
        override fun toString() = "$id:$bytes:$at"

        companion object {
            fun parse(text: String): Entry? {
                val parts = text.split(':')
                return Entry(
                    id = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return null,
                    bytes = parts.getOrNull(1)?.toLongOrNull() ?: return null,
                    at = parts.getOrNull(2)?.toLongOrNull() ?: return null,
                )
            }
        }
    }

    data class Pick(val item: JfItem, val bytes: Long)

    /**
     * What to download, given each show's next unwatched episodes in order. Every show gets its next
     * episode before any show gets a second one. A show stops at the first episode that doesn't fit,
     * so it never ends up with a gap.
     */
    fun choose(shows: List<List<JfItem>>, onPhone: Set<String>, skipped: Set<String>, budget: Long): List<Pick> {
        val picks = mutableListOf<Pick>()
        val stopped = mutableSetOf<Int>()
        var left = budget
        for (position in 0 until (shows.maxOfOrNull { it.size } ?: 0)) {
            shows.forEachIndexed { show, episodes ->
                val item = episodes.getOrNull(position) ?: return@forEachIndexed
                if (show in stopped || item.id in onPhone || item.id in skipped) return@forEachIndexed
                val bytes = sizeOf(item)
                if (bytes > left) {
                    stopped += show
                } else {
                    left -= bytes
                    picks += Pick(item, bytes)
                }
            }
        }
        return picks
    }

    /** Room left for new downloads: under the user's limit, and never into the phone's last [KEEP_FREE] */
    fun budget(limit: Long, used: Long, free: Long, stillComing: Long): Long =
        minOf(limit - used, free - stillComing - KEEP_FREE).coerceAtLeast(0L)

    /** Unwatched for a month and no longer among the next episodes of anything being watched */
    fun isStale(entry: Entry, wanted: Set<String>, now: Long): Boolean =
        entry.id !in wanted && now - entry.at > STALE_AFTER_MS

    /** Close enough to the end to count as watched, the same 90% the server uses */
    fun isFinished(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0 && positionMs >= durationMs * 9 / 10

    private fun sizeOf(item: JfItem): Long =
        item.mediaSources.firstOrNull()?.size?.takeIf { it > 0 } ?: UNKNOWN_SIZE

    const val GB = 1_000_000_000L
    const val KEEP_FREE = 10 * GB
    const val UNKNOWN_SIZE = 4 * GB
    const val STALE_AFTER_MS = 30L * 24 * 60 * 60 * 1000
}
// KMK <--
