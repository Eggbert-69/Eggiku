package eu.kanade.presentation.manga.components

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Rect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt

// KMK -->
/**
 * Eggiku "cover grows": the series page's cover grows into the reader when you start or continue
 * reading. The series page marks where its cover is with [eggikuCoverSpot]; starting the reader
 * from that page then scales the reader up out of that spot.
 */
object EggikuCoverLaunch {

    /** Off while Motion is Calm or Off, Super battery saver is on, or the phone's animations are off */
    @Volatile
    var allowed: Boolean = true

    @Volatile
    private var spot: Rect? = null

    @Volatile
    private var spotAt: Long = 0L

    internal fun mark(rect: Rect) {
        spot = rect
        spotAt = System.currentTimeMillis()
    }

    /** Forgets the cover, so a reader started from somewhere else doesn't grow out of it */
    fun clear() {
        spot = null
    }

    /** Starts the reader growing out of the series cover, or plainly when there's no cover to grow from */
    fun startReader(context: Context, intent: Intent) {
        val activity = context.findActivity()
        val rect = spot?.takeIf { allowed && System.currentTimeMillis() - spotAt < MAX_AGE_MS }
        val view = activity?.window?.decorView
        if (activity == null || rect == null || view == null || rect.width() <= 0 || rect.height() <= 0) {
            context.startActivity(intent)
            return
        }
        val options = ActivityOptions.makeScaleUpAnimation(view, rect.left, rect.top, rect.width(), rect.height())
        activity.startActivity(intent, options.toBundle())
    }

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    /** A cover seen longer ago than this has probably scrolled away or been left */
    private const val MAX_AGE_MS = 10 * 60 * 1000L
}

/** Marks the series page's cover as the spot the reader grows out of */
fun Modifier.eggikuCoverSpot(): Modifier = onGloballyPositioned { coordinates ->
    if (!coordinates.isAttached) return@onGloballyPositioned
    val bounds = coordinates.boundsInWindow()
    if (bounds.width > 0f && bounds.height > 0f) {
        EggikuCoverLaunch.mark(
            Rect(
                bounds.left.roundToInt(),
                bounds.top.roundToInt(),
                bounds.right.roundToInt(),
                bounds.bottom.roundToInt(),
            ),
        )
    }
}
// KMK <--
