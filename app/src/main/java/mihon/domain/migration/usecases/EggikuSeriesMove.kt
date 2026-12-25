package mihon.domain.migration.usecases

import eu.kanade.tachiyomi.data.cook.EggikuCookTimer
import eu.kanade.tachiyomi.data.music.EggikuMusicPreferences
import eu.kanade.tachiyomi.data.rating.EggikuRatings
import eu.kanade.tachiyomi.data.shelves.EggikuShelves
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog
import eu.kanade.tachiyomi.data.tags.EggikuTags
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryUpdate
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.Date
import kotlin.math.roundToLong

// KMK -->
/**
 * Eggiku: what goes along when one entry takes over from another: a migration, undoing one, or merging
 * duplicates. Chapters are matched by number; [Chapter.chapterNumber] on the old side plus an offset.
 */
object EggikuSeriesMove {

    /** Chapter numbers are decimals (10.1 + 1 isn't always 11.1), so they're compared to a thousandth */
    fun key(number: Double): Long = (number * 1000).roundToLong()

    /** What the old entry knows about one chapter. Several scanlators can have it; reading any of them counts. */
    data class Carried(val copies: List<Chapter>) {
        val read: Boolean get() = copies.any { it.read }
        val bookmark: Boolean get() = copies.any { it.bookmark }
        val lastPageRead: Long get() = copies.maxOf { it.lastPageRead }
        val dateFetch: Long get() = copies.minOf { it.dateFetch }
    }

    fun carried(from: List<Chapter>, offset: Double = 0.0): Map<Long, Carried> = from
        .filter { it.isRecognizedNumber }
        .groupBy { key(it.chapterNumber + offset) }
        .mapValues { Carried(it.value) }

    /** Read marks, bookmarks and pages [to] is missing. Never takes any away. */
    fun progress(from: List<Chapter>, to: List<Chapter>, offset: Double = 0.0): List<ChapterUpdate> {
        val known = carried(from, offset)
        return to.filter { it.isRecognizedNumber }.mapNotNull { chapter ->
            val old = known[key(chapter.chapterNumber)] ?: return@mapNotNull null
            val read = chapter.read || old.read
            val bookmark = chapter.bookmark || old.bookmark
            val page = if (read) chapter.lastPageRead else maxOf(chapter.lastPageRead, old.lastPageRead)
            if (read == chapter.read && bookmark == chapter.bookmark && page == chapter.lastPageRead) return@mapNotNull null
            ChapterUpdate(id = chapter.id, read = read, bookmark = bookmark, lastPageRead = page)
        }
    }

    /**
     * Moves when chapters were read, and for how long. The time is moved, not copied: it used to be counted once for
     * the old entry and again for the new one (and again for every scanlator), so your total grew with each migration.
     * With [keepOld] the old entry stays in use, so it keeps its time and only the dates are copied.
     */
    fun history(
        from: List<Chapter>,
        to: List<Chapter>,
        history: Map<Long, History>,
        offset: Double = 0.0,
        keepOld: Boolean = false,
    ): List<HistoryUpdate> {
        val known = carried(from, offset)
        return to.filter { it.isRecognizedNumber }.groupBy { key(it.chapterNumber) }.flatMap { (number, copies) ->
            val entries = known[number]?.copies.orEmpty().mapNotNull { history[it.id] }
            val readAt = entries.mapNotNull { it.readAt }.maxOrNull()?.takeIf { it.time > 0L } ?: return@flatMap emptyList()
            val time = if (keepOld) 0L else entries.sumOf { it.readDuration }
            val arrived = copies.mapIndexed { i, chapter -> HistoryUpdate(chapter.id, readAt, if (i == 0) time else 0L) }
            val left = if (keepOld) emptyList() else entries.map { HistoryUpdate(it.chapterId, Date(0), -it.readDuration) }
            arrived + left
        }
    }

    /** Your rating, tags, dropped and waiting lists, Universe links, playlist, cook timer and recap counts */
    fun extras(fromId: Long, toId: Long, keepOld: Boolean = false) {
        EggikuRatings.move(fromId, toId)
        EggikuTags.move(fromId, toId)
        val music = Injekt.get<EggikuMusicPreferences>()
        val playlist = music.seriesPlaylist(fromId).get()
        if (playlist.isNotBlank() && music.seriesPlaylist(toId).get().isBlank()) {
            music.seriesPlaylist(toId).set(playlist)
            music.seriesAutoStart(toId).set(music.seriesAutoStart(fromId).get())
        }
        if (keepOld) return
        EggikuShelves.move(fromId, toId)
        EggikuCookTimer.move(fromId, toId)
        EggikuReadingLog.moveSeries(fromId, toId)
    }
}
// KMK <--
