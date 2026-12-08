package tachiyomi.presentation.core.components.material

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// KMK -->

/**
 * The screen layouts a GUI brings: its own tab bar, Library, History, reader menus and series page.
 * GUIs that share a family share layouts (Floating and Pearl Islands, Aurora Glass and Night Aurora).
 */
enum class EggikuLayout {
    /** Floating Islands, Pearl Islands */
    ISLANDS,

    /** Midnight Ink */
    INK,

    /** Aurora Glass, Night Aurora */
    AURORA,

    /** Ink Glass: Midnight Ink's layouts inside dark glass */
    INK_GLASS,

    /** Gallery: cover art first */
    GALLERY,

    /** Custom: the layouts from before GUIs */
    CLASSIC,
    ;

    /** Midnight Ink and Ink Glass share the editorial layouts */
    val isInk: Boolean
        get() = this == INK || this == INK_GLASS
}

val EggikuGui.layout: EggikuLayout
    get() = when (this) {
        EggikuGui.FLOATING_ISLANDS, EggikuGui.PEARL_ISLANDS -> EggikuLayout.ISLANDS
        EggikuGui.MIDNIGHT_INK -> EggikuLayout.INK
        EggikuGui.AURORA_GLASS, EggikuGui.NIGHT_AURORA -> EggikuLayout.AURORA
        EggikuGui.INK_GLASS -> EggikuLayout.INK_GLASS
        EggikuGui.GALLERY -> EggikuLayout.GALLERY
        EggikuGui.CUSTOM -> EggikuLayout.CLASSIC
    }

/** The layouts of the GUI on screen now */
val eggikuLayout: EggikuLayout
    @Composable
    @ReadOnlyComposable
    get() = LocalEggikuGui.current.layout

/** A thin line, for the Ink layouts */
@Composable
fun EggikuHairline(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
) {
    HorizontalDivider(modifier = modifier, thickness = 0.5.dp, color = color)
}

/** Small spaced-out capitals, like the Ink tab bar and reader buttons */
fun eggikuInkLabel(base: TextStyle): TextStyle = base.copy(
    fontWeight = FontWeight.Medium,
    letterSpacing = 1.6.sp,
)

/** Serif labels, for the slim Ink Glass and Gallery tab bar */
fun eggikuSerifLabel(base: TextStyle): TextStyle = base.copy(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.Normal,
)
// KMK <--
