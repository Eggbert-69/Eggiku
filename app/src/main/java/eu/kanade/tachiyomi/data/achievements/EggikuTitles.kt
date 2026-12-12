package eu.kanade.tachiyomi.data.achievements

import android.content.Context
import eu.kanade.tachiyomi.data.avatar.EggikuRankTree
import eu.kanade.tachiyomi.source.model.SManga
import exh.log.xLogE
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.interactor.GetReadMangaNotInLibraryView
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate

// KMK -->
/**
 * Eggiku titles: a name you wear under your nickname on the achievements card.
 *
 * - Series: finish a popular manga, manhwa, manhua or western comic that has ended, or catch up on
 *   one still coming out. Matched by name and its other common names (assets/titles/titles.json).
 * - Genre: five ranks per genre, earned by finishing more ended series in it.
 * - Feats: top achievement tiers and special badges. Secret ones show as ??? until earned.
 * - Rank: every rank-tree branch you max out.
 *
 * Once earned a title is kept, even if new chapters come out later.
 */
object EggikuTitles {

    enum class Rarity(val color: Long) {
        COMMON(0xFFA9A2B5),
        RARE(0xFF6FC8E6),
        EPIC(0xFFB08CFF),
        LEGENDARY(0xFFF5C33B),
        MYTHIC(0xFFFF8FA8),
        ;

        companion object {
            fun of(name: String) = entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: COMMON
        }
    }

    enum class Group { SERIES, GENRE, FEAT, RANK, SECRET }

    @Serializable
    data class Catalog(
        val series: List<SeriesEntry> = emptyList(),
        val genres: List<GenreEntry> = emptyList(),
        val feats: List<FeatEntry> = emptyList(),
    )

    @Serializable
    data class SeriesEntry(
        val key: String,
        val kind: String,
        val series: String,
        val title: String,
        val emoji: String,
        val rarity: String,
        val names: List<String>,
    )

    @Serializable
    data class GenreEntry(
        val key: String,
        val emoji: String,
        val name: String,
        val tags: List<String>,
        val ranks: List<String>,
    )

    @Serializable
    data class FeatEntry(
        val key: String,
        val needs: String,
        val emoji: String,
        val title: String,
        val rarity: String,
        val secret: Boolean = false,
    )

    /** Ended series needed for each genre rank */
    val GENRE_STEPS = listOf(1, 5, 10, 15, 25)

    data class Title(
        val key: String,
        val name: String,
        val emoji: String,
        val rarity: Rarity,
        val group: Group,
        val line: String,
        val earned: Boolean,
        val earnedOn: LocalDate? = null,
        val requirement: String? = null,
    )

    /** A series title a few chapters away */
    data class Near(val title: Title, val series: String, val mangaId: Long, val read: Long, val total: Long)

    data class GenreProgress(val genre: GenreEntry, val finished: Int, val titles: List<Title>)

    data class Snapshot(
        val titles: List<Title>,
        val genres: List<GenreProgress>,
        val seriesTotal: Int,
        val worn: Title?,
        val near: List<Near> = emptyList(),
    ) {
        val earnedCount get() = titles.count { it.earned }
    }

    private val preferenceStore: PreferenceStore by lazy { Injekt.get() }

    /** Earned titles, as "key|epoch day" */
    private fun earnedPref() = preferenceStore.getStringSet("eggiku_titles_v1", emptySet())

    private fun seeded() = preferenceStore.getBoolean("eggiku_titles_v1_seeded", false)

    /** The title worn, or blank to show the rank title only */
    fun wornPref() = preferenceStore.getString("eggiku_title_worn", "")

    fun favoritesPref() = preferenceStore.getStringSet("eggiku_title_favorites", emptySet())

    private fun stored(): Map<String, LocalDate> = earnedPref().get().mapNotNull {
        val key = it.substringBeforeLast('|')
        val day = it.substringAfterLast('|').toLongOrNull() ?: return@mapNotNull null
        key to LocalDate.ofEpochDay(day)
    }.toMap()

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile private var cached: Catalog? = null

    fun catalog(context: Context): Catalog {
        cached?.let { return it }
        return synchronized(this) {
            cached ?: try {
                context.assets.open("titles/titles.json").bufferedReader().use {
                    json.decodeFromString<Catalog>(it.readText())
                }
            } catch (e: Exception) {
                xLogE("Eggiku titles failed to load", e)
                Catalog()
            }.also { cached = it }
        }
    }

    /** The same clean-up as the generator: lower case, no brackets or punctuation, no leading "the" */
    fun normalize(name: String): String {
        val cleaned = name.lowercase()
            .replace(BRACKETS, "")
            .replace("&", " and ")
            .replace("×", " x ")
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        return cleaned.removePrefix("the ")
    }

    private val BRACKETS = Regex("""\(.*?\)|\[.*?]""")

    private val ENDED = setOf(SManga.COMPLETED, SManga.PUBLISHING_FINISHED, SManga.CANCELLED)

    private fun LibraryManga.allRead() = totalChapters > 0 && readCount >= totalChapters

    private fun LibraryManga.ended() = manga.status.toInt() in ENDED

    /** Every title with whether you have it, plus genre progress */
    suspend fun snapshot(context: Context): Snapshot {
        val catalog = catalog(context)
        val stored = stored()
        val library = Injekt.get<GetLibraryManga>().await()
        val everything = (library + Injekt.get<GetReadMangaNotInLibraryView>().await()).distinctBy { it.id }
        val done = everything.filter { it.allRead() }

        // Series: by name, any source. true when the matching series has ended
        val index = HashMap<String, SeriesEntry>()
        catalog.series.forEach { entry -> entry.names.forEach { index[normalize(it)] = entry } }
        val seriesDone = HashMap<String, Boolean>()
        done.forEach { m ->
            val entry = index[normalize(m.manga.title)] ?: return@forEach
            seriesDone[entry.key] = seriesDone[entry.key] == true || m.ended()
        }
        // A few chapters from a series title you don't have yet
        val nearBy = everything
            .filter { !it.allRead() && it.readCount > 0 && it.totalChapters >= NEAR_MIN_CHAPTERS }
            .filter { it.totalChapters - it.readCount in 1..NEAR_CHAPTERS }
            .mapNotNull { m -> index[normalize(m.manga.title)]?.let { it to m } }
            .filter { (entry, _) -> entry.key !in seriesDone && "s:${entry.key}" !in stored }

        val titles = mutableListOf<Title>()
        fun add(
            key: String,
            name: String,
            emoji: String,
            rarity: Rarity,
            group: Group,
            line: String,
            qualifies: Boolean,
            lockedRequirement: (() -> String)? = null,
        ) {
            val earned = qualifies || key in stored
            titles += Title(
                key = key,
                name = name,
                emoji = emoji,
                rarity = rarity,
                group = group,
                line = line,
                earned = earned,
                earnedOn = stored[key],
                requirement = if (!earned && group != Group.SECRET) lockedRequirement?.invoke() else null,
            )
        }

        catalog.series.forEach { entry ->
            val ended = seriesDone[entry.key] ?: true
            add(
                key = "s:${entry.key}",
                name = entry.title,
                emoji = entry.emoji,
                rarity = Rarity.of(entry.rarity),
                group = Group.SERIES,
                line = context.stringResource(
                    if (ended) KMR.strings.titles_line_finished else KMR.strings.titles_line_caught_up,
                    entry.series,
                ),
                qualifies = entry.key in seriesDone,
                lockedRequirement = { context.stringResource(KMR.strings.titles_series_requirement, entry.series) },
            )
        }

        // Genre: count ended series you've read all of, per genre
        val endedDone = done.filter { it.ended() }
        val genres = catalog.genres.map { genre ->
            val tags = genre.tags.toSet()
            val count = endedDone.count { m -> m.manga.genre.orEmpty().any { normalize(it) in tags } }
            val ranks = genre.ranks.mapIndexed { i, name ->
                val key = "g:${genre.key}:$i"
                val step = GENRE_STEPS[i.coerceAtMost(GENRE_STEPS.lastIndex)]
                Title(
                    key = key,
                    name = name,
                    emoji = genre.emoji,
                    rarity = Rarity.entries[i.coerceAtMost(Rarity.entries.lastIndex)],
                    group = Group.GENRE,
                    line = context.stringResource(KMR.strings.titles_line_genre, genre.name, step),
                    earned = count >= step || key in stored,
                    earnedOn = stored[key],
                )
            }
            titles += ranks
            GenreProgress(genre, count, ranks)
        }

        // Feats: from achievements already earned
        val badges = EggikuAchievements.earned().keys
        catalog.feats.forEach { feat ->
            val badge = resolve(context, feat.needs) ?: return@forEach
            add(
                key = "f:${feat.key}",
                name = feat.title,
                emoji = feat.emoji,
                rarity = Rarity.of(feat.rarity),
                group = if (feat.secret) Group.SECRET else Group.FEAT,
                line = context.stringResource(KMR.strings.titles_line_feat, badge.name),
                qualifies = badge.key in badges,
                lockedRequirement = { badge.requirement },
            )
        }

        // Rank: each finished rank-tree branch
        val tree = EggikuRankTree.state()
        EggikuRankTree.Branch.entries.forEach { branch ->
            val names = EggikuRankTree.nodeNames[branch] ?: return@forEach
            add(
                key = "r:${branch.key}",
                name = context.stringResource(names.last()),
                emoji = branch.emoji,
                rarity = Rarity.LEGENDARY,
                group = Group.RANK,
                line = context.stringResource(KMR.strings.titles_line_rank, context.stringResource(branch.title)),
                qualifies = tree.isFinished(branch) || tree.prestige(branch) > 0,
            )
        }

        val wornKey = wornPref().get()
        val byKey = titles.associateBy { it.key }
        return Snapshot(
            titles = titles,
            genres = genres,
            seriesTotal = catalog.series.size,
            worn = titles.firstOrNull { it.key == wornKey && it.earned },
            near = nearBy.mapNotNull { (entry, m) ->
                byKey["s:${entry.key}"]?.let { Near(it, entry.series, m.id, m.readCount, m.totalChapters) }
            },
        ).also { lastSnapshot = it }
    }

    /** The latest snapshot, for the "close to a title" alert after a check */
    @Volatile var lastSnapshot: Snapshot? = null
        private set

    /** The series title for a manga name, if it's one of the popular ones */
    fun seriesTitleFor(context: Context, name: String): SeriesEntry? {
        val wanted = normalize(name)
        return catalog(context).series.firstOrNull { entry -> entry.names.any { normalize(it) == wanted } }
    }

    private data class FeatBadge(val key: String, val name: String, val requirement: String)

    /** "O:key" or "L:ladder:last|half" to the badge and its requirement */
    private fun resolve(context: Context, needs: String): FeatBadge? {
        if (needs.startsWith("O:")) {
            val badge = EggikuAchievements.oneOffs.firstOrNull { it.earnedKey == needs } ?: return null
            return FeatBadge(needs, context.stringResource(badge.title), context.stringResource(badge.description))
        }
        val parts = needs.split(':')
        if (parts.size != 3 || parts[0] != "L") return null
        val ladder = EggikuAchievements.ladders.firstOrNull { it.key == parts[1] } ?: return null
        val index = when (parts[2]) {
            "last" -> ladder.thresholds.lastIndex
            "half" -> ladder.thresholds.lastIndex / 2
            else -> parts[2].toIntOrNull() ?: return null
        }
        val target = ladder.thresholds.getOrNull(index) ?: return null
        val name = "${context.stringResource(ladder.title)}: ${context.stringResource(ladder.tierName(index))}"
        // Ladder descriptions are written to follow other text, so they start in lower case
        val requirement = context.stringResource(ladder.description, ladder.format(target))
            .replaceFirstChar { it.uppercase() }
        return FeatBadge(ladder.tierKey(index), name, requirement)
    }

    /**
     * Saves titles earned since last time and returns them. The first run counts everything read
     * so far quietly, and keeps Glib Glorb on if you had it as your rank before titles existed.
     */
    suspend fun checkNew(context: Context): List<Title> {
        val snapshot = snapshot(context)
        val stored = stored()
        val today = LocalDate.now().toEpochDay()
        val fresh = snapshot.titles.filter { it.earned && it.key !in stored }
        if (fresh.isNotEmpty()) earnedPref().set(earnedPref().get() + fresh.map { "${it.key}|$today" })
        if (!seeded().get()) {
            seeded().set(true)
            if (wornPref().get().isBlank() && snapshot.titles.any { it.key == GLIB_GLORB && it.earned }) {
                wornPref().set(GLIB_GLORB)
            }
            return emptyList()
        }
        return fresh
    }

    private const val GLIB_GLORB = "f:glib_glorb"
    private const val NEAR_CHAPTERS = 3
    private const val NEAR_MIN_CHAPTERS = 10
}
// KMK <--
