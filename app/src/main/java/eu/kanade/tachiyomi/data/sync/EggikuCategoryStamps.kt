package eu.kanade.tachiyomi.data.sync

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/**
 * Eggiku: when each series last had its categories changed on this phone ("mangaId:millis").
 * Fold sync uses it so the most recent category move wins, instead of whichever phone happens to
 * have the bigger change counter for that series. Saved in backups and sync files.
 */
object EggikuCategoryStamps {

    private val preferenceStore: PreferenceStore by lazy { Injekt.get() }

    private fun pref(): Preference<Set<String>> = preferenceStore.getStringSet("eggiku_category_stamps", emptySet())

    private fun all(): Map<Long, Long> = pref().get().mapNotNull {
        val id = it.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
        val at = it.substringAfter(':').toLongOrNull() ?: return@mapNotNull null
        id to at
    }.toMap()

    fun get(mangaId: Long): Long = all()[mangaId] ?: 0L

    @Synchronized
    fun set(mangaId: Long, at: Long) {
        val current = all().toMutableMap()
        if (at > 0L) current[mangaId] = at else current.remove(mangaId)
        pref().set(current.map { (id, t) -> "$id:$t" }.toSet())
    }

    /** Called whenever you change a series' categories */
    fun touch(mangaId: Long) = set(mangaId, System.currentTimeMillis())
}
// KMK <--
