package eu.kanade.tachiyomi.data.backup.restore.restorers

// KMK -->

/**
 * Eggiku: locks, colors and notification rules remember a category by its number, and numbers change
 * when categories are restored on another phone. This moves each one to the category with the same name.
 */
internal class EggikuCategoryRemap(private val newIds: Map<String, String>) {

    fun handles(key: String): Boolean = key == LOCKED || key == MODES || key == COLORS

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

    private companion object {
        const val LOCKED = "eggiku_locked_categories"
        const val MODES = "eggiku_notify_category_modes"
        const val COLORS = "eggiku_category_colors"
    }
}
// KMK <--
