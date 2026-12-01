package eu.kanade.tachiyomi.ui.history

import eu.kanade.tachiyomi.util.lang.toLocalDate
import tachiyomi.data.DatabaseHandler
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate

// KMK -->
/**
 * Eggiku: every chapter you've read, for History's chapter counts, the per-series dropdown and the
 * daily totals on the date headings. Android keeps one read time per chapter (the latest) and the
 * total time spent on it across every read.
 */
object EggikuHistoryReads {

    data class ReadLine(
        val mangaId: Long,
        val chapterId: Long,
        val chapterNumber: Double,
        val chapterName: String,
        /** When it was last read, epoch millis */
        val at: Long,
        /** Time spent on it, across every read, in millis */
        val timeMs: Long,
    ) {
        val day: LocalDate get() = at.toLocalDate()
    }

    data class DayTotal(val chapters: Int, val timeMs: Long)

    data class Reads(
        /** Per series, newest first */
        val bySeries: Map<Long, List<ReadLine>> = emptyMap(),
        /** Per calendar day, the same days History groups by */
        val byDay: Map<LocalDate, DayTotal> = emptyMap(),
    ) {
        fun countOn(mangaId: Long, day: LocalDate): Int = bySeries[mangaId]?.count { it.day == day } ?: 0
    }

    suspend fun load(): Reads {
        val lines = Injekt.get<DatabaseHandler>().awaitList {
            historyQueries.eggikuReadChapters { mangaId, chapterId, number, name, lastRead, timeRead ->
                ReadLine(mangaId, chapterId, number, name, lastRead?.time ?: 0L, timeRead)
            }
        }.filter { it.at > 0 }
        val byDay = lines.groupBy { it.day }
            .mapValues { (_, day) -> DayTotal(day.size, day.sumOf { it.timeMs }) }
        return Reads(bySeries = lines.groupBy { it.mangaId }, byDay = byDay)
    }
}
// KMK <--
