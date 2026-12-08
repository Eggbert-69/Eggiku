package eu.kanade.presentation.theme

import android.app.Activity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.isScheduledDarkNow
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import tachiyomi.presentation.core.components.material.EggikuBackgroundStyle
import tachiyomi.presentation.core.components.material.EggikuCorners
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.EggikuTopBarStyle
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** The GUI on screen now: the picked one, or Pearl Islands in the daytime when the day pair is on */
fun UiPreferences.effectiveGui(): EggikuGui {
    val picked = eggikuGui().get()
    val look = picked.look ?: return picked
    if (eggikuGuiDayPair().get() && look.dark && !isScheduledDarkNow()) return EggikuGui.PEARL_ISLANDS
    return picked
}

/** True black when dark: the setting, or a GUI that's true black on every theme */
fun UiPreferences.eggikuTrueBlack(): Boolean = themeDarkAmoled().get() || effectiveGui().look?.trueBlack == true

object EggikuGuiApply {
    private val prefs: UiPreferences by lazy { Injekt.get() }

    /**
     * Makes [gui] the app's GUI. Its look is also written where the theme customizer keeps its Style
     * choices, so the customizer starts from it. Call [restart] afterwards so it shows.
     */
    fun pick(gui: EggikuGui) {
        prefs.eggikuGui().set(gui)
        prefs.eggikuGuiAsked().set(true)
        val look = gui.look ?: return
        prefs.eggikuCorners().set(look.corners)
        prefs.glassEffect().set(true)
        prefs.glassStrength().set(look.glassStrength)
        prefs.glassTint().set(look.glassTint)
        prefs.flatTabBar().set(look.flatTabBar)
        prefs.topBarStyle().set(look.topBar)
        prefs.compactLists().set(look.compactLists)
        // A background picture of your own stays
        if (prefs.backgroundStyle().get() != EggikuBackgroundStyle.PICTURE) {
            prefs.backgroundStyle().set(if (look.mesh) EggikuBackgroundStyle.MESH else EggikuBackgroundStyle.PLAIN)
        }
    }

    /** Switches light or dark for the GUI and redraws [activity] */
    fun restart(activity: Activity?) {
        val before = AppCompatDelegate.getDefaultNightMode()
        setAppCompatDelegateThemeMode(prefs.themeMode().get())
        // Switching between light and dark restarts every screen by itself
        if (AppCompatDelegate.getDefaultNightMode() == before && activity != null) {
            ActivityCompat.recreate(activity)
        }
    }

    /** Light or dark as the GUI wants it, or null to follow Settings > Appearance > Dark mode */
    fun nightMode(): Int? {
        if (prefs.eggikuGui().get() == EggikuGui.CUSTOM) return null
        val look = prefs.effectiveGui().look ?: return null
        return if (look.dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
    }

    /**
     * After the theme customizer saves its Style: if it no longer matches the picked GUI, the app
     * switches to Custom so your own choices show.
     */
    fun afterCustomizerSaved(
        corners: EggikuCorners,
        glass: Boolean,
        glassStrength: Int,
        glassTint: Int,
        flatTabBar: Boolean,
        compactLists: Boolean,
        topBar: EggikuTopBarStyle,
    ) {
        val look = prefs.eggikuGui().get().look ?: return
        val same = corners == look.corners &&
            glass &&
            glassStrength == look.glassStrength &&
            glassTint == look.glassTint &&
            flatTabBar == look.flatTabBar &&
            compactLists == look.compactLists &&
            topBar == look.topBar
        if (!same) prefs.eggikuGui().set(EggikuGui.CUSTOM)
    }
}
// KMK <--
