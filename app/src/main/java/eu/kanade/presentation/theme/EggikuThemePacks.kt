package eu.kanade.presentation.theme

import android.content.Context
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.tachiyomi.data.avatar.EggikuAvatars
import eu.kanade.tachiyomi.ui.main.EggikuAppIcons
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import exh.log.xLogE
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/**
 * Eggiku theme packs: picking a wave-four theme can also switch to its matching app icon and avatar
 * backdrop. Turn off "Theme packs" in Appearance to keep yours. The reader's background is left
 * alone, so the space beside pages stays true black.
 */
object EggikuThemePacks {

    /** Backdrop part id in the avatar catalog for [theme] ("theme-koipond") */
    private fun backdropId(theme: AppTheme) = "theme-" + theme.name.lowercase().replace("_", "")

    fun hasPack(theme: AppTheme): Boolean = EggikuAppIcons.forTheme(theme) != null

    fun apply(context: Context, theme: AppTheme) {
        val prefs = Injekt.get<UiPreferences>()
        if (!prefs.themePacks().get() || !hasPack(theme)) return
        try {
            // The icon changes once you leave Eggiku, so picking a theme never closes the app
            EggikuAppIcons.forTheme(theme)?.let { EggikuAppIcons.setWhenAway(it) }
            EggikuAvatars.save(EggikuAvatars.mine().copy(bgPattern = backdropId(theme)))
        } catch (e: Exception) {
            xLogE("Eggiku: couldn't apply the ${theme.name} theme pack", e)
        }
    }

    /**
     * Theme packs used to switch the reader to the theme's background, which tinted the space beside
     * pages. Once: back to black for anyone a pack switched over
     */
    fun blackReaderOnce(prefs: UiPreferences = Injekt.get()) {
        try {
            val done = prefs.readerBlackFixed()
            if (done.get()) return
            done.set(true)
            val reader = Injekt.get<ReaderPreferences>()
            if (reader.readerTheme().get() == READER_THEME_BACKGROUND) reader.readerTheme().set(READER_THEME_BLACK)
        } catch (e: Exception) {
            xLogE("Eggiku: couldn't put the reader background back to black", e)
        }
    }

    /** readerTheme() values: the theme's own background, and black */
    private const val READER_THEME_BACKGROUND = 4
    private const val READER_THEME_BLACK = 1
}
// KMK <--
