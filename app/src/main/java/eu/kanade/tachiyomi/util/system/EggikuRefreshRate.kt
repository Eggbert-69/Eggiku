package eu.kanade.tachiyomi.util.system

import android.app.Activity
import android.os.Build
import android.view.Display
import eu.kanade.domain.ui.UiPreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/**
 * Eggiku: asks for the screen's highest refresh rate (120Hz on the Fold and S Ultra) at the current
 * resolution, so scrolling and animations stay smooth. Some phones keep apps at 60Hz unless they
 * ask. Turn off "Smooth scrolling" in Appearance to let the phone decide and save battery.
 * Call from onCreate and onResume: folding or unfolding can change the screen's modes.
 */
object EggikuRefreshRate {

    private const val SAVER_HZ = 60f

    fun apply(activity: Activity) {
        val window = activity.window ?: return
        val enabled = try {
            Injekt.get<UiPreferences>().eggikuSmoothScrolling().get()
        } catch (_: Exception) {
            true
        }
        val display: Display = (
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                activity.windowManager.defaultDisplay
            }
            ) ?: return
        val attrs = window.attributes
        // Super battery saver: 60Hz, or the closest the screen has
        if (EggikuSuperSaver.isOn()) {
            val current = display.mode
            val slow = display.supportedModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .minByOrNull { kotlin.math.abs(it.refreshRate - SAVER_HZ) }
                ?: return
            if (attrs.preferredDisplayModeId != slow.modeId) {
                window.attributes = attrs.apply { preferredDisplayModeId = slow.modeId }
            }
            return
        }
        if (!enabled) {
            if (attrs.preferredDisplayModeId != 0) window.attributes = attrs.apply { preferredDisplayModeId = 0 }
            return
        }
        val current = display.mode
        val best = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate }
            ?: return
        if (attrs.preferredDisplayModeId != best.modeId) {
            window.attributes = attrs.apply { preferredDisplayModeId = best.modeId }
        }
    }
}
// KMK <--
