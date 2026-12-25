package eu.kanade.presentation.watch

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

// KMK -->
class WatchViewportTest {
    private val screen = WatchViewport(1_000, 700, 20, 72, 32, 110, 320, rtl = false)

    @Test
    fun `all four corners include the actual insets and map back to themselves`() {
        assertEquals(20, screen.x(0))
        assertEquals(648, screen.x(1))
        assertEquals(72, screen.y(0))
        assertEquals(410, screen.y(2))
        for (rtl in listOf(false, true)) {
            val viewport = screen.copy(rtl = rtl)
            for (corner in 0..3) {
                val x = viewport.x(corner)
                val y = viewport.y(corner)
                assertEquals(corner, viewport.nearest(x.toFloat(), y.toFloat()))
                assertEquals(screen.x(if (rtl) corner xor 1 else corner), x)
            }
        }
    }

    @Test
    fun `drag past the bottom uses the same edge as snapping`() {
        assertFalse(screen.pastBottom(490f, 80f))
        assertTrue(screen.pastBottom(491f, 80f))
        assertEquals(0, screen.nearest(-30f, -40f))
        assertEquals(3, screen.nearest(950f, 500f))
    }

    @Test
    fun `video fits without stretching throughout expansion on both displays`() {
        val screens = listOf(screen, screen.copy(width = 904, height = 2316), screen.copy(width = 2160, height = 1856))
        for (viewport in screens) {
            assertEquals(viewport.miniWidth, viewport.frameWidth(0f))
            assertEquals(viewport.miniHeight, viewport.frameHeight(0f))
            assertEquals(viewport.width, viewport.frameWidth(1f))
            assertEquals(viewport.height, viewport.frameHeight(1f))
            for (aspect in listOf(9f / 16, 1f, 4f / 3, 16f / 9, 2.39f)) {
                var previous = 0f
                for (step in 0..120) {
                    val w = viewport.frameWidth(step / 120f)
                    val h = viewport.frameHeight(step / 120f)
                    val scale = viewport.videoScale(w, h, aspect)
                    val videoWidth = minOf(viewport.width.toFloat(), viewport.height * aspect) * scale
                    assertTrue(scale >= previous && scale <= 1f)
                    assertTrue(videoWidth <= w + 0.01f && videoWidth / aspect <= h + 0.01f)
                    previous = scale
                }
                assertEquals(1f, previous)
            }
        }
    }

    @Test
    fun `a short split screen constrains both dimensions and unknown video sizes stay finite`() {
        val short = screen.copy(height = 272)
        assertEquals(160, short.miniWidth)
        assertEquals(90, short.miniHeight)
        for (aspect in listOf(Float.NaN, Float.POSITIVE_INFINITY, 0f)) {
            assertEquals(short.videoScale(160, 90, 16f / 9), short.videoScale(160, 90, aspect))
        }
    }
}
// KMK <--
