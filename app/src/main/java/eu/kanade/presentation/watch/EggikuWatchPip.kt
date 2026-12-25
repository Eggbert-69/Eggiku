package eu.kanade.presentation.watch

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.util.Rational
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import eu.kanade.tachiyomi.data.watch.EggikuWatchPlayer
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** Eggiku Watch: picture-in-picture when you leave the app mid-video */
object EggikuWatchPip {

    private fun params(): PictureInPictureParams {
        val size = EggikuWatchPlayer.player?.videoSize
        val ratio = if (size != null && size.width > 0 && size.height > 0) {
            // Android only allows shapes between 2.39:1 and 1:2.39
            val w = size.width.toFloat() * size.pixelWidthHeightRatio
            val clamped = (w / size.height).coerceIn(1f / 2.39f, 2.39f)
            Rational((clamped * 1000).toInt(), 1000)
        } else {
            Rational(16, 9)
        }
        return PictureInPictureParams.Builder().setAspectRatio(ratio).build()
    }

    /** Leaving the app mid-video */
    fun enterIfPlaying(activity: Activity) {
        if (!Injekt.get<EggikuWatchPreferences>().pictureInPicture().get()) return
        if (EggikuWatchPlayer.player?.isPlaying != true) return
        enter(activity)
    }

    /** Asked for from the player's menu, so it also works while paused or with the setting off */
    fun enter(activity: Activity) {
        if (EggikuWatchPlayer.mode.value == EggikuWatchPlayer.Mode.HIDDEN) return
        if (!activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        runCatching { activity.enterPictureInPictureMode(params()) }
    }

    fun onModeChanged(activity: Activity, inPip: Boolean) {
        EggikuWatchPlayer.inPictureInPicture.value = inPip
        // Closing the little window stops the activity; pause instead of playing on unseen
        val stopped = (activity as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == false
        if (!inPip && stopped) {
            EggikuWatchPlayer.player?.pause()
            EggikuWatchPlayer.minimize()
        }
    }
}
// KMK <--
