package eu.kanade.presentation.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration

// KMK -->

/**
 * Eggiku press-and-slide menus. Hold a menu button, slide your finger over the items (each one
 * lights up with a small tick as you pass it) and let go to pick the one under your finger.
 * Let go somewhere else after sliding and the menu closes. A normal tap still just opens it.
 *
 * Works across windows (dropdowns and sheets are popups) because everything is measured in
 * screen coordinates.
 */
object EggikuSlideSelect {

    private class Target(val bounds: Rect, val onSelect: () -> Unit)

    private val targets = mutableStateMapOf<Any, Target>()

    /** Key of the item under the finger while sliding, for highlighting */
    var hovered by mutableStateOf<Any?>(null)
        private set

    /** True while a finger is down on a trigger and sliding is possible */
    var active by mutableStateOf(false)
        private set

    internal fun register(key: Any, bounds: Rect, onSelect: () -> Unit) {
        targets[key] = Target(bounds, onSelect)
    }

    internal fun unregister(key: Any) {
        targets.remove(key)
        if (hovered == key) hovered = null
    }

    internal fun begin() {
        active = true
        hovered = null
    }

    /** Updates what's under the finger; true when it moved onto a different item */
    internal fun move(screen: Offset): Boolean {
        val key = targets.entries.lastOrNull { it.value.bounds.contains(screen) }?.key
        val changed = key != hovered
        hovered = key
        return changed && key != null
    }

    /** Ends the slide. Picks the hovered item if there is one; returns whether one was picked */
    internal fun end(): Boolean {
        val target = hovered?.let { targets[it] }
        active = false
        hovered = null
        target?.onSelect?.invoke()
        return target != null
    }

    internal fun cancel() {
        active = false
        hovered = null
    }
}

private fun LayoutCoordinates.screenBounds(): Rect {
    val topLeft = localToScreen(Offset.Zero)
    return Rect(topLeft, Size(size.width.toFloat(), size.height.toFloat()))
}

/**
 * Makes this the button that opens a slide menu. [onOpen] runs on a tap, or as soon as the
 * finger is held or starts sliding. [onCancel] runs when a slide ends away from every item.
 * With [holdOnly], a quick swipe is left alone (so a scrolling row still scrolls) and sliding
 * only starts after a hold.
 */
fun Modifier.eggikuSlideTrigger(
    enabled: Boolean = true,
    holdOnly: Boolean = false,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
): Modifier = composed {
    val haptics = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current
    val open by rememberUpdatedState(onOpen)
    val cancel by rememberUpdatedState(onCancel)
    var origin by remember { mutableStateOf<LayoutCoordinates?>(null) }
    this
        .onGloballyPositioned { origin = it }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!holdOnly) down.consume()
                var sliding = false
                var opened = false
                // Wait for a hold, a slide, or the finger lifting (a tap). Null means it was held.
                val lifted: Boolean? = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    var result: Boolean? = null
                    while (result == null) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            change?.consume()
                            result = true
                        } else if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                            sliding = true
                            result = false
                        }
                    }
                    result
                }
                if (lifted == true) {
                    open()
                    return@awaitEachGesture
                }
                // A quick swipe on a scrolling row: let the row have it
                if (holdOnly && lifted == false) return@awaitEachGesture
                // Held or sliding: open now and follow the finger
                open()
                opened = true
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                EggikuSlideSelect.begin()
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    change.consume()
                    val coordinates = origin
                    if (coordinates != null && coordinates.isAttached) {
                        val screen = coordinates.localToScreen(change.position)
                        if (EggikuSlideSelect.move(screen)) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                            sliding = true
                        }
                    }
                    if (!change.pressed) break
                }
                val picked = EggikuSlideSelect.end()
                // Slid around and let go on nothing: close the menu. A plain hold leaves it open.
                if (opened && sliding && !picked) cancel()
            }
        }
}

/** Makes this item pickable by sliding onto it from a [eggikuSlideTrigger] */
@Composable
fun Modifier.eggikuSlideTarget(key: Any, onSelect: () -> Unit): Modifier {
    val select by rememberUpdatedState(onSelect)
    DisposableEffect(key) {
        onDispose { EggikuSlideSelect.unregister(key) }
    }
    return this.onGloballyPositioned { coordinates ->
        if (coordinates.isAttached) EggikuSlideSelect.register(key, coordinates.screenBounds()) { select() }
    }
}

/** True while the finger is sliding over this item */
fun eggikuSlideHovered(key: Any): Boolean = EggikuSlideSelect.active && EggikuSlideSelect.hovered == key
// KMK <--
