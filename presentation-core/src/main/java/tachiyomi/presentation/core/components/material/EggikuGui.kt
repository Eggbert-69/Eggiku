package tachiyomi.presentation.core.components.material

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

// KMK -->

/**
 * Eggiku GUI: the shape, glass and layout of every screen (Settings > Appearance > GUI). Colors
 * always come from the theme, so every GUI works with every theme.
 */
@Immutable
data class EggikuGuiLook(
    val corners: EggikuCorners,
    /** 0..100, like the theme customizer's glass slider */
    val glassStrength: Int,
    /** 0..100 */
    val glassTint: Int,
    val flatTabBar: Boolean,
    val topBar: EggikuTopBarStyle,
    val compactLists: Boolean,
    /** Moving theme-colored clouds behind everything */
    val mesh: Boolean,
    /** Serif headings and titles */
    val serif: Boolean,
    /** true: always dark, false: always light */
    val dark: Boolean,
    /** Pure black backgrounds when dark */
    val trueBlack: Boolean,
)

enum class EggikuGui(val look: EggikuGuiLook?) {
    /** Dark glass bubbles floating over everything */
    FLOATING_ISLANDS(
        EggikuGuiLook(
            corners = EggikuCorners.BUBBLY,
            glassStrength = 50,
            glassTint = 15,
            flatTabBar = false,
            topBar = EggikuTopBarStyle.FROSTED,
            compactLists = false,
            mesh = false,
            serif = false,
            dark = true,
            trueBlack = false,
        ),
    ),

    /** Pure black, big serif type, thin lines */
    MIDNIGHT_INK(
        EggikuGuiLook(
            corners = EggikuCorners.SHARP,
            glassStrength = 10,
            glassTint = 0,
            flatTabBar = true,
            topBar = EggikuTopBarStyle.FADE,
            compactLists = true,
            mesh = false,
            serif = true,
            dark = true,
            trueBlack = true,
        ),
    ),

    /** Bright frosted glass over color clouds */
    AURORA_GLASS(
        EggikuGuiLook(
            corners = EggikuCorners.BUBBLY,
            glassStrength = 75,
            glassTint = 10,
            flatTabBar = false,
            topBar = EggikuTopBarStyle.FROSTED,
            compactLists = false,
            mesh = true,
            serif = false,
            dark = false,
            trueBlack = false,
        ),
    ),

    /** Serif titles inside dark floating glass */
    INK_GLASS(
        EggikuGuiLook(
            corners = EggikuCorners.SOFT,
            glassStrength = 45,
            glassTint = 8,
            flatTabBar = false,
            topBar = EggikuTopBarStyle.FROSTED,
            compactLists = false,
            mesh = false,
            serif = true,
            dark = true,
            trueBlack = true,
        ),
    ),

    /** Color clouds glowing on true black */
    NIGHT_AURORA(
        EggikuGuiLook(
            corners = EggikuCorners.BUBBLY,
            glassStrength = 70,
            glassTint = 10,
            flatTabBar = false,
            topBar = EggikuTopBarStyle.FROSTED,
            compactLists = false,
            mesh = true,
            serif = false,
            dark = true,
            trueBlack = true,
        ),
    ),

    /** Milky glass on a light background, made for daytime */
    PEARL_ISLANDS(
        EggikuGuiLook(
            corners = EggikuCorners.BUBBLY,
            glassStrength = 40,
            glassTint = 10,
            flatTabBar = false,
            topBar = EggikuTopBarStyle.FROSTED,
            compactLists = false,
            mesh = false,
            serif = false,
            dark = false,
            trueBlack = false,
        ),
    ),

    /** Cover art first, glowing in its own color */
    GALLERY(
        EggikuGuiLook(
            corners = EggikuCorners.SOFT,
            glassStrength = 50,
            glassTint = 0,
            flatTabBar = false,
            topBar = EggikuTopBarStyle.FADE,
            compactLists = false,
            mesh = false,
            serif = true,
            dark = true,
            trueBlack = true,
        ),
    ),

    /** Whatever you set up in the theme customizer */
    CUSTOM(null),
    ;

    companion object {
        /** The ones you can pick, in order */
        val styles: List<EggikuGui> = entries.filter { it.look != null }
    }
}

/** The GUI on screen right now (Custom when none was picked) */
val LocalEggikuGui = staticCompositionLocalOf { EggikuGui.CUSTOM }
// KMK <--
