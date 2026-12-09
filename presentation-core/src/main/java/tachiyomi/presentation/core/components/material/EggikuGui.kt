package tachiyomi.presentation.core.components.material

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// KMK -->

/**
 * Eggiku GUI: how every screen is laid out (Settings > Appearance > GUI). Colors always come from the
 * theme, so every GUI works with every theme.
 */
@Immutable
data class EggikuGuiLook(
    val corners: EggikuCorners,
    /** 0..100, like the theme customizer's glass slider */
    val glassStrength: Int,
    /** 0..100 */
    val glassTint: Int,
    val topBar: EggikuTopBarStyle,
    /** Moving theme-colored clouds behind everything */
    val mesh: Boolean,
    /** Serif headings and titles */
    val serif: Boolean,
    /** true: always dark; null: follows Settings > Appearance > Dark mode */
    val dark: Boolean?,
    /** Pure black backgrounds when dark */
    val trueBlack: Boolean,
)

enum class EggikuGui(val look: EggikuGuiLook?) {
    /** Glass cards and grids, with a floating tab bar */
    FLOATING_ISLANDS(
        EggikuGuiLook(
            corners = EggikuCorners.BUBBLY,
            glassStrength = 50,
            glassTint = 15,
            topBar = EggikuTopBarStyle.FROSTED,
            mesh = false,
            serif = false,
            dark = null,
            trueBlack = false,
        ),
    ),

    /** A magazine: masthead and tabs on top, numbered lists, serif type, thin lines */
    MIDNIGHT_INK(
        EggikuGuiLook(
            corners = EggikuCorners.SHARP,
            glassStrength = 10,
            glassTint = 0,
            topBar = EggikuTopBarStyle.FADE,
            mesh = false,
            serif = true,
            dark = true,
            trueBlack = true,
        ),
    ),

    /** Streaming-style shelves of covers over color clouds */
    AURORA(
        EggikuGuiLook(
            corners = EggikuCorners.BUBBLY,
            glassStrength = 70,
            glassTint = 10,
            topBar = EggikuTopBarStyle.FROSTED,
            mesh = true,
            serif = false,
            dark = null,
            trueBlack = true,
        ),
    ),

    /** Classic: Eggiku's layouts from before GUIs, with your own theme customizer Style */
    CUSTOM(null),
    ;

    companion object {
        /** The ones you can pick, in order */
        val styles: List<EggikuGui> = listOf(CUSTOM, FLOATING_ISLANDS, MIDNIGHT_INK, AURORA)

        /** Picks from the first GUI update, mapped onto the GUIs that are left */
        fun fromLegacy(name: String): EggikuGui = when (name) {
            "FLOATING_ISLANDS", "PEARL_ISLANDS" -> FLOATING_ISLANDS
            "MIDNIGHT_INK", "INK_GLASS" -> MIDNIGHT_INK
            "AURORA_GLASS", "NIGHT_AURORA", "GALLERY" -> AURORA
            else -> CUSTOM
        }
    }
}

/** The GUI on screen right now (Classic when none was picked) */
val LocalEggikuGui = staticCompositionLocalOf { EggikuGui.CUSTOM }

/** Small spaced-out capitals, for Midnight Ink's tabs, labels and buttons */
fun eggikuInkLabel(base: TextStyle): TextStyle = base.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp)

/** The GUI on screen right now */
val eggikuGui: EggikuGui
    @Composable
    @ReadOnlyComposable
    get() = LocalEggikuGui.current
// KMK <--
