package tachiyomi.presentation.core.components.material

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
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

/**
 * The Motion switch on the Look screen. Full plays your Motion choices; Calm keeps fades but drops
 * the jiggles and big moves; Off stops everything. Battery saver, a hot phone and Super battery saver
 * step it down by themselves.
 */
enum class EggikuMotionLevel { FULL, CALM, OFF }

/** Opening and closing screens */
enum class EggikuScreenMotion { SLIDE, FADE_RISE, ZOOM, SHARED }

/** Switching tabs */
enum class EggikuTabMotion { INSTANT, CROSSFADE, SLIDE, BOUNCE }

/** Library covers and list rows arriving when a list loads (SQUISH is old, read as OFF) */
enum class EggikuListMotion { CASCADE, FADE, SQUISH, OFF }

/** What a tap looks like. SPRING squishes cards and covers; rows keep the ripple */
enum class EggikuTapMotion { SPRING, RIPPLE, GLOW }

/** The four looks: each sets every choice at once */
enum class EggikuMotionLook { SMOOTH, SNAPPY, PLAYFUL, MINIMAL }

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
    /** The look this started from; the choices below may have been fine-tuned since */
    val look: EggikuMotionLook = EggikuMotionLook.SMOOTH,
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
    /** Badges and rank ups shown on screen */
    val celebrate: Boolean = true,
) {
    /** How many choices differ from the look this started from */
    fun changesFromLook(): Int {
        val base = preset(look)
        return listOf(
            screen to base.screen, tab to base.tab, list to base.list, tap to base.tap, sheet to base.sheet,
            pageTurn to base.pageTurn, readerMenu to base.readerMenu, badge to base.badge, rank to base.rank,
        ).count { (a, b) -> a != b }
    }

    /** Picks a look, keeping the on/off extras as they are */
    fun withLook(next: EggikuMotionLook): EggikuMotion = preset(next).copy(
        haptics = haptics,
        egglingIdle = egglingIdle,
        themeReveal = themeReveal,
        celebrate = celebrate,
    )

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

    /** These choices played at [level]: Calm drops the jiggles and big moves, Off stops everything */
    fun atLevel(level: EggikuMotionLevel): EggikuMotion = when (level) {
        EggikuMotionLevel.FULL -> this
        EggikuMotionLevel.CALM -> copy(
            bounce = EggikuBounce.CALM,
            reduceMotion = true,
            speed = if (speed == EggikuMotionSpeed.INSTANT) speed else EggikuMotionSpeed.QUICK,
            list = EggikuListMotion.OFF,
            tap = if (tap == EggikuTapMotion.SPRING) EggikuTapMotion.RIPPLE else tap,
            egglingIdle = false,
        )
        EggikuMotionLevel.OFF -> copy(speed = EggikuMotionSpeed.INSTANT, egglingIdle = false, themeReveal = false)
    }

    fun encode(): String = listOf(
        "look" to look.name,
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
        "celebrate" to celebrate.toString(),
    ).joinToString(";") { (key, value) -> "$key=$value" }

    companion object {
        /** Everything each look sets */
        fun preset(look: EggikuMotionLook): EggikuMotion = when (look) {
            EggikuMotionLook.SMOOTH -> EggikuMotion(
                look = look,
                speed = EggikuMotionSpeed.NORMAL,
                bounce = EggikuBounce.CALM,
                screen = EggikuScreenMotion.SLIDE,
                tab = EggikuTabMotion.CROSSFADE,
                list = EggikuListMotion.FADE,
                tap = EggikuTapMotion.RIPPLE,
                sheet = EggikuSheetMotion.SLIDE,
                pageTurn = EggikuPageTurn.SLIDE,
                readerMenu = EggikuReaderMenuMotion.FADE,
                badge = EggikuBadgeMotion.SPOTLIGHT,
                rank = EggikuRankMotion.BURST,
            )
            // Eggiku's own: one quick spring with a little settle jiggle on everything, and the
            // cover grows from the Library into the series page
            EggikuMotionLook.SNAPPY -> EggikuMotion(
                look = look,
                speed = EggikuMotionSpeed.QUICK,
                bounce = EggikuBounce.SPRINGY,
                screen = EggikuScreenMotion.SHARED,
                tab = EggikuTabMotion.BOUNCE,
                list = EggikuListMotion.FADE,
                tap = EggikuTapMotion.SPRING,
                sheet = EggikuSheetMotion.POP,
                pageTurn = EggikuPageTurn.SLIDE,
                readerMenu = EggikuReaderMenuMotion.FLOAT,
                badge = EggikuBadgeMotion.STAMP,
                rank = EggikuRankMotion.BURST,
            )
            EggikuMotionLook.PLAYFUL -> EggikuMotion(
                look = look,
                speed = EggikuMotionSpeed.NORMAL,
                bounce = EggikuBounce.SPRINGY,
                screen = EggikuScreenMotion.ZOOM,
                tab = EggikuTabMotion.BOUNCE,
                list = EggikuListMotion.CASCADE,
                tap = EggikuTapMotion.SPRING,
                sheet = EggikuSheetMotion.POP,
                pageTurn = EggikuPageTurn.SLIDE,
                readerMenu = EggikuReaderMenuMotion.FLOAT,
                badge = EggikuBadgeMotion.CONFETTI,
                rank = EggikuRankMotion.CRACK,
            )
            EggikuMotionLook.MINIMAL -> EggikuMotion(
                look = look,
                speed = EggikuMotionSpeed.NORMAL,
                bounce = EggikuBounce.CALM,
                reduceMotion = true,
                screen = EggikuScreenMotion.FADE_RISE,
                tab = EggikuTabMotion.CROSSFADE,
                list = EggikuListMotion.FADE,
                tap = EggikuTapMotion.RIPPLE,
                sheet = EggikuSheetMotion.SLIDE,
                pageTurn = EggikuPageTurn.FADE,
                readerMenu = EggikuReaderMenuMotion.FADE,
                badge = EggikuBadgeMotion.SPOTLIGHT,
                rank = EggikuRankMotion.BURST,
            )
        }

        fun decode(raw: String): EggikuMotion {
            if (raw.isBlank()) return preset(EggikuMotionLook.SNAPPY)
            val map = raw.split(';').mapNotNull { part ->
                val at = part.indexOf('=')
                if (at <= 0) null else part.substring(0, at) to part.substring(at + 1)
            }.toMap()
            val look = enumOr(map["look"], EggikuMotionLook.SNAPPY)
            val d = preset(look)
            return EggikuMotion(
                look = look,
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
                celebrate = map["celebrate"]?.toBooleanStrictOrNull() ?: d.celebrate,
            )
        }

        private inline fun <reified E : Enum<E>> enumOr(value: String?, default: E): E =
            value?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
    }
}

val LocalEggikuMotion = staticCompositionLocalOf { EggikuMotion() }

/**
 * AnimatedContent may evaluate its spec several times for one change. Decide once per destination
 * and only record committed navigation. Each tab bar and navigator has its own clock.
 */
@Composable
fun rememberRapidNavigation(key: String): Boolean {
    val history = remember { NavigationHistory(key) }
    val time = remember(key) { System.nanoTime() }
    val rapid = remember(key) { history.lastChange?.let { time - it < 350_000_000L } == true }
    SideEffect {
        if (key != history.key) {
            history.key = key
            history.lastChange = time
        }
    }
    return rapid
}

private class NavigationHistory(var key: String) {
    var lastChange: Long? = null
}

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
