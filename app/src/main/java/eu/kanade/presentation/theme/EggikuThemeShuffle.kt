package eu.kanade.presentation.theme

import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate

// KMK -->
/** Eggiku: with "Shuffle my favorites daily" on, a different hearted theme each day */
object EggikuThemeShuffle {

    /** Once a day, before anything is drawn: switches to another of your favorite themes */
    fun maybeShuffle(prefs: UiPreferences = Injekt.get()) {
        try {
            if (!prefs.shuffleFavorites().get()) return
            val today = LocalDate.now().toEpochDay()
            if (prefs.shuffleDay().get() == today) return
            prefs.shuffleDay().set(today)
            val current = prefs.appTheme().get()
            val pick = favorites(prefs).filter { it != current }.randomOrNull() ?: return
            prefs.appTheme().set(pick)
        } catch (_: Exception) {
            // Never let a theme shuffle stop the app from opening
        }
    }

    /** Your hearted themes that you can use, in theme list order */
    fun favorites(prefs: UiPreferences = Injekt.get()): List<AppTheme> {
        val names = prefs.favoriteThemes().get()
        return AppTheme.entries.filter { it.name in names && it.titleRes != null && prefs.isThemeAvailable(it) }
    }
}
// KMK <--
