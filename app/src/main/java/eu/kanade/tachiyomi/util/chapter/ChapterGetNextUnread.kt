package eu.kanade.tachiyomi.util.chapter

import eu.kanade.domain.chapter.model.applyFilters
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.ui.manga.ChapterList
import exh.source.isEhBasedManga
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.manga.model.Manga
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Gets next unread chapter with filters and sorting applied
 */
fun List<Chapter>.getNextUnread(
    manga: Manga,
    downloadManager: DownloadManager,
    // SY -->
    mergedManga: Map<Long, Manga>,
    // SY <--
): Chapter? {
    return applyFilters(manga, downloadManager/* SY --> */, mergedManga/* SY <-- */).let { chapters ->
        // SY -->
        if (manga.isEhBasedManga()) {
            return@let if (manga.sortDescending()) {
                chapters.firstOrNull()?.takeUnless { it.read }
            } else {
                chapters.lastOrNull()?.takeUnless { it.read }
            }
        }
        // SY <--
        if (manga.sortDescending()) {
            chapters.findLast { !it.read }
        } else {
            chapters.find { !it.read }
        }
    }
}

/**
 * Gets next unread chapter with filters and sorting applied
 */
fun List<ChapterList.Item>.getNextUnread(manga: Manga): Chapter? {
    return applyFilters(manga).let { chapters ->
        // SY -->
        if (manga.isEhBasedManga()) {
            return@let if (manga.sortDescending()) {
                chapters.firstOrNull()?.takeUnless { it.chapter.read }
            } else {
                chapters.lastOrNull()?.takeUnless { it.chapter.read }
            }
        }
        // SY <--
        if (manga.sortDescending()) {
            chapters.findLast { !it.chapter.read }
        } else {
            chapters.find { !it.chapter.read }
        }
    }?.chapter
}

// KMK -->
/**
 * Eggiku Resume: picks up from the last chapter you actually read instead of the first unread one,
 * so a chapter you skimmed or skipped long ago (or one a reread marked unread) doesn't pull you back.
 * [readingOrder] is the chapters as you read them, first to last. If you didn't finish [lastReadId]
 * it's reopened; otherwise the next unread chapter after it. With no reading history it's the first
 * unread chapter, as before.
 */
fun eggikuResumeChapter(readingOrder: List<Chapter>, lastReadId: Long?): Chapter? {
    val at = lastReadId?.let { id -> readingOrder.indexOfFirst { it.id == id } } ?: -1
    if (at < 0) return readingOrder.firstOrNull { !it.read }
    // KMK -->
    // Looking back at an older chapter (skimming a filler, checking a scene) doesn't move you back:
    // with chapters already read further on, Resume carries on after the furthest one read. Rereads
    // still work, since Reread mode marks the chapters unread again.
    val furthest = readingOrder.indexOfLast { it.read }
    if (furthest > at) return readingOrder.drop(furthest + 1).firstOrNull { !it.read }
    // KMK <--
    val last = readingOrder[at]
    if (!last.read) return last
    return readingOrder.drop(at + 1).firstOrNull { !it.read }
}

/** The chapter of [mangaId] read most recently, from reading history */
suspend fun eggikuLastReadChapterId(mangaIds: Collection<Long>): Long? {
    val getHistory = Injekt.get<GetHistory>()
    return mangaIds
        .flatMap { id -> runCatching { getHistory.await(id) }.getOrDefault(emptyList()) }
        .filter { it.readAt != null }
        .maxByOrNull { it.readAt!!.time }
        ?.chapterId
}

/** [getNextUnread] with filters and sorting applied, but resuming after the last chapter read */
fun List<Chapter>.eggikuResume(
    manga: Manga,
    downloadManager: DownloadManager,
    mergedManga: Map<Long, Manga>,
    lastReadId: Long?,
): Chapter? {
    if (manga.isEhBasedManga()) return getNextUnread(manga, downloadManager, mergedManga)
    val chapters = applyFilters(manga, downloadManager, mergedManga)
    return eggikuResumeChapter(if (manga.sortDescending()) chapters.reversed() else chapters, lastReadId)
}

/** [getNextUnread] for the series page's list, but resuming after the last chapter read */
fun List<ChapterList.Item>.eggikuResume(manga: Manga, lastReadId: Long?): Chapter? {
    if (manga.isEhBasedManga()) return getNextUnread(manga)
    val chapters = applyFilters(manga).map { it.chapter }.toList()
    return eggikuResumeChapter(if (manga.sortDescending()) chapters.reversed() else chapters, lastReadId)
}
// KMK <--
