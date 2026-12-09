package eu.kanade.tachiyomi.util.system

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.app.ActivityCompat
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/**
 * Eggiku Super battery saver (More tab), for road trips and long days away from a charger. Only
 * ever turned on or off by hand. While it's on:
 * - every animation stops, theme backgrounds hold still and glass panels turn solid
 * - library updates, auto-downloads, smart downloads, backups, Fold sync and extension
 *   auto-update skip their runs
 * - the reader drops live sharpening, tilt to scroll, the last-page glow and translation
 * - the screen asks for 60Hz instead of the fastest refresh rate
 *
 * Nothing else is changed: every check reads this switch, so turning it off puts everything back
 * exactly as it was.
 */
object EggikuSuperSaver {

    private val preferenceStore: PreferenceStore by lazy { Injekt.get() }

    fun pref() = preferenceStore.getBoolean("eggiku_super_saver", false)

    /** True while Super battery saver is on */
    fun isOn(): Boolean = try {
        pref().get()
    } catch (_: Exception) {
        false
    }

    /** Flips the switch and redraws [activity] so glass, motion and the refresh rate follow */
    fun set(activity: Activity?, on: Boolean) {
        if (pref().get() == on) return
        pref().set(on)
        if (activity != null) {
            EggikuRefreshRate.apply(activity)
            ActivityCompat.recreate(activity)
        }
    }
}

/** Super battery saver, kept up to date in a composable */
@Composable
fun rememberSuperSaver(): Boolean {
    val on by remember { EggikuSuperSaver.pref() }.collectAsState()
    return on
}
// KMK <--
