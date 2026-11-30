package mihon.domain.migration.usecases

import tachiyomi.core.common.preference.PreferenceStore
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/**
 * Eggiku: what migration has learned from your corrections.
 * - Matches you turned down never come back for that series.
 * - Sources you keep picking yourself get a small edge when two matches are otherwise even.
 */
object EggikuMigrationMemory {

    private val preferenceStore: PreferenceStore by lazy { Injekt.get() }

    /** "mangaId|sourceId|url" */
    private fun rejectedPref() = preferenceStore.getStringSet("eggiku_migration_rejected", emptySet())

    /** "sourceId:count" */
    private fun pickedPref() = preferenceStore.getStringSet("eggiku_migration_picked_sources", emptySet())

    private const val MAX_REJECTED = 2000

    private fun key(mangaId: Long, sourceId: Long, url: String) = "$mangaId|$sourceId|$url"

    fun isRejected(mangaId: Long, sourceId: Long, url: String): Boolean =
        key(mangaId, sourceId, url) in rejectedPref().get()

    @Synchronized
    fun reject(mangaId: Long, sourceId: Long, url: String) {
        val current = rejectedPref().get()
        val next = (current + key(mangaId, sourceId, url)).let { if (it.size > MAX_REJECTED) it.drop(it.size - MAX_REJECTED).toSet() else it }
        rejectedPref().set(next)
    }

    private fun picks(): Map<Long, Int> = pickedPref().get().mapNotNull {
        val id = it.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
        val count = it.substringAfter(':').toIntOrNull() ?: return@mapNotNull null
        id to count
    }.toMap()

    /** You picked a match from this source yourself (or confirmed one it was unsure about) */
    @Synchronized
    fun picked(sourceId: Long) {
        val next = picks().toMutableMap()
        next[sourceId] = (next[sourceId] ?: 0) + 1
        pickedPref().set(next.map { (id, count) -> "$id:$count" }.toSet())
    }

    /** 0..3, a small edge for sources you've picked before; only ever breaks ties */
    fun preference(sourceId: Long): Int = when (picks()[sourceId] ?: 0) {
        0 -> 0
        in 1..2 -> 1
        in 3..9 -> 2
        else -> 3
    }
}
// KMK <--
