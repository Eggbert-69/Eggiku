package eu.kanade.tachiyomi.ui.reader.eggiku

import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

private val preferences: ReaderPreferences by lazy { Injekt.get() }

/**
 * Eggiku read time that ignores an untouched screen.
 *
 * Every touch, key press, page change, and auto-scroll or tilt-to-scroll marks the reader as
 * active. If nothing happens for the idle limit (Reader settings, 30 seconds by default), the
 * clock pauses there and picks up again on the next sign of life.
 */
object EggikuReadClock : EggikuReadTimer({ preferences.eggikuIdleCutoffSeconds().get() * 1_000L })

/** The counting itself, safe to call from any thread. A limit of 0 never pauses. */
open class EggikuReadTimer(private val idleLimitMs: () -> Long) {

    /** Time read, and the chapter it belongs to when that was known at the start */
    data class Stretch(val chapterId: Long?, val ms: Long)

    private var chapterId: Long? = null

    /** Time already counted before the last pause */
    private var creditedMs = 0L

    /** Start of the stretch that is still going, or null when the clock is stopped */
    private var stretchStart: Long? = null

    private var lastActive = 0L

    @Synchronized
    fun start(chapterId: Long? = null, now: Long = System.currentTimeMillis()) {
        this.chapterId = chapterId
        creditedMs = 0L
        stretchStart = now
        lastActive = now
    }

    /** Something happened in the reader */
    @Synchronized
    fun ping(now: Long = System.currentTimeMillis()) {
        val start = stretchStart ?: return
        val end = countedUntil(now)
        if (end < now) {
            creditedMs += (end - start).coerceAtLeast(0)
            stretchStart = now
        }
        lastActive = now
    }

    /** Counted time so far, without stopping the clock */
    @Synchronized
    fun peek(now: Long = System.currentTimeMillis()): Stretch {
        val start = stretchStart ?: return Stretch(chapterId, 0L)
        return Stretch(chapterId, creditedMs + (countedUntil(now) - start).coerceAtLeast(0))
    }

    /** Stops the clock and hands back the counted time. Stopping it again gives 0. */
    @Synchronized
    fun stop(now: Long = System.currentTimeMillis()): Stretch {
        val total = peek(now)
        stretchStart = null
        creditedMs = 0L
        return total
    }

    private fun countedUntil(now: Long): Long {
        val limit = idleLimitMs()
        return if (limit > 0) minOf(now, lastActive + limit) else now
    }
}
// KMK <--
