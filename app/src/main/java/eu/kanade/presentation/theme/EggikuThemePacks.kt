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
 * Eggiku theme packs: picking a wave-four theme can also switch to its matching app icon, avatar
 * backdrop and the reader's "Theme" background. Turn off "Theme packs" in Appearance to keep yours.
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
            Injekt.get<ReaderPreferences>().readerTheme().set(READER_THEME_BACKGROUND)
        } catch (e: Exception) {
            xLogE("Eggiku: couldn't apply the ${theme.name} theme pack", e)
        }
    }

    /** readerTheme() value for the theme's own background */
    const val READER_THEME_BACKGROUND = 4
}
// KMK <--
