package eu.kanade.presentation.watch

import kotlin.math.min
import kotlin.math.roundToInt

// KMK -->
/** Pixel bounds shared by the mini player, its drag targets and the return trip to full screen. */
internal data class WatchViewport(
    val width: Int,
    val height: Int,
    private val left: Int,
    private val top: Int,
    private val right: Int,
    private val bottom: Int,
    private val preferredWidth: Int,
    private val rtl: Boolean,
) {
    private val startX = left.coerceIn(0, width - 1)
    private val startY = top.coerceIn(0, height - 1)
    private val availableWidth = (width - right - startX).coerceAtLeast(1)
    private val availableHeight = (height - bottom - startY).coerceAtLeast(1)
    val miniWidth = minOf(preferredWidth, availableWidth, availableHeight * 16 / 9).coerceAtLeast(1)
    val miniHeight = (miniWidth * 9f / 16).roundToInt().coerceAtLeast(1)
    private val endX = startX + availableWidth - miniWidth
    private val endY = startY + availableHeight - miniHeight

    // 0/1 = top start/end, 2/3 = bottom start/end. Drag offsets are always physical pixels.
    fun x(corner: Int) = if ((corner % 2 == 0) xor rtl) startX else endX

    fun y(corner: Int) = if (corner < 2) startY else endY

    fun nearest(x: Float, y: Float): Int {
        val row = if (y < (startY + endY) / 2f) 0 else 2
        return row + if ((x < (startX + endX) / 2f) xor rtl) 0 else 1
    }

    fun pastBottom(y: Float, threshold: Float) = y > endY + threshold

    fun frameWidth(progress: Float) = miniWidth + ((width - miniWidth) * progress).roundToInt()

    fun frameHeight(progress: Float) = miniHeight + ((height - miniHeight) * progress).roundToInt()

    /** Scale a full-size FIT video uniformly. Only the black letterbox bars may be clipped. */
    fun videoScale(frameWidth: Int, frameHeight: Int, aspect: Float): Float {
        val ratio = aspect.takeIf { it.isFinite() && it > 0f } ?: (16f / 9f)
        return min(frameWidth.toFloat(), frameHeight * ratio) / min(width.toFloat(), height * ratio)
    }
}
// KMK <--
