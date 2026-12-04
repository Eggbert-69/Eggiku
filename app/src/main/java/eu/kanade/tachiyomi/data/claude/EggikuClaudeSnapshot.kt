package eu.kanade.tachiyomi.data.claude

import android.content.Context
import androidx.core.net.toUri
import eu.kanade.tachiyomi.data.achievements.EggikuAchievements
import eu.kanade.tachiyomi.data.achievements.EggikuCompare
import eu.kanade.tachiyomi.data.achievements.EggikuTitles
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarProgress
import eu.kanade.tachiyomi.data.rating.EggikuRatings
import eu.kanade.tachiyomi.data.shelves.EggikuShelves
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog
import eu.kanade.tachiyomi.data.tags.EggikuTags
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.ui.history.EggikuHistoryReads
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import exh.log.xLogE
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetReadMangaNotInLibraryView
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// KMK -->
/**
 * "Share with Claude": a readable snapshot of your Eggiku (profile, library, reading history,
 * stats, titles) written to one Markdown file you pick, usually in Google Drive, so Claude can read
 * it through its Google Drive connector. Series in locked categories are left out, and nothing
 * that signs in to anything (keys, tracker logins) is included.
 */
object EggikuClaudeSnapshot {

    private val store: PreferenceStore by lazy { Injekt.get() }

    fun fileUri() = store.getString("eggiku_claude_snapshot_uri", "")
    fun lastWritten() = store.getLong(Preference.appStateKey("eggiku_claude_snapshot_last"), 0L)
    fun lastError() = store.getString(Preference.appStateKey("eggiku_claude_snapshot_error"), "")

    const val FILE_NAME = "eggiku-for-claude.md"

    /** Writes the snapshot if a file is set. Returns true when written */
    suspend fun write(context: Context): Boolean = withIOContext {
        val raw = fileUri().get()
        if (raw.isBlank()) return@withIOContext false
        try {
            val text = build(context)
            context.contentResolver.openOutputStream(raw.toUri(), "wt")?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
            } ?: error("Couldn't open the file")
            lastWritten().set(System.currentTimeMillis())
            lastError().set("")
            true
        } catch (e: Exception) {
            xLogE("Eggiku Claude snapshot failed", e)
            lastError().set(e.message ?: e.javaClass.simpleName)
            false
        }
    }

    private val dateTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
    private val date = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    private fun Long.at(format: DateTimeFormatter): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault()).format(format)

    private fun status(status: Long): String = when (status.toInt()) {
        SManga.ONGOING -> "Ongoing"
        SManga.COMPLETED -> "Completed"
        SManga.LICENSED -> "Licensed"
        SManga.PUBLISHING_FINISHED -> "Publishing finished"
        SManga.CANCELLED -> "Cancelled"
        SManga.ON_HIATUS -> "On hiatus"
        else -> "Unknown"
    }

    private fun minutes(seconds: Long) = if (seconds >= 3600) {
        String.format(Locale.US, "%.1f h", seconds / 3600.0)
    } else {
        "${seconds / 60} min"
    }

    private suspend fun build(context: Context): String {
        val categories = Injekt.get<GetCategories>().await()
        val categoryNames = categories.associate { it.id to if (it.isSystemCategory) "Default" else it.name }
        val locked = EggikuCategoryLock.lockedCategories().get().mapNotNull { it.toLongOrNull() }.toSet()
        fun hidden(m: LibraryManga) = m.categories.any { it in locked }

        val everything = Injekt.get<GetLibraryManga>().await().distinctBy { it.id }
        val library = everything.filterNot(::hidden)
        val lockedIds = everything.filter(::hidden).map { it.id }.toSet()
        val libraryIds = everything.map { it.id }.toSet()
        val elsewhere = Injekt.get<GetReadMangaNotInLibraryView>().await()
            .distinctBy { it.id }
            .filter { it.id !in libraryIds }
        val titles = (library + elsewhere).associate { it.id to it.manga.title }

        val sources = Injekt.get<SourceManager>()
        val ratings = EggikuRatings.all()
        val tags = EggikuTags.assignments()
        val shelves = EggikuShelves.store()
        val log = EggikuReadingLog.all()
        val today = EggikuReadingLog.today()
        val streak = EggikuReadingLog.streak(log, today)
        val week = EggikuReadingLog.sum(log, EggikuReadingLog.weekStart(today), today)
        val month = EggikuReadingLog.sum(log, today.withDayOfMonth(1), today)
        val first = log.keys.minOrNull() ?: today
        val allTime = EggikuReadingLog.sum(log, first, today)

        val sb = StringBuilder()
        fun line(text: String = "") = sb.append(text).append('\n')

        line("# Eggiku snapshot")
        line()
        line("Written ${System.currentTimeMillis().at(dateTime)} by the Eggiku manga reader app.")
        line("Series in locked categories are left out.")
        line()

        // You
        val progress = EggikuAvatarProgress.mine()
        val nickname = EggikuCompare.nickname().get().ifBlank { "(no nickname)" }
        val titleSnapshot = runCatching { EggikuTitles.snapshot(context) }.getOrNull()
        line("## You")
        line("- Nickname: $nickname")
        line("- XP: ${progress.xp} · egg points: ${progress.standing.points}")
        progress.standing.branch?.let { line("- Rank tree branch: ${context.stringResource(it.title)}") }
        titleSnapshot?.worn?.let { line("- Wearing title: ${it.emoji} ${it.name} (${it.rarity.name.lowercase()})") }
        line("- Badges earned: ${EggikuAchievements.earned().size}")
        line()

        // Reading
        line("## Reading")
        val readToday = if (streak.readToday) "yes" else "no"
        line("- Streak: ${streak.current} days (longest ${streak.longest}), read today: $readToday")
        line("- This week: ${week.chapters} chapters, ${minutes(week.seconds)}")
        line("- This month: ${month.chapters} chapters, ${minutes(month.seconds)}")
        line("- Since ${first.format(date)}: ${allTime.chapters} chapters, ${minutes(allTime.seconds)}")
        val goal = EggikuReadingLog.weeklyGoalChapters().get()
        if (goal > 0) line("- Weekly goal: $goal chapters")
        line()

        // Titles
        if (titleSnapshot != null) {
            val earned = titleSnapshot.titles.filter { it.earned }
            line("## Titles (${earned.size} of ${titleSnapshot.titles.size})")
            earned.sortedByDescending { it.rarity }.forEach {
                line("- ${it.emoji} ${it.name} · ${it.rarity.name.lowercase()} · ${it.line}")
            }
            titleSnapshot.near.forEach {
                line("- Close: ${it.title.name} (${it.series}, ${it.read} of ${it.total} read)")
            }
            line()
        }

        // Library
        line("## Library (${library.size} series)")
        line("Format: title | categories | source | status | read/total (unread) | rating | tags | last read | notes")
        library
            .sortedWith(
                compareBy(
                    { categoryNames[it.categories.firstOrNull() ?: 0L].orEmpty() },
                    { it.manga.title.lowercase() },
                ),
            )
            .forEach { m -> line("- " + seriesLine(m, categoryNames, sources, ratings, tags, shelves)) }
        line()

        if (elsewhere.isNotEmpty()) {
            line("## Read but not in the library (${elsewhere.size})")
            elsewhere.sortedByDescending { it.lastRead }.forEach { m ->
                line("- " + seriesLine(m, categoryNames, sources, ratings, tags, shelves))
            }
            line()
        }

        // Most read and genres
        val genreCounts = (library + elsewhere)
            .flatMap { m -> m.manga.genre.orEmpty().map { it.trim().lowercase() to m.readCount } }
            .filter { it.first.isNotBlank() }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.sum() }
            .entries.sortedByDescending { it.value }
            .take(TOP_GENRES)
        if (genreCounts.isNotEmpty()) {
            line("## Favourite genres (by chapters read)")
            genreCounts.forEach { line("- ${it.key}: ${it.value}") }
            line()
        }

        // History
        val reads = runCatching { EggikuHistoryReads.load() }.getOrNull()
        val recent = reads?.bySeries?.values?.flatten().orEmpty()
            .filter { it.mangaId !in lockedIds }
            .sortedByDescending { it.at }
            .take(HISTORY_LINES)
        line("## Reading history (latest ${recent.size} chapters, newest first)")
        line("Format: when | series | chapter | time spent")
        recent.forEach { r ->
            val chapter = r.chapterName.ifBlank { "Chapter ${formatNumber(r.chapterNumber)}" }
            line("- ${r.at.at(dateTime)} | ${titles[r.mangaId] ?: "?"} | $chapter | ${minutes(r.timeMs / 1000)}")
        }
        return sb.toString()
    }

    private fun formatNumber(n: Double) = if (n % 1.0 == 0.0) n.toLong().toString() else n.toString()

    private fun seriesLine(
        m: LibraryManga,
        categoryNames: Map<Long, String>,
        sources: SourceManager,
        ratings: Map<Long, Int>,
        tags: Map<Long, List<String>>,
        shelves: EggikuShelves.Store,
    ): String {
        val cats = m.categories.mapNotNull { categoryNames[it] }.ifEmpty { listOf("Default") }.joinToString(", ")
        val unread = (m.totalChapters - m.readCount).coerceAtLeast(0)
        val rating = ratings[m.id]?.let { "★$it" } ?: "-"
        val tagText = tags[m.id]?.joinToString(", ")?.ifBlank { null } ?: "-"
        val last = if (m.lastRead > 0) m.lastRead.at(date) else "never"
        val notes = buildList {
            shelves.dropped[m.id]?.let { drop ->
                val why = drop.reasonEnum.name.lowercase() + if (drop.note.isNotBlank()) ": ${drop.note}" else ""
                add("dropped ($why)")
            }
            if (m.id in shelves.waiting) add("on waiting list")
            if (shelves.rereads[m.id]?.active == true) add("rereading")
            if (m.totalChapters > 0 && unread == 0L) add("caught up")
        }.joinToString(", ").ifBlank { "-" }
        return listOf(
            m.manga.title,
            cats,
            sources.getOrStub(m.manga.source).name,
            status(m.manga.status),
            "${m.readCount}/${m.totalChapters} ($unread unread)",
            rating,
            tagText,
            last,
            notes,
        ).joinToString(" | ")
    }

    private const val HISTORY_LINES = 500
    private const val TOP_GENRES = 15
}
// KMK <--
