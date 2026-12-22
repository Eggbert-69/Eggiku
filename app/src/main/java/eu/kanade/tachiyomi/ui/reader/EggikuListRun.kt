// KMK -->
package eu.kanade.tachiyomi.ui.reader

import eu.kanade.tachiyomi.ui.library.EggikuLists
import eu.kanade.tachiyomi.ui.reader.loader.ChapterLoader
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import exh.metadata.metadata.RaisedSearchMetadata
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.data.Queue
import tachiyomi.domain.manga.model.Manga
import java.util.concurrent.ConcurrentHashMap

/**
 * A reading list open in the reader. Issues from different series and sources sit side by side in
 * one reader, so moving on to the next series is an ordinary page turn.
 */
internal class EggikuListRun(
    val listId: Long,
    private val ahead: Int,
    val rows: List<Queue>,
    start: Int,
) {
    /** Everything the reader normally keeps for its one series */
    class Series(
        val manga: Manga,
        val merged: Map<Long, Manga>?,
        val meta: RaisedSearchMetadata?,
        val incognito: Boolean,
        val loader: ChapterLoader,
    )

    class Entry(val index: Int, val row: Queue, val series: Series, val chapter: ReaderChapter)

    @Volatile
    var index = start
        private set

    private val mutex = Mutex()
    private val series = mutableMapOf<Long, Series?>()
    private val entries = ConcurrentHashMap<Int, Entry>()
    private var fetchedFrom = -1

    val current get() = entries[index]
    val chapters get() = entries.values.sortedBy { it.index }.map { it.chapter }

    // The same issue can be in a list twice, so chapters are told apart by instance
    fun entryOf(chapter: ReaderChapter) = entries.values.firstOrNull { it.chapter === chapter }

    suspend fun entry(at: Int, build: suspend (Queue, Series) -> ReaderChapter?, open: suspend (Long) -> Series?): Entry? = mutex.withLock {
        entries[at]?.let { return@withLock it }
        val row = rows.getOrNull(at) ?: return@withLock null
        val mangaId = row.manga_id ?: return@withLock null
        if (row.chapter_id == null) return@withLock null
        val home = series.getOrPut(mangaId) { open(mangaId) } ?: return@withLock null
        val chapter = build(row, home) ?: return@withLock null
        Entry(at, row, home, chapter).also { entries[at] = it }
    }

    /** Issues between the open one and [next] that no source had */
    fun skippedBefore(next: Entry): Int =
        if (next.index <= index) 0 else rows.subList(index + 1, next.index).count { it.chapter_id == null && it.finished == 0L }

    // Paging back lands on the last page. That alone doesn't mean the issue was read.
    private var shown: Entry? = null
    private var fromEnd: Entry? = null

    /** The issue whose last page is on screen, counting both halves of a double page */
    val ended = MutableStateFlow<Entry?>(null)

    fun onPage(entry: Entry, atEnd: Boolean) {
        ended.value = entry.takeIf { atEnd }
        val previous = shown
        if (previous !== entry) {
            fromEnd = entry.takeIf { previous != null && entry.index < previous.index && atEnd }
            shown = entry
        } else if (!atEnd) {
            fromEnd = null
        }
    }

    fun onlyPeeked(entry: Entry) = fromEnd === entry

    fun activate(entry: Entry) {
        index = entry.index
    }

    suspend fun downloadAhead() {
        if (ahead <= 0 || fetchedFrom == index || !EggikuLists.canPrefetch()) return
        fetchedFrom = index
        EggikuLists.download(rows.drop(index + 1).filter { it.chapter_id != null && it.finished == 0L }.take(ahead), true)
    }
}
// KMK <--
