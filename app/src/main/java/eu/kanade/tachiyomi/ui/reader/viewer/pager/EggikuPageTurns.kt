package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.view.View
import eu.kanade.domain.ui.UiPreferences
import tachiyomi.presentation.core.components.material.EggikuMotion
import tachiyomi.presentation.core.components.material.EggikuPageTurn
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.abs

// KMK -->

/**
 * Eggiku: how pages turn in the paged reader (Motion > Page turns). Slide is the normal swipe; Curl
 * lifts the page off its spine and turns it over; Flip spins it like a card; Fade cross-fades.
 * [rtl] is for right-to-left reading, where the spine is on the other side.
 */
fun Pager.applyEggikuPageTurn(vertical: Boolean, rtl: Boolean) {
    val motion = EggikuMotion.decode(Injekt.get<UiPreferences>().eggikuMotion().get())
    val turn = when {
        motion.still -> return
        // Big movement off: only the fade stays
        motion.reduceMotion && motion.pageTurn != EggikuPageTurn.FADE -> return
        else -> motion.pageTurn
    }
    if (turn == EggikuPageTurn.SLIDE) return
    // The page being turned away has to be drawn on top
    setPageTransformer(turn == EggikuPageTurn.CURL && !rtl) { page, position ->
        turnPage(page, if (rtl) -position else position, turn, vertical, rtl)
    }
}

private fun turnPage(page: View, position: Float, turn: EggikuPageTurn, vertical: Boolean, rtl: Boolean) {
    // Every page stays where it is; the turn itself does the moving
    if (vertical) {
        page.translationY = -page.height * (if (rtl) -position else position)
    } else {
        page.translationX = -page.width * (if (rtl) -position else position)
    }
    page.rotationX = 0f
    page.rotationY = 0f
    page.scaleX = 1f
    page.scaleY = 1f
    page.alpha = 1f
    if (position <= -1f || position >= 1f) {
        page.alpha = 0f
        return
    }
    when (turn) {
        EggikuPageTurn.FADE -> page.alpha = 1f - abs(position)
        EggikuPageTurn.FLIP -> {
            page.cameraDistance = CAMERA * page.resources.displayMetrics.density
            val angle = position * 180f
            if (vertical) page.rotationX = -angle else page.rotationY = if (rtl) -angle else angle
            page.alpha = if (abs(position) < 0.5f) 1f else 0f
        }
        EggikuPageTurn.CURL -> if (position < 0f) {
            // The page you're leaving lifts off its spine and turns over
            page.cameraDistance = CAMERA * page.resources.displayMetrics.density
            if (vertical) {
                page.pivotY = 0f
                page.rotationX = -position * 90f
            } else {
                page.pivotX = if (rtl) page.width.toFloat() else 0f
                page.pivotY = page.height / 2f
                page.rotationY = if (rtl) -position * 90f else position * 90f
            }
            page.alpha = 1f + position * 0.35f
        } else {
            // The next page waits underneath and settles into place
            val s = 0.94f + 0.06f * (1f - position)
            page.scaleX = s
            page.scaleY = s
        }
        EggikuPageTurn.SLIDE -> Unit
    }
}

private const val CAMERA = 12_000f
// KMK <--
