package eu.kanade.presentation.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.tachiyomi.data.watch.EggikuWatchPlayer
import eu.kanade.tachiyomi.util.system.rememberSuperSaver
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.LocalEggikuEffect
import tachiyomi.presentation.core.components.material.LocalEggikuEffectColors
import tachiyomi.presentation.core.components.material.LocalEggikuEffectMotion
import tachiyomi.presentation.core.components.material.LocalEggikuEffectStrength
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.rememberReduceMotion
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/**
 * Eggiku: turns on the current theme's effect for everything inside. Motion pauses on battery
 * saver, while the phone is hot (the same signal Cool egg mode uses) and when animations are off.
 */
@Composable
fun EggikuEffectsProvider(content: @Composable () -> Unit) {
    val prefs = remember { Injekt.get<UiPreferences>() }
    // Read once: changing these restarts the screen, so nothing at the root of the app changes in use
    val on = remember { prefs.themeEffects().get() }
    val strength = remember { prefs.effectStrength().get() }
    val effectColors = remember { prefs.effectColors().get() }
    val isDark = isSystemInDarkTheme()
    val effect = remember(on, isDark) {
        if (!on) return@remember null
        val theme = prefs.effectiveTheme(isDark)
        // Your own theme uses whichever effect you picked for it in the theme customizer
        val name = if (theme == AppTheme.CUSTOM) prefs.customThemeEffect().get() else theme.name
        EggikuEffect.entries.firstOrNull { it.name == name }
    }
    // Backgrounds are their own switch, so Calm leaves them moving. Off, a hot phone, either battery
    // saver, the phone's own "Remove animations" and a video on top hold them still.
    val motion = effect != null && !LocalEggikuMotion.current.still && !rememberReduceMotion() &&
        !rememberPowerPaused() && !rememberSuperSaver() && !videoCoversApp()
    CompositionLocalProvider(
        LocalEggikuEffect provides effect,
        LocalEggikuEffectMotion provides motion,
        LocalEggikuEffectStrength provides strength,
        LocalEggikuEffectColors provides effectColors,
        content = content,
    )
}

/** Keep decorative animations out of the movie, including system picture-in-picture. */
@Composable
internal fun videoCoversApp(): Boolean {
    val mode by EggikuWatchPlayer.mode.collectAsState()
    val pip by EggikuWatchPlayer.inPictureInPicture.collectAsState()
    return mode == EggikuWatchPlayer.Mode.FULL || pip
}

/** True on battery saver or while the phone is running hot */
@Composable
internal fun rememberPowerPaused(): Boolean {
    val context = LocalContext.current
    val power = remember { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
    fun hot() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
        power.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
    var paused by remember { mutableStateOf(power.isPowerSaveMode || hot()) }
    DisposableEffect(power) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                paused = power.isPowerSaveMode || hot()
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PowerManager.OnThermalStatusChangedListener { paused = power.isPowerSaveMode || hot() }
                // The system can refuse this, and it runs behind every screen, so that mustn't crash the app
                .also { runCatching { power.addThermalStatusListener(ContextCompat.getMainExecutor(context), it) } }
        } else {
            null
        }
        onDispose {
            context.unregisterReceiver(receiver)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && thermal != null) {
                runCatching { power.removeThermalStatusListener(thermal) }
            }
        }
    }
    return paused
}
// KMK <--
