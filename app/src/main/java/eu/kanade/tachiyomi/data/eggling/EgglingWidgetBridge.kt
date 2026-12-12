package eu.kanade.tachiyomi.data.eggling

import android.app.Application
import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import eu.kanade.presentation.eggling.EgglingLook
import eu.kanade.presentation.eggling.STILL_AT
import eu.kanade.presentation.eggling.drawEggling
import eu.kanade.presentation.eggling.look
import eu.kanade.presentation.eggling.moodText
import eu.kanade.presentation.eggling.titleText
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.presentation.widget.eggiku.EgglingWidget
import tachiyomi.presentation.widget.eggiku.EgglingWidgetData
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

// KMK -->

/** Draws your Eggling into a picture for the home screen widget, with its name and mood */
object EgglingWidgetBridge {

    suspend fun update() {
        withIOContext {
            try {
                val app = Injekt.get<Application>()
                val state = Eggling.state.value ?: Eggling.refresh()
                val file = File(app.filesDir, "eggling_widget.png")
                val picture = render(app.resources, state.look(), SIZE)
                file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
                EgglingWidgetData.image().set(file.absolutePath)
                EgglingWidgetData.title().set(state.titleText(app))
                EgglingWidgetData.line().set(state.moodText(app))
                EgglingWidget.refresh(app)
            } catch (_: Exception) {
                // The widget is a nice-to-have; never let it break reading
            }
        }
    }

    /** The Eggling as a square picture */
    fun render(resources: Resources, look: EgglingLook, sizePx: Int): Bitmap {
        val art = ImageBitmap.imageResource(resources, look.art)
        val image = ImageBitmap(sizePx, sizePx)
        val size = Size(sizePx.toFloat(), sizePx.toFloat())
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), size) {
            drawEggling(look, art, t = STILL_AT)
        }
        return image.asAndroidBitmap()
    }

    private const val SIZE = 320
}
// KMK <--
