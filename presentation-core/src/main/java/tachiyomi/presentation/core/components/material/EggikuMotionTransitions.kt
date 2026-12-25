package tachiyomi.presentation.core.components.material

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.Alignment

// KMK -->
// Eggiku: the everyday ways things come and go, so they all share the Motion setting: a quick
// spring on Full, a plain fade on Calm, and nothing at all on Off.

fun EggikuMotion.fadeIn(millis: Int = 160): EnterTransition = fadeIn(tween(millis))

fun EggikuMotion.fadeOut(millis: Int = 130): ExitTransition = fadeOut(tween(millis))

/** Slides in from [offset] of its own height and settles */
fun EggikuMotion.slideIn(offset: (Int) -> Int): EnterTransition =
    if (reduceMotion) fadeIn() else slideInVertically(spring(), offset) + fadeIn()

fun EggikuMotion.slideOut(offset: (Int) -> Int): ExitTransition =
    if (reduceMotion) fadeOut() else slideOutVertically(tween(180), offset) + fadeOut()

/** Opens up in a column, pushing the rest aside */
fun EggikuMotion.growIn(from: Alignment.Vertical = Alignment.Bottom): EnterTransition =
    expandVertically(spring(), expandFrom = from) + fadeIn()

fun EggikuMotion.shrinkOut(towards: Alignment.Vertical = Alignment.Bottom): ExitTransition =
    shrinkVertically(tween(180), shrinkTowards = towards) + fadeOut()
// KMK <--
