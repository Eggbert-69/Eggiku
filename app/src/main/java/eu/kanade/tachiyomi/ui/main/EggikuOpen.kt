package eu.kanade.tachiyomi.ui.main

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.eggling.EgglingScreen
import eu.kanade.presentation.more.settings.screen.appearance.studio.EggikuThemeStudioScreen
import eu.kanade.presentation.theme.EggikuThemeCodec
import eu.kanade.tachiyomi.data.eggling.EgglingCodec
import eu.kanade.tachiyomi.ui.browse.migration.manga.MigrateMangaScreen
import eu.kanade.tachiyomi.ui.library.EggikuDeadSeriesScreen
import eu.kanade.tachiyomi.ui.library.EggikuShelvesScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.stats.EggikuAchievementsScreen
import eu.kanade.tachiyomi.ui.stats.EggikuRecapScreen
import mihon.feature.migration.background.EggikuBackgroundMigrationScreen
import mihon.feature.migration.config.MigrationConfigScreen

// KMK -->
/** Eggiku: notifications that open a specific screen (migrate a series, a whole source, ...) */
object EggikuOpen {

    const val ACTION = "app.eggiku.OPEN"
    private const val EXTRA_SCREEN = "eggiku_screen"
    private const val EXTRA_ID = "eggiku_id"

    const val MIGRATE_SERIES = "migrate_series"
    const val MIGRATE_SOURCE = "migrate_source"
    const val DEAD_SERIES = "dead_series"
    const val ACHIEVEMENTS = "achievements"
    const val LAST_MONTH_WRAP = "last_month_wrap"
    const val SERIES = "series"
    const val SHELVES = "shelves"
    const val BG_MIGRATION = "bg_migration"

    /** Which shelf to open, passed as the id */
    const val SHELF_DROPPED = 0L
    const val SHELF_WAITING = 1L
    const val SHELF_QUICKEST = 2L
    const val SHELF_SPINOFFS = 3L

    fun pendingIntent(context: Context, requestCode: Int, screen: String, id: Long = 0L): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION)
            .putExtra(EXTRA_SCREEN, screen)
            .putExtra(EXTRA_ID, id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Returns true when the intent was one of ours */
    fun handle(intent: Intent, navigator: Navigator): Boolean {
        // A shared theme's link (eggiku://theme?c=…), e.g. its QR code scanned with the phone's camera
        val data = intent.data
        if (intent.action == Intent.ACTION_VIEW && data?.scheme == "eggiku" && data.host == "theme") {
            navigator.push(EggikuThemeStudioScreen(importCode = data.toString()))
            return true
        }
        // A friend's Eggling (eggiku://eggling?c=…), or a message with its code in it
        if (intent.action == Intent.ACTION_VIEW && data?.scheme == "eggiku" && data.host == "eggling") {
            navigator.push(EgglingScreen(importCode = data.toString()))
            return true
        }
        val sharedEggling = if (intent.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT) else null
        // KMK -->
        if (sharedEggling != null && sharedEggling.length <= 100000 &&
            sharedEggling.trimStart().startsWith("List:", true) && '\n' in sharedEggling
        ) {
            navigator.push(eu.kanade.tachiyomi.ui.library.EggikuListImport(sharedEggling))
            return true
        }
        // KMK <--
        if (sharedEggling != null && EgglingCodec.decode(sharedEggling) != null) {
            navigator.push(EgglingScreen(importCode = sharedEggling))
            return true
        }
        // A message with a theme code in it, shared to Eggiku
        val sharedText = if (intent.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT) else null
        if (sharedText != null && EggikuThemeCodec.decode(sharedText) != null) {
            navigator.push(EggikuThemeStudioScreen(importCode = sharedText))
            return true
        }
        if (intent.action != ACTION) return false
        val id = intent.getLongExtra(EXTRA_ID, 0L)
        navigator.popUntilRoot()
        when (intent.getStringExtra(EXTRA_SCREEN)) {
            MIGRATE_SERIES -> navigator.push(MigrationConfigScreen(listOf(id)))
            MIGRATE_SOURCE -> navigator.push(MigrateMangaScreen(id))
            DEAD_SERIES -> navigator.push(EggikuDeadSeriesScreen())
            ACHIEVEMENTS -> navigator.push(EggikuAchievementsScreen())
            LAST_MONTH_WRAP -> navigator.push(EggikuRecapScreen(startMonthOffset = -1))
            SERIES -> navigator.push(MangaScreen(id))
            SHELVES -> navigator.push(EggikuShelvesScreen(startShelf = id.toInt()))
            BG_MIGRATION -> navigator.push(EggikuBackgroundMigrationScreen())
        }
        return true
    }
}
// KMK <--
