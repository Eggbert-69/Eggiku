package eu.kanade.presentation.components

import android.app.Activity
import android.graphics.Bitmap
import android.view.MotionEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.core.view.drawToBitmap
import eu.kanade.domain.ui.UiPreferences
import tachiyomi.presentation.core.components.material.EggikuLastTap
import tachiyomi.presentation.core.components.material.EggikuMotion
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.hypot
import kotlin.math.max

// KMK -->

/**
 * Eggiku: switching themes reloads the screen. Just before it does, this takes a picture of the
 * old colors; after the reload the picture is shown on top and a circle of the new colors spreads
 * out from where you tapped.
 */
object EggikuThemeReveal {
    private var pending: Bitmap? = null
    private var fromX = 0.5f
    private var fromY = 0.5f

    /** Remembers where a finger came down, so the circle starts there */
    fun onTouch(activity: Activity, event: MotionEvent) {
        if (event.actionMasked != MotionEvent.ACTION_DOWN) return
        val view = activity.window.decorView
        if (view.width == 0 || view.height == 0) return
        EggikuLastTap.set(event.rawX / view.width, event.rawY / view.height)
    }

    /** Called just before the screen reloads */
    fun capture(activity: Activity) {
        val motion = EggikuMotion.decode(Injekt.get<UiPreferences>().eggikuMotion().get())
        if (!motion.themeReveal || motion.still) return
        val view = activity.window.decorView
        if (view.width == 0 || view.height == 0) return
        pending?.recycle()
        pending = try {
            view.drawToBitmap()
        } catch (_: Exception) {
            null
        }
        fromX = EggikuLastTap.x
        fromY = EggikuLastTap.y
    }

    internal fun take(): Triple<Bitmap, Float, Float>? {
        val shot = pending ?: return null
        pending = null
        return Triple(shot, fromX, fromY)
    }
}

/** Shows the old colors and opens a growing circle of the new ones */
@Composable
fun EggikuThemeRevealOverlay(modifier: Modifier = Modifier) {
    val motion = LocalEggikuMotion.current
    val taken = remember { EggikuThemeReveal.take() } ?: return
    val (shot, fromX, fromY) = taken
    val image = remember(shot) { shot.asImageBitmap() }
    val progress = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, motion.tween(REVEAL_MILLIS))
        done = true
    }
    if (done) return
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() },
    ) {
        // The picture is of the whole window; line it up with the window, not this box
        translate(left = -origin.x, top = -origin.y) {
            val center = Offset(image.width * fromX, image.height * fromY)
            val reach = hypot(max(center.x, image.width - center.x), max(center.y, image.height - center.y))
            val hole = Path().apply { addOval(Rect(center, reach * progress.value)) }
            clipPath(hole, ClipOp.Difference) {
                drawImage(image)
            }
        }
    }
}

private const val REVEAL_MILLIS = 650
// KMK <--
