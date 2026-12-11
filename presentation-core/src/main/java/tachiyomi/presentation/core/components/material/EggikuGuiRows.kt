package tachiyomi.presentation.core.components.material

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// KMK -->

/**
 * A row in a list (settings, updates, extensions, migration, downloads) styled for the GUI on screen:
 * - Floating Islands: every row is its own floating card with a soft rim, with air between them
 * - Aurora: the rows of a group join into one frosted panel, split by hairlines
 * - Classic: [classic], which is the row as it was before GUIs
 *
 * Plain colours only (no blur), so long lists stay smooth to fling.
 *
 * @param index the row's place in its group
 * @param count how many rows the group has
 */
@Composable
fun Modifier.eggikuGuiRow(
    index: Int,
    count: Int,
    classic: @Composable Modifier.() -> Modifier = { this },
): Modifier {
    val gui = eggikuGui
    if (gui == EggikuGui.CUSTOM || !LocalGlassEnabled.current) return classic()
    val scheme = MaterialTheme.colorScheme
    val alpha = eggikuCardAlpha()
    return when (gui) {
        EggikuGui.FLOATING_ISLANDS -> {
            val shape = RoundedCornerShape(LocalEggikuCorners.current.card + 4.dp)
            this
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .clip(shape)
                .background(scheme.surfaceContainer.copy(alpha = 0.9f * alpha), shape)
                .border(1.dp, scheme.onSurface.copy(alpha = 0.07f), shape)
        }
        else -> {
            val shape = auroraSegment(index, count)
            val line = scheme.onSurface.copy(alpha = 0.08f)
            this
                .padding(horizontal = 16.dp)
                .padding(bottom = if (index == count - 1) 6.dp else 0.dp)
                .clip(shape)
                .background(scheme.surfaceContainerHigh.copy(alpha = 0.72f * alpha), shape)
                .drawBehind {
                    if (index > 0) {
                        drawLine(line, Offset(16.dp.toPx(), 0f), Offset(size.width - 16.dp.toPx(), 0f), 1f)
                    }
                }
        }
    }
}

/** Aurora's panel: big corners at the ends of a group, square in between */
private fun auroraSegment(index: Int, count: Int): Shape {
    val big = 22.dp
    return RoundedCornerShape(
        topStart = if (index == 0) big else 0.dp,
        topEnd = if (index == 0) big else 0.dp,
        bottomStart = if (index == count - 1) big else 0.dp,
        bottomEnd = if (index == count - 1) big else 0.dp,
    )
}
// KMK <--
