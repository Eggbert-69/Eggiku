package tachiyomi.presentation.core.components.material

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.roundToInt

// KMK -->

/** How fast every Eggiku animation runs */
enum class EggikuMotionSpeed(val factor: Float) {
    RELAXED(1.5f),
    NORMAL(1f),
    QUICK(0.6f),
    INSTANT(0f),
}

/** How much springy animations overshoot */
enum class EggikuBounce(val damping: Float) {
    CALM(1f),
    SPRINGY(0.6f),
    EXTRA(0.4f),
}

/** Opening and closing screens */
enum class EggikuScreenMotion { SLIDE, FADE_RISE, ZOOM, SHARED }

/** Switching tabs */
enum class EggikuTabMotion { INSTANT, CROSSFADE, SLIDE, BOUNCE }

/** Library covers and list rows */
enum class EggikuListMotion { CASCADE, FADE, SQUISH, OFF }

/** What a tap looks like */
enum class EggikuTapMotion { SPRING, RIPPLE, GLOW }

/** Sheets, menus and dialogs opening */
enum class EggikuSheetMotion { SLIDE, POP, DROP }

/** Turning pages in the paged reader */
enum class EggikuPageTurn { SLIDE, CURL, FLIP, FADE }

/** The reader menu coming and going */
enum class EggikuReaderMenuMotion { SLIDE, FADE, FLOAT }

/** Earning a badge */
enum class EggikuBadgeMotion { CONFETTI, SPOTLIGHT, STAMP }

/** Ranking up */
enum class EggikuRankMotion { BURST, CRACK }

/**
 * Eggiku: every animation choice from the theme customizer's Motion tab, in one place. Read once at
 * the app's root like the other Style choices, so changes apply after a save (and a quick reload).
 */
@Immutable
data class EggikuMotion(
    val speed: EggikuMotionSpeed = EggikuMotionSpeed.NORMAL,
    val bounce: EggikuBounce = EggikuBounce.SPRINGY,
    /** Big movement off, fades kept */
    val reduceMotion: Boolean = false,
    val screen: EggikuScreenMotion = EggikuScreenMotion.SLIDE,
    val tab: EggikuTabMotion = EggikuTabMotion.BOUNCE,
    val list: EggikuListMotion = EggikuListMotion.OFF,
    val tap: EggikuTapMotion = EggikuTapMotion.RIPPLE,
    val haptics: Boolean = false,
    val sheet: EggikuSheetMotion = EggikuSheetMotion.SLIDE,
    val pageTurn: EggikuPageTurn = EggikuPageTurn.SLIDE,
    val readerMenu: EggikuReaderMenuMotion = EggikuReaderMenuMotion.SLIDE,
    val badge: EggikuBadgeMotion = EggikuBadgeMotion.CONFETTI,
    val rank: EggikuRankMotion = EggikuRankMotion.BURST,
    val egglingIdle: Boolean = true,
    val themeReveal: Boolean = true,
) {
    /** Nothing moves at all */
    val still: Boolean get() = speed == EggikuMotionSpeed.INSTANT

    /** A duration in this speed */
    fun ms(base: Int): Int = (base * speed.factor).roundToInt()

    fun <T> tween(base: Int, delay: Int = 0): FiniteAnimationSpec<T> = if (still) {
        snap()
    } else {
        androidx.compose.animation.core.tween(ms(base), ms(delay), FastOutSlowInEasing)
    }

    /** A spring with this bounciness and speed; calm when big movement is reduced */
    fun <T> spring(
        stiffness: Float = Spring.StiffnessMediumLow,
        visibilityThreshold: T? = null,
    ): FiniteAnimationSpec<T> = if (still) {
        snap()
    } else {
        androidx.compose.animation.core.spring(
            dampingRatio = if (reduceMotion) 1f else bounce.damping,
            stiffness = stiffness / (speed.factor * speed.factor),
            visibilityThreshold = visibilityThreshold,
        )
    }

    fun encode(): String = listOf(
        "speed" to speed.name,
        "bounce" to bounce.name,
        "reduce" to reduceMotion.toString(),
        "screen" to screen.name,
        "tab" to tab.name,
        "list" to list.name,
        "tap" to tap.name,
        "haptics" to haptics.toString(),
        "sheet" to sheet.name,
        "page" to pageTurn.name,
        "readerMenu" to readerMenu.name,
        "badge" to badge.name,
        "rank" to rank.name,
        "eggling" to egglingIdle.toString(),
        "reveal" to themeReveal.toString(),
    ).joinToString(";") { (key, value) -> "$key=$value" }

    companion object {
        fun decode(raw: String): EggikuMotion {
            val map = raw.split(';').mapNotNull { part ->
                val at = part.indexOf('=')
                if (at <= 0) null else part.substring(0, at) to part.substring(at + 1)
            }.toMap()
            val d = EggikuMotion()
            return EggikuMotion(
                speed = enumOr(map["speed"], d.speed),
                bounce = enumOr(map["bounce"], d.bounce),
                reduceMotion = map["reduce"]?.toBooleanStrictOrNull() ?: d.reduceMotion,
                screen = enumOr(map["screen"], d.screen),
                tab = enumOr(map["tab"], d.tab),
                list = enumOr(map["list"], d.list),
                tap = enumOr(map["tap"], d.tap),
                haptics = map["haptics"]?.toBooleanStrictOrNull() ?: d.haptics,
                sheet = enumOr(map["sheet"], d.sheet),
                pageTurn = enumOr(map["page"], d.pageTurn),
                readerMenu = enumOr(map["readerMenu"], d.readerMenu),
                badge = enumOr(map["badge"], d.badge),
                rank = enumOr(map["rank"], d.rank),
                egglingIdle = map["eggling"]?.toBooleanStrictOrNull() ?: d.egglingIdle,
                themeReveal = map["reveal"]?.toBooleanStrictOrNull() ?: d.themeReveal,
            )
        }

        private inline fun <reified E : Enum<E>> enumOr(value: String?, default: E): E =
            value?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
    }
}

val LocalEggikuMotion = staticCompositionLocalOf { EggikuMotion() }

/** Where the last finger came down, as a fraction of the screen (for Zoom and the theme reveal) */
object EggikuLastTap {
    var x: Float = 0.5f
        private set
    var y: Float = 0.5f
        private set

    fun set(fractionX: Float, fractionY: Float) {
        x = fractionX.coerceIn(0f, 1f)
        y = fractionY.coerceIn(0f, 1f)
    }
}
// KMK <--
