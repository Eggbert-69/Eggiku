package eu.kanade.tachiyomi.ui.reader.eggiku

import android.content.res.Resources
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.MotionEvent
import eu.kanade.tachiyomi.util.system.EggikuFoldState
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.abs
import kotlin.math.hypot

// KMK -->

/**
 * Eggiku scroll ring support. Bluetooth scroll rings (like the T02) don't send real scroll
 * events: each roll of the wheel is a fake, very fast finger swipe, which the reader turns into a
 * huge fling. Ring mode catches those swipes before the page sees them and turns each one into a
 * smooth, fixed-size step instead. Finger touches are never affected.
 */
object EggikuRing {

    private val preferenceStore: PreferenceStore by lazy { Injekt.get() }

    fun enabled() = preferenceStore.getBoolean("eggiku_ring_enabled", true)

    /** The ring learned on the calibration page (InputDevice descriptor), empty until then */
    fun deviceDescriptor() = preferenceStore.getString("eggiku_ring_device", "")

    fun deviceName() = preferenceStore.getString("eggiku_ring_device_name", "")

    /** How far one roll moves a long strip, as a percent of the screen height */
    fun stepFolded() = preferenceStore.getInt("eggiku_ring_step_folded", 55)

    fun stepUnfolded() = preferenceStore.getInt("eggiku_ring_step_unfolded", 45)

    fun step() = if (EggikuFoldState.isUnfolded()) stepUnfolded() else stepFolded()

    /** How long one step takes to glide, in milliseconds */
    fun speedMs() = preferenceStore.getInt("eggiku_ring_speed_ms", 280)

    /** Flips which way counts as forward, per mode (short video = up/down, E-book = left/right) */
    fun invertVertical() = preferenceStore.getBoolean("eggiku_ring_invert_vertical", false)

    fun invertHorizontal() = preferenceStore.getBoolean("eggiku_ring_invert_horizontal", false)

    fun singlePress() = preferenceStore.getEnum("eggiku_ring_single_press", PressAction.MENU)

    fun doublePress() = preferenceStore.getEnum("eggiku_ring_double_press", PressAction.MUSIC)

    /** The one-time "ring found" hint in the reader */
    fun hintShown() = preferenceStore.getBoolean("eggiku_ring_hint_shown", false)

    const val STEP_MIN = 20
    const val STEP_MAX = 100
    const val SPEED_MIN = 120
    const val SPEED_MAX = 700

    enum class PressAction { MENU, MUSIC, NEXT, PREVIOUS, NOTHING }

    enum class Axis { VERTICAL, HORIZONTAL }

    sealed interface Gesture {
        val device: InputDevice?

        /** A roll of the wheel. [negative] = the fake finger moved up (or left) */
        data class Roll(val axis: Axis, val negative: Boolean, override val device: InputDevice?) : Gesture

        data class Press(val double: Boolean, override val device: InputDevice?) : Gesture
    }

    /** Whether a roll moves deeper into the chapter, after the per-mode flip */
    fun isForward(roll: Gesture.Roll): Boolean = when (roll.axis) {
        // Swiping up (or left, like turning a book page) goes forward
        Axis.VERTICAL -> roll.negative != invertVertical().get()
        Axis.HORIZONTAL -> roll.negative != invertHorizontal().get()
    }

    private val KNOWN_NAMES = listOf("t02", "ring", "tiktok", "page turner", "page-turner", "remote", "scroll")

    /** Something that could be a ring: a real, non-built-in device (used while calibrating) */
    fun isCandidate(device: InputDevice?): Boolean {
        device ?: return false
        if (device.isVirtual) return false
        val name = device.name.orEmpty().lowercase()
        if (KNOWN_NAMES.any { name.contains(it) }) return true
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && device.isExternal
    }

    /** Whether input from [device] should be treated as the ring in the reader */
    fun isRing(device: InputDevice?): Boolean {
        device ?: return false
        if (!enabled().get() || device.isVirtual) return false
        val saved = deviceDescriptor().get()
        if (saved.isNotEmpty() && device.descriptor == saved) return true
        val name = device.name.orEmpty().lowercase()
        if (KNOWN_NAMES.any { name.contains(it) }) return true
        // An unknown external touch screen is almost certainly a ring or page turner
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            device.isExternal &&
            device.supportsSource(InputDevice.SOURCE_TOUCHSCREEN)
    }

    fun remember(device: InputDevice?) {
        device ?: return
        deviceDescriptor().set(device.descriptor)
        deviceName().set(device.name.orEmpty())
    }

    fun forget() {
        deviceDescriptor().delete()
        deviceName().delete()
    }

    /**
     * Turns the ring's raw touches into rolls and presses. Feed it every touch with [onTouch]; it
     * swallows the ring's (returns true) and leaves everything else alone.
     */
    class Reader(
        private val accept: (InputDevice?) -> Boolean = EggikuRing::isRing,
        private val onGesture: (Gesture) -> Unit,
    ) {
        private val handler = Handler(Looper.getMainLooper())

        /** One fake finger: where it went down and whether it already counted as a roll */
        private class Contact(val startX: Float, val startY: Float, var fired: Boolean = false)

        // Fast rolls can overlap, so each fake finger is followed on its own
        private val contacts = HashMap<Int, Contact>()
        private var pendingPresses = 0
        private var pressDevice: InputDevice? = null
        private val firePress = Runnable {
            val count = pendingPresses
            pendingPresses = 0
            if (count > 0) onGesture(Gesture.Press(double = false, device = pressDevice))
        }

        fun onTouch(ev: MotionEvent): Boolean {
            val device = ev.device
            if (!accept(device)) return false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    contacts.clear()
                    start(ev, 0)
                }
                MotionEvent.ACTION_POINTER_DOWN -> start(ev, ev.actionIndex)
                MotionEvent.ACTION_MOVE -> {
                    // A roll counts as soon as it has clearly moved, without waiting for the lift
                    for (i in 0 until ev.pointerCount) {
                        val contact = contacts[ev.getPointerId(i)] ?: continue
                        if (contact.fired) continue
                        val (dx, dy) = travel(ev, i, contact)
                        if (hypot(dx, dy) >= ROLL_DP * density()) {
                            contact.fired = true
                            roll(dx, dy, device)
                        }
                    }
                }
                MotionEvent.ACTION_POINTER_UP -> finish(ev, ev.actionIndex, device)
                MotionEvent.ACTION_UP -> {
                    finish(ev, ev.actionIndex, device)
                    contacts.clear()
                }
                MotionEvent.ACTION_CANCEL -> contacts.clear()
            }
            return true
        }

        private fun start(ev: MotionEvent, index: Int) {
            val (x, y) = rawPoint(ev, index)
            contacts[ev.getPointerId(index)] = Contact(x, y)
        }

        private fun finish(ev: MotionEvent, index: Int, device: InputDevice?) {
            val contact = contacts.remove(ev.getPointerId(index)) ?: return
            if (contact.fired) return
            val (dx, dy) = travel(ev, index, contact)
            if (hypot(dx, dy) < TAP_SLOP_DP * density()) press(device) else roll(dx, dy, device)
        }

        private fun travel(ev: MotionEvent, index: Int, contact: Contact): Pair<Float, Float> {
            val (x, y) = rawPoint(ev, index)
            return (x - contact.startX) to (y - contact.startY)
        }

        // Screen position of one finger (rawX/rawY only cover the first finger before Android 10)
        private fun rawPoint(ev: MotionEvent, index: Int): Pair<Float, Float> =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ev.getRawX(index) to ev.getRawY(index)
            } else {
                (ev.getX(index) + ev.rawX - ev.x) to (ev.getY(index) + ev.rawY - ev.y)
            }

        private fun density() = Resources.getSystem().displayMetrics.density

        /** Mouse-style rings send wheel events instead of swipes */
        fun onGenericMotion(ev: MotionEvent): Boolean {
            if (ev.actionMasked != MotionEvent.ACTION_SCROLL || !accept(ev.device)) return false
            val v = ev.getAxisValue(MotionEvent.AXIS_VSCROLL)
            val h = ev.getAxisValue(MotionEvent.AXIS_HSCROLL)
            if (v == 0f && h == 0f) return true
            // Wheel down reads like a finger swiping up
            if (abs(v) >= abs(h)) {
                onGesture(Gesture.Roll(Axis.VERTICAL, negative = v < 0, device = ev.device))
            } else {
                onGesture(Gesture.Roll(Axis.HORIZONTAL, negative = h > 0, device = ev.device))
            }
            return true
        }

        private fun press(device: InputDevice?) {
            pressDevice = device
            pendingPresses++
            handler.removeCallbacks(firePress)
            if (pendingPresses >= 2) {
                pendingPresses = 0
                onGesture(Gesture.Press(double = true, device = device))
            } else {
                handler.postDelayed(firePress, DOUBLE_PRESS_MS)
            }
        }

        private fun roll(dx: Float, dy: Float, device: InputDevice?) {
            val roll = if (abs(dy) >= abs(dx)) {
                Gesture.Roll(Axis.VERTICAL, negative = dy < 0, device = device)
            } else {
                Gesture.Roll(Axis.HORIZONTAL, negative = dx < 0, device = device)
            }
            onGesture(roll)
        }

        fun release() {
            handler.removeCallbacks(firePress)
            pendingPresses = 0
            contacts.clear()
        }
    }

    /** Set by the calibration page so it gets the ring's touches anywhere in the app */
    @Volatile var calibrationReader: Reader? = null

    private const val TAP_SLOP_DP = 24f

    /** How far a fake swipe travels before it counts as a roll */
    private const val ROLL_DP = 36f
    private const val DOUBLE_PRESS_MS = 300L
}
// KMK <--
