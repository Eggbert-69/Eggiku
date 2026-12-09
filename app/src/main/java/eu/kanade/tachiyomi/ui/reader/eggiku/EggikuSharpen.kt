package eu.kanade.tachiyomi.ui.reader.eggiku

import android.animation.ValueAnimator
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.annotation.RequiresApi
import androidx.lifecycle.LifecycleCoroutineScope
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.lang.ref.WeakReference
import kotlin.math.hypot

// KMK -->
/**
 * Eggiku live sharpening. A small GPU shader runs over the whole reader area, after zoom, so
 * lettering looks crisper at any zoom level. Needs Android 13 or newer; older phones simply
 * don't get it. Strength is saved separately for folded and unfolded.
 *
 * "Text only" (the default) looks around each pixel for the look of a speech bubble or caption:
 * mostly white, little colour, few mid-greys. Only there does it sharpen fully; shaded, toned and
 * coloured artwork gets little or nothing. In every mode it sharpens brightness only (no colour
 * fringes) and never pushes a pixel past its neighbours (no white outlines). "Ink boost" darkens
 * near-black strokes inside text areas so small lettering reads bolder.
 */
object EggikuSharpen {

    /** True while the "hold to compare" button is pressed, which shows the page without sharpening */
    val comparing = MutableStateFlow(false)

    val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !shaderBroken

    // Strength at 100% on the slider, and how wide (in screen pixels) the edges it looks for are.
    // Pages are usually stretched to fit the screen, so their edges are a few pixels wide; a
    // 1-pixel filter barely touches them, which is why the radius is wider than one pixel.
    private const val MAX_AMOUNT = 2.5f
    private const val RADIUS_PX = 2f

    // How far (in screen pixels) it looks around each pixel to decide whether it's in a text area
    private const val TEXT_NEAR_PX = 8f
    private const val TEXT_FAR_PX = 16f

    private const val SHADER = """
        uniform shader content;
        uniform float amount;
        uniform float radius;
        uniform float2 size;
        uniform float textOnly;
        uniform float ink;
        uniform float nearR;
        uniform float farR;

        float3 at(float2 p) {
            return float3(content.eval(clamp(p, float2(0.5), size - float2(0.5))).rgb);
        }

        float lum(float3 c) {
            return dot(c, float3(0.299, 0.587, 0.114));
        }

        // Average brightness of 8 points on a circle, also tracking the darkest and brightest
        float ring(float2 c, float r, inout float lo, inout float hi) {
            float sum = 0.0;
            for (int i = 0; i < 8; i++) {
                float a = float(i) * 0.7853982;
                float y = lum(at(c + float2(cos(a), sin(a)) * r));
                lo = min(lo, y);
                hi = max(hi, y);
                sum += y;
            }
            return sum / 8.0;
        }

        // Counts how much of a circle is paper-white, mid-grey (or screentone), and how colourful it is
        float3 survey(float2 c, float r, float offset) {
            float3 acc = float3(0.0);
            for (int i = 0; i < 8; i++) {
                float a = (float(i) + offset) * 0.7853982;
                // Two points a dot-width apart, averaged: screentone dots blend into mid-grey here
                // while white bubble paper stays white, which is how tones are told apart from text
                float2 q = c + float2(cos(a), sin(a)) * r;
                float3 p = (at(q - float2(1.5)) + at(q + float2(1.5))) * 0.5;
                float y = lum(p);
                acc.x += step(0.78, y);
                acc.y += step(0.3, y) * (1.0 - step(0.72, y));
                acc.z += max(p.r, max(p.g, p.b)) - min(p.r, min(p.g, p.b));
            }
            return acc;
        }

        half4 main(float2 c) {
            float4 o = float4(content.eval(c));
            float y = lum(o.rgb);

            float lo = y;
            float hi = y;
            float nearAvg = ring(c, radius, lo, hi);
            float lo2 = y;
            float hi2 = y;
            float farAvg = ring(c, radius * 2.0, lo2, hi2);
            float blur = y * 0.25 + nearAvg * 0.5 + farAvg * 0.25;
            float detail = y - blur;
            float grain = smoothstep(0.004, 0.03, abs(detail));

            float mask = 1.0;
            if (textOnly > 0.5) {
                float3 s = survey(c, (nearR + farR) * 0.5, 0.5) / 8.0;
                float paper = smoothstep(0.45, 0.7, s.x);
                float noTones = 1.0 - smoothstep(0.15, 0.35, s.y);
                float noColour = 1.0 - smoothstep(0.08, 0.2, s.z);
                mask = paper * noTones * noColour;
            }

            float sharp = y + detail * grain * amount * mask;
            sharp = clamp(sharp, lo - 0.02, hi + 0.02);
            float dark = 1.0 - smoothstep(0.15, 0.55, sharp);
            sharp -= ink * mask * dark * sharp * 0.6;

            float3 rgb = o.rgb + (sharp - y);
            return half4(clamp(rgb, float3(0.0), float3(o.a)), o.a);
        }
    """

    // The older, simpler filter, used only if the phone can't compile the one above
    private const val BASIC_SHADER = """
        uniform shader content;
        uniform float amount;
        uniform float radius;
        uniform float2 size;

        half3 at(float2 p) {
            return content.eval(clamp(p, float2(0.5), size - float2(0.5))).rgb;
        }

        half3 ring(float2 c, float r) {
            half3 sides = at(c + float2(r, 0.0)) + at(c - float2(r, 0.0)) +
                at(c + float2(0.0, r)) + at(c - float2(0.0, r));
            half3 corners = at(c + float2(r, r)) + at(c + float2(-r, r)) +
                at(c + float2(r, -r)) + at(c + float2(-r, -r));
            return (sides * 2.0 + corners) / 12.0;
        }

        half4 main(float2 c) {
            half4 o = content.eval(c);
            half3 blur = o.rgb * 0.25 + ring(c, radius) * 0.5 + ring(c, radius * 2.0) * 0.25;
            half3 detail = o.rgb - blur;
            half3 grain = smoothstep(half3(0.004), half3(0.03), abs(detail));
            half3 sharp = o.rgb + detail * grain * amount;
            return half4(clamp(sharp, half3(0.0), half3(o.a)), o.a);
        }
    """

    private data class Settings(val strength: Int, val textOnly: Boolean, val ink: Boolean)

    // While the page moves (scrolling, flinging, zooming, turning pages) sharpening fades off, then
    // fades back once it has been still for a moment. A moving page sits between whole pixels, so
    // the sharpened edges shift from frame to frame and shimmer; a still page has nothing to shimmer.
    private const val SETTLE_MS = 150L
    private const val FADE_MS = 120L

    private var target: WeakReference<View>? = null
    private var current = Settings(0, textOnly = true, ink = true)
    private var fade = 1f
    private var fadeAnimator: ValueAnimator? = null
    private var moving = false
    private var fingerDown = false
    private var downX = 0f
    private var downY = 0f
    private var touchSlop = 0
    private val settle = Runnable {
        moving = false
        fadeTo(1f)
    }

    /** From the reader's touch handling: a drag, pinch or swipe counts as moving */
    fun onTouch(ev: MotionEvent) {
        if (!isSupported || current.strength <= 0) return
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fingerDown = true
                downX = ev.x
                downY = ev.y
            }
            MotionEvent.ACTION_POINTER_DOWN -> startMoving()
            MotionEvent.ACTION_MOVE -> {
                if (ev.pointerCount > 1 || hypot(ev.x - downX, ev.y - downY) > touchSlop) startMoving()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                fingerDown = false
                if (moving) scheduleSettle()
            }
        }
    }

    /** Movement that didn't come from a finger (scroll ring steps): fade off, then settle back */
    fun nudged() {
        if (!isSupported || current.strength <= 0 || fingerDown) return
        startMoving()
    }

    private fun startMoving() {
        val view = target?.get() ?: return
        view.removeCallbacks(settle)
        if (!moving) {
            moving = true
            fadeTo(0f)
        }
        if (!fingerDown) scheduleSettle()
    }

    private fun scheduleSettle() {
        val view = target?.get() ?: return
        view.removeCallbacks(settle)
        view.postDelayed(settle, SETTLE_MS)
    }

    private fun fadeTo(to: Float) {
        val view = target?.get() ?: return
        fadeAnimator?.cancel()
        if (fade == to) return
        fadeAnimator = ValueAnimator.ofFloat(fade, to).apply {
            duration = FADE_MS
            addUpdateListener {
                fade = it.animatedValue as Float
                apply(view, current)
            }
            start()
        }
    }

    fun attach(view: View, scope: LifecycleCoroutineScope) {
        if (!isSupported) return
        val preferences = Injekt.get<ReaderPreferences>()
        target = WeakReference(view)
        touchSlop = ViewConfiguration.get(view.context).scaledTouchSlop
        fade = 1f
        moving = false
        view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> apply(v, current) }
        // Long-strip scrolling, flings, page turns and auto-scroll all report as scrolls
        view.viewTreeObserver.addOnScrollChangedListener {
            if (current.strength > 0) startMoving()
        }
        combine(
            preferences.eggikuSharpen().changes(),
            preferences.eggikuSharpenTextOnly().changes(),
            preferences.eggikuInkBoost().changes(),
            comparing,
        ) { strength, textOnly, ink, compare ->
            Settings(if (compare) 0 else strength, textOnly, ink)
        }
            .onEach {
                current = it
                apply(view, it)
            }
            .launchIn(scope)
    }

    // Some Android versions only understand the older "sample(shader, point)" spelling. Remember
    // which one works; if the full filter won't compile, fall back to the basic one, and if
    // nothing does, sharpening quietly turns itself off instead of crashing.
    private var shaderSource: String? = null
    private var shaderIsBasic = false
    private var shaderBroken = false

    // One compiled shader, reused: the fade changes its strength every frame
    private var cachedShader: RuntimeShader? = null

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun createShader(): RuntimeShader? {
        if (shaderBroken) return null
        cachedShader?.let { return it }
        shaderSource?.let { return RuntimeShader(it).also { shader -> cachedShader = shader } }
        val candidates = listOf(SHADER to false, BASIC_SHADER to true).flatMap { (source, basic) ->
            listOf(source to basic, source.replace("content.eval(", "sample(content, ") to basic)
        }
        for ((source, basic) in candidates) {
            try {
                return RuntimeShader(source).also {
                    shaderSource = source
                    shaderIsBasic = basic
                    cachedShader = it
                }
            } catch (e: IllegalArgumentException) {
                logcat(LogPriority.WARN, e) { "Eggiku sharpen shader didn't compile" }
            }
        }
        shaderBroken = true
        return null
    }

    private fun apply(view: View, settings: Settings) {
        if (!isSupported) return
        applyEffect(view, settings)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun applyEffect(view: View, settings: Settings) {
        val strength = settings.strength * fade
        if (strength <= 0.5f || view.width == 0 || view.height == 0) {
            view.setRenderEffect(null)
            return
        }
        val shader = createShader() ?: run {
            view.setRenderEffect(null)
            return
        }
        try {
            shader.apply {
                setFloatUniform("amount", strength / 100f * MAX_AMOUNT)
                setFloatUniform("radius", RADIUS_PX)
                setFloatUniform("size", view.width.toFloat(), view.height.toFloat())
                if (!shaderIsBasic) {
                    setFloatUniform("textOnly", if (settings.textOnly) 1f else 0f)
                    setFloatUniform("ink", if (settings.textOnly && settings.ink) strength / 100f else 0f)
                    setFloatUniform("nearR", TEXT_NEAR_PX)
                    setFloatUniform("farR", TEXT_FAR_PX)
                }
            }
            view.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"))
        } catch (e: IllegalArgumentException) {
            logcat(LogPriority.WARN, e) { "Eggiku sharpen shader couldn't be applied" }
            shaderBroken = true
            view.setRenderEffect(null)
        }
    }
}
// KMK <--
