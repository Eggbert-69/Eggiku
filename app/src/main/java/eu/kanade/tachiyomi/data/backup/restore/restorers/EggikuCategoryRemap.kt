package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.IntPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.data.smart.EggikuSmart
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences

// KMK -->

/**
 * Eggiku: locks, colors and notification rules remember a category by its number, and numbers change
 * when categories are restored on another phone. This moves each one to the category with the same name.
 */
internal class EggikuCategoryRemap(private val newIds: Map<String, String>) {

    fun handles(key: String): Boolean = key == LOCKED || key == MODES || key == COLORS || key == SMART_RULES

    fun text(key: String, value: String): String = if (key == SMART_RULES) rules(value) else colors(value)

    /**
     * Any setting that names categories by number, with the numbers changed. Fold sync uses this so both
     * phones' settings mean the same categories before they're put together.
     */
    fun setting(preference: BackupPreference): BackupPreference {
        val (key, value) = preference
        val moved = when {
            handles(key) && value is StringPreferenceValue -> StringPreferenceValue(text(key, value.value))
            handles(key) && value is StringSetPreferenceValue -> StringSetPreferenceValue(set(value.value))
            key == LibraryPreferences.DEFAULT_CATEGORY_PREF_KEY && value is IntPreferenceValue ->
                IntPreferenceValue(moved(value.value.toString())?.toIntOrNull() ?: value.value)
            key in upstreamKeys && value is StringSetPreferenceValue ->
                StringSetPreferenceValue(value.value.mapNotNullTo(mutableSetOf()) { moved(it) })
            else -> return preference
        }
        return BackupPreference(key, moved)
    }

    /** "Default" and Eggiku's own tabs have the same number everywhere; anything unknown is left out */
    private fun moved(id: String): String? = if ((id.toLongOrNull() ?: 1L) <= 0L) id else newIds[id]

    /** Locked categories ("12") and notification rules ("12:SILENT") */
    fun set(value: Set<String>): Set<String> = value.mapNotNullTo(mutableSetOf()) { entry ->
        val id = entry.substringBefore(':')
        moved(id)?.let { it + entry.removePrefix(id) }
    }

    /** Colors ("12=#AABBCC;13=#112233") */
    fun colors(value: String): String = value.split(';').mapNotNull { entry ->
        val id = entry.substringBefore('=')
        if ('=' in entry) moved(id)?.let { it + entry.removePrefix(id) } else null
    }.joinToString(";")

    /**
     * Smart categories with an "in this category" rule. When that category isn't on this phone the rule stays, but
     * points at nothing: leaving it out would make the smart category match far more than it should.
     */
    private fun rules(value: String): String {
        if (value.isBlank()) return value
        val rules = EggikuSmart.parse(value).map { rule ->
            rule.copy(
                conditions = rule.conditions.map { condition ->
                    if (condition.type.input != EggikuSmart.Input.CATEGORY) return@map condition
                    condition.copy(number = moved(condition.number.toString())?.toLongOrNull() ?: NOWHERE)
                },
            )
        }
        return EggikuSmart.write(rules)
    }

    private companion object {
        const val SMART_RULES = "eggiku_smart_rules"
        const val NOWHERE = Long.MIN_VALUE
        val upstreamKeys = LibraryPreferences.categoryPreferenceKeys + DownloadPreferences.categoryPreferenceKeys
        const val LOCKED = "eggiku_locked_categories"
        const val MODES = "eggiku_notify_category_modes"
        const val COLORS = "eggiku_category_colors"
    }
}
// KMK <--
