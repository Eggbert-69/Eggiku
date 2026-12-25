package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.PreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.data.shelves.EggikuShelves
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog
import exh.log.xLogE
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.manga.interactor.GetMangaByUrlAndSourceId
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/**
 * Eggiku: some lists remember a series by its number, and every series gets a new number when a backup
 * is restored on another phone (or after reinstalling). Copied over as they are, your ratings, dropped
 * series and Universe links would land on whatever series now has that number. This gives each entry its
 * series' new number instead.
 */
internal object EggikuSeriesNumbers {

    /** Saved with each series itself, so the copy in settings isn't needed */
    private val savedPerSeries = setOf("eggiku_ratings", "eggiku_tag_assignments", "eggiku_category_stamps")
    private const val PLAYLIST_PREFIX = "eggiku_music_series_"

    /**
     * What that phone was busy with. Some of these make Eggiku act on its own (carry on a migration, clear
     * chapters it downloaded), so they stay behind.
     */
    private val leftBehind = setOf(
        "eggiku_bg_migration_queue",
        "eggiku_bg_migration_report",
        "eggiku_migration_undo",
        "eggiku_smart_downloaded",
        "eggiku_duplicates_removed",
        "eggiku_duplicates_looked_up",
        "eggiku_duplicates_other_names",
    )

    /** Sets whose entries start with the series' number */
    private val startsWithNumber = setOf(
        "eggiku_continue_skipped",
        "eggiku_cook_timers",
        "eggiku_cook_ready",
        "eggiku_cook_chapter_goals",
        "eggiku_migration_rejected",
    )

    private const val SHELVES = "eggiku_shelves"
    private const val READING_LOG = "eggiku_reading_log"

    /** True for settings that must not be copied over as they are */
    fun handles(key: String): Boolean = key in savedPerSeries || key in leftBehind || key in startsWithNumber ||
        key == SHELVES || key == READING_LOG || key.startsWith(PLAYLIST_PREFIX)

    /**
     * The setting for this phone, or null when it stays behind. Backups made before series numbers were saved
     * have no [ids]: their reading log and shelves are kept as they were.
     */
    fun moved(preference: BackupPreference, ids: Map<Long, Long>): PreferenceValue? {
        val (key, value) = preference
        return when {
            key in startsWithNumber && value is StringSetPreferenceValue ->
                StringSetPreferenceValue(value.value.mapNotNullTo(mutableSetOf()) { entry(it, ids) }).takeIf { it.value.isNotEmpty() }
            key == SHELVES && value is StringPreferenceValue ->
                if (ids.isEmpty()) value else StringPreferenceValue(EggikuShelves.moved(value.value, ids))
            key == READING_LOG && value is StringPreferenceValue ->
                if (ids.isEmpty() || value.value.isBlank()) value else StringPreferenceValue(EggikuReadingLog.moved(value.value, ids))
            else -> null
        }
    }

    /** "12", "12:rest" or "12|rest" */
    private fun entry(value: String, ids: Map<Long, Long>): String? {
        val number = value.takeWhile { it.isDigit() }
        val id = number.toLongOrNull()?.let(ids::get) ?: return null
        return id.toString() + value.removePrefix(number)
    }

    /** Runs once the series themselves are back, since that's when their new numbers are known. */
    suspend fun restore(
        preferences: List<BackupPreference>,
        backupManga: List<BackupManga>,
        preferenceStore: PreferenceStore = Injekt.get(),
        getManga: GetMangaByUrlAndSourceId = Injekt.get(),
        getChapters: GetChaptersByMangaId = Injekt.get(),
    ) {
        val waiting = preferences.filter { handles(it.key) }
        if (waiting.isEmpty()) return
        val ids = backupManga.filter { it.eggikuId > 0L }
            .mapNotNull { series -> getManga.await(series.url, series.source)?.let { series.eggikuId to it.id } }
            .toMap()
        waiting.forEach { preference ->
            try {
                when (val value = moved(preference, ids)) {
                    is StringPreferenceValue -> preferenceStore.getString(preference.key).set(value.value)
                    is StringSetPreferenceValue -> preferenceStore.getStringSet(preference.key).set(value.value)
                    else -> {}
                }
            } catch (e: Exception) {
                xLogE("Couldn't bring over ${preference.key}", e)
            }
        }
        // A reread remembers which chapters were read before it started, so they can be marked read again at the end
        backupManga.filter { it.eggikuRereadChapters.isNotEmpty() }.forEach { series ->
            val id = ids[series.eggikuId] ?: return@forEach
            val urls = series.eggikuRereadChapters.toSet()
            val chapters = getChapters.await(id).filter { it.url in urls }.map { it.id }
            EggikuShelves.update { store ->
                val reread = store.rereads[id] ?: return@update store
                store.copy(rereads = store.rereads + (id to reread.copy(snapshot = chapters)))
            }
        }
    }
}
// KMK <--
