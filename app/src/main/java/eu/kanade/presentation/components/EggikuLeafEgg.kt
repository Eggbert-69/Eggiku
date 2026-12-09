package eu.kanade.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// KMK -->
/**
 * Eggiku's Super battery saver mark: an egg with a leaf growing out of its top. Tinted like any
 * other icon.
 */
val EggikuLeafEgg: ImageVector by lazy {
    ImageVector.Builder(
        name = "EggikuLeafEgg",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        // The egg
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 6.5f)
            curveTo(8.6f, 6.5f, 5.5f, 11.2f, 5.5f, 15f)
            curveTo(5.5f, 18.6f, 8.4f, 21.5f, 12f, 21.5f)
            curveTo(15.6f, 21.5f, 18.5f, 18.6f, 18.5f, 15f)
            curveTo(18.5f, 11.2f, 15.4f, 6.5f, 12f, 6.5f)
            close()
        }
        // The leaf on top
        path(fill = SolidColor(Color.Black)) {
            moveTo(12.6f, 6.2f)
            curveTo(12.6f, 3.9f, 14.4f, 2.2f, 17.6f, 2.2f)
            curveTo(17.6f, 4.6f, 15.8f, 6.4f, 12.6f, 6.2f)
            close()
        }
    }.build()
}
// KMK <--
