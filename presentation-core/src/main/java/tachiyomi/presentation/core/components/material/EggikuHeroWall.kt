package tachiyomi.presentation.core.components.material

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// KMK -->

/*
 * Eggiku hero scenes, ported from Connectable's hero themes: each matching Comic Universe theme gets its
 * own moving background (webs, reactor rings, rune circles, lightning...) behind the glass.
 *
 * Everything is procedural Canvas drawing. Geometry is rebuilt only when the size, scene or colours
 * change; Paints, Paths and Shaders are cached. Each scene was drawn in its hero's colours, and those are
 * moved onto the theme's own colours here (keeping how light or dark each shade was), so the scenes also
 * follow Effect colors (theme, rainbow, mono).
 */

/** The Comic Universe themes that have a hero scene */
enum class EggikuHeroScene {
    WEBS,
    REACTOR,
    VIBRANIUM,
    RUNES,
    TIMELINE,
    VOLT,
    ECLIPSE,
    FORCE,
    HALFTONE,
    ROCK,
    INCURSION,
}

fun EggikuEffect.heroScene(): EggikuHeroScene? = when (this) {
    EggikuEffect.WEB_SLINGER -> EggikuHeroScene.WEBS
    EggikuEffect.ARC_REACTOR -> EggikuHeroScene.REACTOR
    EggikuEffect.VIBRANIUM -> EggikuHeroScene.VIBRANIUM
    EggikuEffect.MYSTIC_SANCTUM -> EggikuHeroScene.RUNES
    EggikuEffect.CHAOS_HEX -> EggikuHeroScene.TIMELINE
    EggikuEffect.SPEED_FORCE -> EggikuHeroScene.VOLT
    EggikuEffect.LUNAR_VENGEANCE -> EggikuHeroScene.ECLIPSE
    EggikuEffect.EMERALD_OATH -> EggikuHeroScene.FORCE
    EggikuEffect.BEAUTIFUL_CHAOS -> EggikuHeroScene.HALFTONE
    EggikuEffect.UNBREAKABLE -> EggikuHeroScene.ROCK
    EggikuEffect.IMPERIAL_RUIN -> EggikuHeroScene.INCURSION
    else -> null
}

private const val TAU = (2 * PI).toFloat()

private fun ease(x: Float): Float {
    val p = x.coerceIn(0f, 1f)
    return p * p * (3 - 2 * p)
}

private fun span(f: Float, a: Float, b: Float) = ((f - a) / (b - a)).coerceIn(0f, 1f)

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

private fun wave(t: Float, period: Float, phase: Float = 0f) = 0.5f + 0.5f * sin((t / period + phase) * TAU)

/** The theme colours a scene is drawn in (RGB, no alpha) */
class EggikuHeroPalette(
    val primary: Int,
    val secondary: Int,
    val tertiary: Int,
    val light: Int,
    val background: Int,
)

/** Which theme colour stands in for each of a scene's original hero colours */
private enum class Slot { PRIMARY, SECONDARY, TERTIARY, LIGHT, BACKGROUND }

/**
 * Moves a scene's original colours onto the theme's: each original shade goes to the theme colour of its
 * nearest key colour, shifted by how much lighter or darker it was than that key. Greys and whites go to
 * the theme's light colour. Results are cached, so drawing stays allocation-free.
 */
private class Recolor {
    private var keys: IntArray = IntArray(0)
    private var slots: Array<Slot> = emptyArray()
    private var palette: EggikuHeroPalette? = null
    private val cache = HashMap<Int, Int>()
    private val hsvA = FloatArray(3)
    private val hsvB = FloatArray(3)
    private val hsvOut = FloatArray(3)

    fun setup(map: List<Pair<Int, Slot>>, p: EggikuHeroPalette) {
        keys = IntArray(map.size) { map[it].first }
        slots = Array(map.size) { map[it].second }
        palette = p
        cache.clear()
    }

    fun of(rgb: Int): Int {
        val c = rgb and 0xFFFFFF
        return cache.getOrPut(c) { compute(c) }
    }

    private fun slotColor(slot: Slot): Int {
        val p = palette ?: return 0xFFFFFF
        return when (slot) {
            Slot.PRIMARY -> p.primary
            Slot.SECONDARY -> p.secondary
            Slot.TERTIARY -> p.tertiary
            Slot.LIGHT -> p.light
            Slot.BACKGROUND -> p.background
        } and 0xFFFFFF
    }

    private fun compute(c: Int): Int {
        android.graphics.Color.colorToHSV(c or BLACK, hsvA)
        if (hsvA[1] < GREY_SATURATION && hsvA[2] > 0.5f) {
            // whites and pale greys: the theme's light colour, a touch dimmer for darker greys
            android.graphics.Color.colorToHSV(slotColor(Slot.LIGHT) or BLACK, hsvOut)
            hsvOut[2] = (hsvOut[2] - (1f - hsvA[2])).coerceIn(0f, 1f)
            return android.graphics.Color.HSVToColor(hsvOut) and 0xFFFFFF
        }
        var best = 0
        var bestDistance = Int.MAX_VALUE
        for (i in keys.indices) {
            val distance = distance(c, keys[i])
            if (distance < bestDistance) {
                bestDistance = distance
                best = i
            }
        }
        if (keys.isEmpty()) return c
        android.graphics.Color.colorToHSV(keys[best] or BLACK, hsvB)
        android.graphics.Color.colorToHSV(slotColor(slots[best]) or BLACK, hsvOut)
        hsvOut[2] = (hsvOut[2] + (hsvA[2] - hsvB[2])).coerceIn(0f, 1f)
        val saturationScale = if (hsvB[1] > 0.01f) hsvA[1] / hsvB[1] else 1f
        hsvOut[1] = (hsvOut[1] * saturationScale).coerceIn(0f, 1f)
        return android.graphics.Color.HSVToColor(hsvOut) and 0xFFFFFF
    }

    private fun distance(a: Int, b: Int): Int {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return dr * dr + dg * dg + db * db
    }

    companion object {
        private const val BLACK = 0xFF shl 24
        private const val GREY_SATURATION = 0.16f
    }
}

class EggikuHeroWall {

    private var builtScene: EggikuHeroScene? = null
    private var builtPalette: EggikuHeroPalette? = null
    private var w = 0f
    private var h = 0f
    private var m = 0f
    private var d = 1f

    /** Overall strength (Effect strength), multiplied into every alpha */
    private var amp = 1f
    private val rnd = java.util.Random()
    private val recolor = Recolor()
    private val glowCache = HashMap<Int, RadialGradient>()
    private val glowMatrix = Matrix()
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val scratch = Path()
    private val scratch2 = Path()
    private val pm = PathMeasure()
    private val oval = RectF()
    private val mtx = Matrix()

    // per-scene geometry (only the current scene's is built)
    private val paths = ArrayList<Path>()
    private var nums = FloatArray(0)
    private var nums2 = FloatArray(0)
    private val shaders = ArrayList<Shader>()
    private var dots: Bitmap? = null
    private var background = 0

    /** The theme colour standing in for one of the scene's original colours */
    private fun k(rgb: Int) = recolor.of(rgb)

    /** [rgb] (an original scene colour) at alpha [a], recoloured and scaled by the effect strength */
    private fun ca(a: Float, rgb: Int) = (((a * amp).coerceIn(0f, 1f) * 255).toInt() shl 24) or k(rgb)

    /** A colour for a shader: recoloured, but at its own alpha (shaders get the strength through paint alpha) */
    private fun sa(a: Float, rgb: Int) = ((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or k(rgb)

    private fun alpha255(a: Float) = ((a * amp).coerceIn(0f, 1f) * 255).toInt()

    /** Soft round glow from one cached unit gradient per colour, moved into place with a matrix */
    private fun glow(cv: Canvas, x: Float, y: Float, r: Float, rgb: Int, a: Float) {
        val alpha = a * amp
        if (alpha <= 0.003f || r <= 0.5f) return
        val c = k(rgb)
        val sh = glowCache.getOrPut(c) {
            RadialGradient(
                0f,
                0f,
                1f,
                intArrayOf((0xFF shl 24) or c, (0x73 shl 24) or c, c),
                floatArrayOf(0f, 0.4f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        glowMatrix.setScale(r, r)
        glowMatrix.postTranslate(x, y)
        sh.setLocalMatrix(glowMatrix)
        glowPaint.shader = sh
        glowPaint.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        cv.drawCircle(x, y, r, glowPaint)
    }

    fun draw(
        cv: Canvas,
        scene: EggikuHeroScene,
        t: Float,
        width: Float,
        height: Float,
        density: Float,
        strength: Float,
        palette: EggikuHeroPalette,
    ) {
        if (width <= 0f || height <= 0f) return
        amp = strength
        if (scene != builtScene || width != w || height != h || density != d) {
            d = density
            build(scene, width, height)
            builtScene = scene
            builtPalette = null
        }
        if (palette !== builtPalette) {
            // colours change on their own (rainbow mode), so only the colour pieces are redone
            recolor.setup(scene.colorMap(), palette)
            glowCache.clear()
            background = palette.background and 0xFFFFFF
            shaders.clear()
            buildShaders(scene)
            builtPalette = palette
        }
        when (scene) {
            EggikuHeroScene.WEBS -> webs(cv, t)
            EggikuHeroScene.REACTOR -> reactor(cv, t)
            EggikuHeroScene.VIBRANIUM -> vibranium(cv, t)
            EggikuHeroScene.RUNES -> runes(cv, t)
            EggikuHeroScene.TIMELINE -> timeline(cv, t)
            EggikuHeroScene.VOLT -> volt(cv, t)
            EggikuHeroScene.ECLIPSE -> eclipse(cv, t)
            EggikuHeroScene.FORCE -> force(cv, t)
            EggikuHeroScene.HALFTONE -> halftone(cv, t)
            EggikuHeroScene.ROCK -> rock(cv, t)
            EggikuHeroScene.INCURSION -> incursion(cv, t)
        }
        fill.shader = null
        fill.alpha = 255
        line.shader = null
        line.alpha = 255
    }

    /** Each scene's original hero colours, and which theme colour each one becomes */
    private fun EggikuHeroScene.colorMap(): List<Pair<Int, Slot>> = when (this) {
        EggikuHeroScene.WEBS -> listOf(0xE8344A to Slot.PRIMARY, 0x3A7BFF to Slot.SECONDARY)
        EggikuHeroScene.REACTOR -> listOf(0x3FD4FF to Slot.PRIMARY, 0xF4CA78 to Slot.SECONDARY)
        EggikuHeroScene.VIBRANIUM -> listOf(0xC9A1FF to Slot.PRIMARY)
        EggikuHeroScene.RUNES -> listOf(0x4FD08A to Slot.PRIMARY)
        EggikuHeroScene.TIMELINE -> listOf(0xEAD078 to Slot.PRIMARY, 0x86D86A to Slot.SECONDARY)
        EggikuHeroScene.VOLT -> listOf(0x3FE0FF to Slot.PRIMARY, 0xFFE14D to Slot.SECONDARY)
        EggikuHeroScene.ECLIPSE -> listOf(0xE5304B to Slot.PRIMARY)
        EggikuHeroScene.FORCE -> listOf(0x3FC7D9 to Slot.PRIMARY)
        EggikuHeroScene.HALFTONE -> listOf(
            0xE6007E to Slot.PRIMARY,
            0x00A3E0 to Slot.SECONDARY,
            0xFFD400 to Slot.TERTIARY,
        )
        EggikuHeroScene.ROCK -> listOf(
            0x36271A to Slot.BACKGROUND,
            0xFF8A2C to Slot.PRIMARY,
            0x3D6FB8 to Slot.SECONDARY,
            0xF5C997 to Slot.TERTIARY,
        )
        EggikuHeroScene.INCURSION -> listOf(0x7BE58F to Slot.PRIMARY, 0xE5D18A to Slot.SECONDARY)
    }

    private fun build(scene: EggikuHeroScene, width: Float, height: Float) {
        w = width
        h = height
        m = min(width, height)
        paths.clear()
        nums = FloatArray(0)
        nums2 = FloatArray(0)
        rnd.setSeed(scene.name.hashCode().toLong())
        when (scene) {
            EggikuHeroScene.WEBS -> buildWebs()
            EggikuHeroScene.REACTOR -> buildReactor()
            EggikuHeroScene.VIBRANIUM -> buildVibranium()
            EggikuHeroScene.RUNES -> buildRunes()
            EggikuHeroScene.TIMELINE -> buildTimeline()
            EggikuHeroScene.VOLT -> buildVolt()
            EggikuHeroScene.ECLIPSE -> buildEclipse()
            EggikuHeroScene.FORCE -> buildForce()
            EggikuHeroScene.HALFTONE -> buildHalftone()
            EggikuHeroScene.ROCK -> buildRock()
            EggikuHeroScene.INCURSION -> buildIncursion()
        }
    }

    /** The pieces that carry colour, redone whenever the colours change */
    private fun buildShaders(scene: EggikuHeroScene) {
        when (scene) {
            EggikuHeroScene.VIBRANIUM -> {
                val c = k(0xC9A1FF)
                shaders += RadialGradient(
                    0f,
                    0f,
                    1f,
                    intArrayOf(c, c, (0xE6 shl 24) or c, c),
                    floatArrayOf(0f, 0.8f, 0.92f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            EggikuHeroScene.INCURSION -> {
                shaders += SweepGradient(
                    0f,
                    0f,
                    intArrayOf(sa(1f, 0x7BE58F), sa(0.1f, 0x2E6B3A), sa(0.9f, 0xB4E7A0), sa(0.05f, 0x2E6B3A), sa(1f, 0x7BE58F)),
                    null,
                )
                shaders += SweepGradient(
                    0f,
                    0f,
                    intArrayOf(sa(1f, 0xE5D18A), sa(0.08f, 0x6B5A22), sa(0.9f, 0xFFE9A8), sa(0.05f, 0x6B5A22), sa(1f, 0xE5D18A)),
                    null,
                )
            }
            EggikuHeroScene.REACTOR -> {
                shaders += LinearGradient(
                    0f,
                    0f,
                    1f,
                    0f,
                    intArrayOf(sa(0f, 0xFFFFFF), sa(0.1f, 0xFFFFFF), sa(0.06f, 0xF4CA78), sa(0f, 0xF4CA78)),
                    floatArrayOf(0f, 0.45f, 0.6f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            EggikuHeroScene.VOLT -> {
                val c = k(0x3FE0FF)
                shaders += RadialGradient(w * 0.2f, h * 0.25f, w * 0.8f, intArrayOf((0x55 shl 24) or c, c), null, Shader.TileMode.CLAMP)
            }
            EggikuHeroScene.ECLIPSE -> {
                val cx = w / 2
                val cy = h * 0.24f
                val r = m * 0.34f
                val red = k(0xE5304B)
                val pink = k(0xFF6B7F)
                val pale = k(0xF2E9E4)
                shaders += RadialGradient(
                    cx,
                    cy,
                    r * 1.5f,
                    intArrayOf((0x66 shl 24) or red, (0x66 shl 24) or red, red),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
                shaders += SweepGradient(
                    cx,
                    cy,
                    intArrayOf(
                        (0xFF shl 24) or red,
                        (0x1A shl 24) or red,
                        (0xFF shl 24) or pink,
                        (0x0D shl 24) or red,
                        (0xFF shl 24) or red,
                        (0x1A shl 24) or red,
                        (0xFF shl 24) or red,
                    ),
                    floatArrayOf(0f, 0.17f, 0.3f, 0.47f, 0.64f, 0.83f, 1f),
                )
                shaders += SweepGradient(
                    cx,
                    cy,
                    intArrayOf(pale, (0xB3 shl 24) or pale, pale, pale, (0x80 shl 24) or pale, pale),
                    floatArrayOf(0f, 0.06f, 0.14f, 0.55f, 0.6f, 0.67f),
                )
            }
            EggikuHeroScene.HALFTONE -> {
                // one dot per 12dp square, repeated across the screen
                val tile = (12 * d).toInt().coerceAtLeast(4)
                val bmp = Bitmap.createBitmap(tile, tile, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawCircle(
                    tile / 2f,
                    tile / 2f,
                    2.5f * d,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (0x47 shl 24) or k(0xE6007E) },
                )
                dots?.recycle()
                dots = bmp
                shaders += BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            }
            else -> Unit
        }
    }

    private fun r01() = rnd.nextFloat()

    // ── Mystic Sanctum: spinning rune circles ──
    private fun buildRunes() {
        val r1 = 0.44f * m
        val r2 = 0.32f * m
        val r3 = 0.2f * m
        val runes = Path()
        for (i in 0 until 28) {
            val a = i * TAU / 28
            val c = cos(a)
            val s = sin(a)
            val rr = r1 * 0.92f
            val kk = 5.5f * d
            val x = c * rr
            val y = s * rr
            when (i % 4) {
                0 -> {
                    runes.moveTo(c * (rr - kk), s * (rr - kk))
                    runes.lineTo(c * (rr + kk), s * (rr + kk))
                }
                1 -> {
                    runes.moveTo(x + c * kk, y + s * kk)
                    runes.lineTo(x - s * kk, y + c * kk)
                    runes.lineTo(x + s * kk, y - c * kk)
                    runes.close()
                }
                2 -> runes.addCircle(x, y, kk * 0.55f, Path.Direction.CW)
                else -> {
                    runes.moveTo(x - s * kk, y + c * kk)
                    runes.lineTo(x + s * kk, y - c * kk)
                    runes.moveTo(c * (rr - kk), s * (rr - kk))
                    runes.lineTo(x, y)
                }
            }
        }
        runes.addCircle(0f, 0f, r1, Path.Direction.CW)
        runes.addCircle(0f, 0f, r1 * 0.84f, Path.Direction.CW)
        val hex = Path()
        for (n in 0..1) {
            for (j in 0..3) {
                val a = (-90f + 180f * n + j * 120f) * TAU / 360f
                if (j == 0) hex.moveTo(cos(a) * r2, sin(a) * r2) else hex.lineTo(cos(a) * r2, sin(a) * r2)
            }
        }
        hex.addCircle(0f, 0f, r2, Path.Direction.CW)
        for (i in 0 until 12) {
            val a = i * TAU / 12
            hex.addCircle(cos(a) * r2 * 1.1f, sin(a) * r2 * 1.1f, 2.2f * d, Path.Direction.CW)
        }
        val star = Path()
        for (i in 0..8) {
            val a = (i * 3 % 8) * TAU / 8 - TAU / 4
            if (i == 0) star.moveTo(cos(a) * r3, sin(a) * r3) else star.lineTo(cos(a) * r3, sin(a) * r3)
        }
        star.addCircle(0f, 0f, r3 * 1.08f, Path.Direction.CW)
        star.addCircle(0f, 0f, r3 * 0.45f, Path.Direction.CW)
        paths += runes
        paths += hex
        paths += star
    }

    private fun runes(cv: Canvas, t: Float) {
        val cx = w / 2
        val cy = h * 0.34f
        val r1 = 0.44f * m
        val r3 = 0.2f * m
        val b = wave(t, 6f)
        glow(cv, cx, cy, r1 * 1.6f, 0x1E8C55, 0.22f + 0.18f * b)
        cv.save()
        cv.translate(cx, cy)
        cv.save()
        cv.rotate(t * 7f)
        line.color = ca(0.18f, 0x4FD08A)
        line.strokeWidth = 5f * d
        cv.drawPath(paths[0], line)
        line.color = ca(0.5f + 0.15f * b, 0x6FE0A0)
        line.strokeWidth = 1.4f * d
        cv.drawPath(paths[0], line)
        cv.restore()
        // a silver glint running round the outer ring
        oval.set(-r1, -r1, r1, r1)
        line.color = ca(0.32f * wave(t, 4.5f), 0xDDE6E0)
        line.strokeWidth = 2.4f * d
        cv.drawArc(oval, (t * 38f) % 360f, 34f, false, line)
        cv.save()
        cv.rotate(-t * 11f)
        line.color = ca(0.42f + 0.12f * b, 0x5BD496)
        line.strokeWidth = 1.3f * d
        cv.drawPath(paths[1], line)
        cv.restore()
        cv.save()
        cv.rotate(t * 19f)
        line.color = ca(0.38f, 0x8FE6AC)
        line.strokeWidth = 1.2f * d
        cv.drawPath(paths[2], line)
        cv.restore()
        cv.restore()
        glow(cv, cx, cy, r3 * 0.7f, 0x7CFFB0, 0.18f + 0.22f * b)
    }

    // ── Web-Slinger: webs spinning out from the corners ──
    private fun buildWebs() {
        // per web: origin x, y, start angle, length
        nums = floatArrayOf(0f, 0f, 0f, 0.62f * m, w, h, 180f, 0.66f * m, w, 0f, 90f, 0.4f * m)
        for (wi in 0 until 3) {
            val ox = nums[wi * 4]
            val oy = nums[wi * 4 + 1]
            val a0 = nums[wi * 4 + 2]
            val len = nums[wi * 4 + 3]
            for (ring in 1..5) {
                val p = Path()
                val rr = len * ring / 6f
                for (j in 0 until 6) {
                    val aA = (a0 + j * 15f) * TAU / 360f
                    val aB = (a0 + (j + 1) * 15f) * TAU / 360f
                    val x1 = ox + cos(aA) * rr
                    val y1 = oy + sin(aA) * rr
                    val x2 = ox + cos(aB) * rr
                    val y2 = oy + sin(aB) * rr
                    val mx = ox + ((x1 + x2) / 2 - ox) * 0.9f
                    val my = oy + ((y1 + y2) / 2 - oy) * 0.9f
                    if (j == 0) p.moveTo(x1, y1)
                    p.quadTo(mx, my, x2, y2)
                }
                paths += p
            }
        }
    }

    private fun webs(cv: Canvas, t: Float) {
        // two energy trails across the middle
        for (i in 0..1) {
            scratch.reset()
            val y0 = h * (0.56f + 0.1f * i)
            for (s in 0..28) {
                val x = w * s / 28f
                val y = y0 + sin(x / w * 3f * PI.toFloat() + t * 0.55f + i * 2f) * h * 0.035f
                if (s == 0) scratch.moveTo(x, y) else scratch.lineTo(x, y)
            }
            val col = if (i == 0) 0xE8344A else 0x3A7BFF
            val a = 0.5f + 0.5f * wave(t, 7f, i * 0.5f)
            line.color = ca(0.07f * a, col)
            line.strokeWidth = 14f * d
            cv.drawPath(scratch, line)
            line.color = ca(0.22f * a, col)
            line.strokeWidth = 1.6f * d
            cv.drawPath(scratch, line)
        }
        for (wi in 0 until 3) {
            val ox = nums[wi * 4]
            val oy = nums[wi * 4 + 1]
            val a0 = nums[wi * 4 + 2]
            val len = nums[wi * 4 + 3]
            val ph = ((t + wi * 4.3f) % 13f) / 13f
            val fade = 1f - ease(span(ph, 0.8f, 0.96f))
            if (fade <= 0f) continue
            line.strokeWidth = 1.1f * d
            for (j in 0..6) {
                val g = ease(span(ph, j * 0.02f, 0.18f + j * 0.02f))
                if (g <= 0f) continue
                val a = (a0 + j * 15f) * TAU / 360f
                line.color = ca(0.34f * fade, 0xD6DCE6)
                cv.drawLine(ox, oy, ox + cos(a) * len * g, oy + sin(a) * len * g, line)
            }
            for (ring in 0 until 5) {
                val a = span(ph, 0.2f + ring * 0.045f, 0.27f + ring * 0.045f) * fade
                if (a <= 0f) continue
                line.color = ca(0.28f * a, 0xD6DCE6)
                cv.drawPath(paths[wi * 5 + ring], line)
            }
            // a glint travelling out along one strand
            if (ph in 0.3f..0.8f) {
                val q = ((ph - 0.3f) / 0.5f * 2f) % 1f
                val a = (a0 + (2 + wi * 2) * 15f) * TAU / 360f
                glow(
                    cv,
                    ox + cos(a) * len * q,
                    oy + sin(a) * len * q,
                    9f * d,
                    if (wi == 1) 0xFF5A6A else 0x8FC2FF,
                    0.7f * sin(q * PI.toFloat()) * fade,
                )
            }
        }
    }

    // ── Emerald Oath: force-field bubbles swelling and fading ──
    private fun buildForce() {
        nums = FloatArray(6 * 5)
        for (i in 0 until 6) {
            nums[i * 5] = 0.15f + 0.7f * r01()
            nums[i * 5 + 1] = 0.1f + 0.8f * r01()
            nums[i * 5 + 2] = (0.22f + 0.22f * r01()) * m
            nums[i * 5 + 3] = 9f + 5f * r01()
            nums[i * 5 + 4] = r01() * 14f
        }
    }

    private fun force(cv: Canvas, t: Float) {
        for (i in 0 until 6) {
            val x = nums[i * 5] * w
            val y = nums[i * 5 + 1] * h
            val maxR = nums[i * 5 + 2]
            val per = nums[i * 5 + 3]
            val ph = ((t + nums[i * 5 + 4]) % per) / per
            val r = maxR * (0.15f + 0.85f * ph)
            val a = sin(ph * PI.toFloat()) * 0.55f
            glow(cv, x, y, r, 0x3FC7D9, a * 0.16f)
            line.strokeWidth = 1.4f * d
            line.color = ca(a * 0.55f, 0xA5F3FC)
            cv.drawCircle(x, y, r, line)
            line.strokeWidth = 1f * d
            line.color = ca(a * 0.25f, 0xA5F3FC)
            cv.drawCircle(x, y, r * 0.78f, line)
            line.color = ca(a * 0.14f, 0xC7E8FF)
            cv.drawCircle(x, y, r * 0.58f, line)
            oval.set(x - r * 0.84f, y - r * 0.84f, x + r * 0.84f, y + r * 0.84f)
            line.color = ca(a * 0.5f, 0xFFFFFF)
            line.strokeWidth = 2.4f * d
            cv.drawArc(oval, 200f, 48f, false, line)
        }
    }

    // ── Unbreakable: cracked stone with glowing fissures ──
    private fun buildRock() {
        val s = 74f * d
        val cols = ceil(w / s).toInt() + 1
        val rows = ceil(h / s).toInt() + 1
        val px = Array(rows + 1) { FloatArray(cols + 1) }
        val py = Array(rows + 1) { FloatArray(cols + 1) }
        for (i in 0..rows) {
            for (j in 0..cols) {
                px[i][j] = j * s + (if (j in 1 until cols) (r01() - 0.5f) * 0.7f * s else 0f)
                py[i][j] = i * s + (if (i in 1 until rows) (r01() - 0.5f) * 0.7f * s else 0f)
            }
        }
        val tones = List(4) { Path() }
        val edges = Path()
        for (i in 0 until rows) {
            for (j in 0 until cols) {
                val flip = r01() < 0.5f
                val a = intArrayOf(i, j)
                val b = intArrayOf(i, j + 1)
                val c = intArrayOf(i + 1, j + 1)
                val e = intArrayOf(i + 1, j)
                val tris = if (flip) arrayOf(arrayOf(a, b, c), arrayOf(a, c, e)) else arrayOf(arrayOf(a, b, e), arrayOf(b, c, e))
                for (tr in tris) {
                    val p = tones[rnd.nextInt(4)]
                    for (target in listOf(p, edges)) {
                        target.moveTo(px[tr[0][0]][tr[0][1]], py[tr[0][0]][tr[0][1]])
                        target.lineTo(px[tr[1][0]][tr[1][1]], py[tr[1][0]][tr[1][1]])
                        target.lineTo(px[tr[2][0]][tr[2][1]], py[tr[2][0]][tr[2][1]])
                        target.close()
                    }
                }
            }
        }
        paths.addAll(tones)
        paths += edges
        // five glowing fissures: random walks along the grid, 8 points each
        nums = FloatArray(5 * 16)
        for (n in 0 until 5) {
            var i = 1 + rnd.nextInt(max(1, rows - 1))
            var j = 1 + rnd.nextInt(max(1, cols - 1))
            val crack = Path()
            for (st in 0 until 8) {
                nums[n * 16 + st * 2] = px[i][j]
                nums[n * 16 + st * 2 + 1] = py[i][j]
                if (st == 0) crack.moveTo(px[i][j], py[i][j]) else crack.lineTo(px[i][j], py[i][j])
                when (rnd.nextInt(3)) {
                    0 -> j = (j + 1).coerceAtMost(cols)
                    1 -> i = (i + 1).coerceAtMost(rows)
                    else -> {
                        i = (i + 1).coerceAtMost(rows)
                        j = (j - 1).coerceAtLeast(0)
                    }
                }
            }
            paths += crack
        }
        nums2 = FloatArray(20 * 4)
        for (q in 0 until 20) {
            nums2[q * 4] = r01()
            nums2[q * 4 + 1] = r01()
            nums2[q * 4 + 2] = 0.5f + r01()
            nums2[q * 4 + 3] = r01() * 10f
        }
    }

    private fun rock(cv: Canvas, t: Float) {
        val tones = intArrayOf(0x2C2016, 0x36271A, 0x40301F, 0x241A11)
        for (n in 0..3) {
            fill.color = ca(0.6f, tones[n])
            cv.drawPath(paths[n], fill)
        }
        line.strokeWidth = 1f * d
        line.color = ca(0.55f, 0x0E0905)
        cv.drawPath(paths[4], line)
        glow(cv, w * 0.85f, 0f, 0.6f * m, 0x3D6FB8, 0.14f)
        for (n in 0 until 5) {
            val b = wave(t, 5f + n, n * 0.2f)
            line.color = ca(0.1f + 0.1f * b, 0xFF8A2C)
            line.strokeWidth = 7f * d
            cv.drawPath(paths[5 + n], line)
            line.color = ca(0.45f + 0.3f * b, 0xFFB45E)
            line.strokeWidth = 1.6f * d
            cv.drawPath(paths[5 + n], line)
            // an energy pulse travelling the fissure
            val u = ((t * 0.11f + n * 0.21f) % 1f) * 7f
            val si = u.toInt().coerceAtMost(6)
            val fr = u - si
            val x = lerpF(nums[n * 16 + si * 2], nums[n * 16 + si * 2 + 2], fr)
            val y = lerpF(nums[n * 16 + si * 2 + 1], nums[n * 16 + si * 2 + 3], fr)
            glow(cv, x, y, 16f * d, if (n == 2) 0x7FB4FF else 0xFFC46B, 0.65f)
        }
        for (q in 0 until 20) {
            val x = ((nums2[q * 4] + t * 0.006f * nums2[q * 4 + 2]) % 1f) * w
            val y = ((nums2[q * 4 + 1] + t * 0.004f) % 1f) * h
            fill.color = ca(0.22f * wave(t, 6f, nums2[q * 4 + 3]), 0xF5C997)
            cv.drawCircle(x, y, 1.4f * d * nums2[q * 4 + 2], fill)
        }
    }

    // ── Chaos Hex: a branching timeline growing and pruning itself ──
    // branch: sx, sy, cx, cy, ex, ey, depth, phase, length (9 floats)
    private fun buildTimeline() {
        val out = ArrayList<Float>()
        fun grow(sx: Float, sy: Float, ang: Float, len: Float, depth: Int, phase: Float) {
            val ex = sx + cos(ang) * len
            val ey = sy + sin(ang) * len
            val bend = (r01() - 0.5f) * 0.5f
            val cx = (sx + ex) / 2 - sin(ang) * len * bend
            val cy = (sy + ey) / 2 + cos(ang) * len * bend
            val ph = if (depth == 3) r01() else phase
            out.addAll(listOf(sx, sy, cx, cy, ex, ey, depth.toFloat(), ph, len))
            if (depth >= 5) return
            val n = if (depth == 0) 3 else 2
            for (c in 0 until n) {
                val spread = (18f + 22f * r01()) * TAU / 360f
                val a = ang + if (n == 3) (c - 1) * spread * 1.2f else (if (c == 0) -spread else spread)
                grow(ex, ey, a, len * (0.68f + 0.1f * r01()), depth + 1, ph)
            }
        }
        grow(w * 0.5f, h * 1.02f, -TAU / 4, h * 0.26f, 0, 0f)
        nums = out.toFloatArray()
    }

    private fun timeline(cv: Canvas, t: Float) {
        glow(cv, w / 2, h, w * 0.7f, 0x4F8F2A, 0.22f)
        glow(cv, w / 2, h * 0.3f, m * 0.6f, 0xB59A3A, 0.1f + 0.06f * wave(t, 9f))
        val n = nums.size / 9
        for (i in 0 until n) {
            val o = i * 9
            val depth = nums[o + 6].toInt()
            val ph0 = nums[o + 7]
            val len = nums[o + 8]
            val g = if (depth < 3) {
                1f
            } else {
                val ph = ((t / 16f) + ph0) % 1f
                val grow = ease(span(ph, (depth - 3) * 0.13f, 0.25f + (depth - 3) * 0.13f))
                grow * (1f - ease(span(ph, 0.78f, 1f)))
            }
            if (g <= 0.01f) continue
            val sway = sin(t * 0.3f + i) * len * 0.07f
            val sx = nums[o]
            val sy = nums[o + 1]
            val cx = nums[o + 2] + sway
            val cy = nums[o + 3]
            val ex = nums[o + 4]
            val ey = nums[o + 5]
            scratch.reset()
            scratch.moveTo(sx, sy)
            for (s in 1..10) {
                val u = g * s / 10f
                val v = 1 - u
                scratch.lineTo(v * v * sx + 2 * v * u * cx + u * u * ex, v * v * sy + 2 * v * u * cy + u * u * ey)
            }
            val col = if (i % 2 == 0) 0xEAD078 else 0x86D86A
            val wdt = max(0.8f, 3.2f - depth * 0.48f) * d
            if (depth <= 1) {
                line.color = ca(0.08f, col)
                line.strokeWidth = wdt * 4f
                cv.drawPath(scratch, line)
            }
            line.color = ca(0.6f - depth * 0.06f, col)
            line.strokeWidth = wdt
            cv.drawPath(scratch, line)
            if (depth in 1..3 && i % 3 == 0) {
                val u = ((t * 0.14f + i * 0.13f) % 1f) * g
                val v = 1 - u
                glow(
                    cv,
                    v * v * sx + 2 * v * u * cx + u * u * ex,
                    v * v * sy + 2 * v * u * cy + u * u * ey,
                    8f * d,
                    0xFFE9A0,
                    0.75f,
                )
            }
        }
    }

    // ── Vibranium: pulses rippling through a triangle lattice ──
    private fun buildVibranium() {
        val s = 66f * d
        val hh = s * sqrt(3f) / 2f
        val rows = ceil(h / hh).toInt() + 1
        val cols = ceil(w / s).toInt() + 2
        val lattice = Path()
        val picks = ArrayList<Float>()
        for (r in 0..rows) {
            for (c in -1..cols) {
                val ox = c * s + (if (r % 2 == 1) s / 2 else 0f)
                val oy = r * hh
                lattice.moveTo(ox, oy)
                lattice.lineTo(ox + s, oy)
                lattice.lineTo(ox + s / 2, oy + hh)
                lattice.close()
                if (r01() < 0.035f && picks.size < 16 * 3) {
                    picks.add(ox)
                    picks.add(oy)
                    picks.add(r01() * 6f)
                }
            }
        }
        paths += lattice
        nums = picks.toFloatArray()
        nums2 = floatArrayOf(s, hh)
    }

    private fun vibranium(cv: Canvas, t: Float) {
        line.strokeWidth = 1f * d
        line.color = ca(0.09f, 0x8F7AB8)
        cv.drawPath(paths[0], line)
        val diag = hypot(w, h)
        val sh = shaders[0]
        for (n in 0..1) {
            val ph = ((t + n * 3.5f) % 7f) / 7f
            val sxp = if (n == 0) w * 0.3f else w * 0.7f
            val syp = if (n == 0) h * 0.25f else h * 0.75f
            val r = max(1f, ph * diag * 1.05f)
            mtx.setScale(r, r)
            mtx.postTranslate(sxp, syp)
            sh.setLocalMatrix(mtx)
            line.shader = sh
            line.strokeWidth = 1.8f * d
            line.alpha = alpha255((1f - ph) * 0.9f)
            cv.drawPath(paths[0], line)
            glow(cv, sxp, syp, 0.25f * m, 0x7B4FD0, 0.16f * (1f - ph))
        }
        line.shader = null
        line.alpha = 255
        val s = nums2[0]
        val hh = nums2[1]
        for (i in 0 until nums.size / 3) {
            val ph = ((t + nums[i * 3 + 2]) % 6f) / 6f
            if (ph > 0.4f) continue
            val a = sin(ph / 0.4f * PI.toFloat()).let { it * it }
            val ox = nums[i * 3]
            val oy = nums[i * 3 + 1]
            scratch.reset()
            scratch.moveTo(ox, oy)
            scratch.lineTo(ox + s, oy)
            scratch.lineTo(ox + s / 2, oy + hh)
            scratch.close()
            fill.color = ca(a * 0.1f, 0xC9A1FF)
            cv.drawPath(scratch, fill)
            line.color = ca(a * 0.7f, 0xD9BBFF)
            line.strokeWidth = 1.6f * d
            cv.drawPath(scratch, line)
        }
    }

    // ── Imperial Ruin: two realities pressing together ──
    private fun buildIncursion() {
        val big = 0.3f * m
        val ticks = Path()
        for (i in 0 until 48) {
            val a = i * TAU / 48
            val l = if (i % 4 == 0) 9f * d else 4.5f * d
            ticks.moveTo(cos(a) * big * 1.07f, sin(a) * big * 1.07f)
            ticks.lineTo(cos(a) * (big * 1.07f + l), sin(a) * (big * 1.07f + l))
        }
        paths += ticks
        nums = FloatArray(44 * 4)
        for (i in 0 until 44) {
            nums[i * 4] = r01() * TAU
            nums[i * 4 + 1] = r01()
            nums[i * 4 + 2] = 0.05f + 0.12f * r01()
            nums[i * 4 + 3] = r01()
        }
    }

    private fun incursion(cv: Canvas, t: Float) {
        val cx = w / 2
        val cy = h * 0.36f
        val big = 0.3f * m
        // 0 → 1 → 0, loops cleanly
        val conv = 0.5f - 0.5f * cos(t / 24f * TAU)
        val sep = big * (1.2f - 0.8f * conv)
        val x1 = cx - sep / 2
        val x2 = cx + sep / 2
        glow(cv, cx, cy, big * 2.3f, 0x2E4A1E, 0.22f + 0.25f * conv)
        // the overlap: a distorted pocket where both press together
        cv.save()
        scratch.reset()
        scratch.addCircle(x1, cy, big, Path.Direction.CW)
        cv.clipPath(scratch)
        scratch2.reset()
        scratch2.addCircle(x2, cy, big, Path.Direction.CW)
        cv.clipPath(scratch2)
        glow(cv, cx, cy, big * 0.9f, 0xB4E7A0, 0.1f + 0.22f * conv)
        line.strokeWidth = 1.2f * d
        for (n in 0 until 6) {
            val fr = (t * 0.22f + n / 6f) % 1f
            line.color = ca((1f - fr) * 0.4f * (0.4f + 0.6f * conv), if (n % 2 == 0) 0xE5D18A else 0x8FE6AC)
            oval.set(cx - big * fr * 0.55f, cy - big * fr, cx + big * fr * 0.55f, cy + big * fr)
            cv.drawOval(oval, line)
        }
        cv.restore()
        for (ring in 0..1) {
            val x = if (ring == 0) x1 else x2
            cv.save()
            cv.translate(x, cy)
            cv.rotate(if (ring == 0) t * 9f else -t * 14f)
            line.shader = shaders[ring]
            line.alpha = alpha255(0.78f)
            line.strokeWidth = big * 0.055f
            cv.drawCircle(0f, 0f, big, line)
            line.shader = null
            val col = if (ring == 0) 0x8FE6AC else 0xE5D18A
            line.color = ca(0.35f, col)
            line.strokeWidth = 1.1f * d
            cv.drawCircle(0f, 0f, big * 0.9f, line)
            line.color = ca(0.4f, col)
            cv.drawPath(paths[0], line)
            cv.restore()
        }
        for (i in 0 until 44) {
            val ang = nums[i * 4] + t * nums[i * 4 + 2] * (if (i % 2 == 0) 1 else -1)
            val rad = big * (0.25f + 1.15f * nums[i * 4 + 1])
            val x = cx + cos(ang) * rad * 1.35f
            val y = cy + sin(ang) * rad * 0.7f + sin(t * 0.5f + i) * 6f * d
            val a = (0.3f + 0.4f * conv) * wave(t, 3f + nums[i * 4 + 3] * 3f, nums[i * 4 + 3])
            fill.color = ca(a, if (i % 3 == 0) 0xE5D18A else 0xB4E7A0)
            cv.drawCircle(x, y, 1.5f * d, fill)
        }
    }

    // ── Arc Reactor: humming rings, circuit traces and assembling nanotech ──
    private fun buildReactor() {
        val cx = w / 2
        val cy = h * 0.34f
        val big = 0.26f * m
        val tri = Path()
        for (n in 0 until 2) {
            val rr = big * if (n == 0) 0.44f else 0.3f
            for (j in 0..3) {
                val a = (90f + j * 120f) * TAU / 360f
                if (j == 0) tri.moveTo(cos(a) * rr, sin(a) * rr) else tri.lineTo(cos(a) * rr, sin(a) * rr)
            }
        }
        paths += tri
        // circuit traces: from the ring, out, then straight to an edge (4 points each)
        nums = FloatArray(8 * 8)
        val traces = Path()
        for (n in 0 until 8) {
            val a = (22.5f + n * 45f) * TAU / 360f
            val x0 = cx + cos(a) * big * 1.18f
            val y0 = cy + sin(a) * big * 1.18f
            val x1 = cx + cos(a) * big * 1.55f
            val y1 = cy + sin(a) * big * 1.55f
            val horizontal = n % 2 == 0
            val x2 = if (horizontal) (if (cos(a) > 0) w + 4 else -4f) else x1
            val y2 = if (horizontal) y1 else (if (sin(a) > 0) h + 4 else -4f)
            val xm = if (horizontal) lerpF(x1, x2, 0.4f) else x1
            val ym = if (horizontal) y1 else lerpF(y1, y2, 0.4f)
            floatArrayOf(x0, y0, x1, y1, xm, ym, x2, y2).copyInto(nums, n * 8)
            traces.moveTo(x0, y0)
            traces.lineTo(x1, y1)
            traces.lineTo(xm, ym)
            traces.lineTo(x2, y2)
        }
        paths += traces
        nums2 = FloatArray(32 * 3)
        for (i in 0 until 32) {
            nums2[i * 3] = r01()
            nums2[i * 3 + 1] = r01()
            nums2[i * 3 + 2] = r01()
        }
    }

    private fun reactor(cv: Canvas, t: Float) {
        val cx = w / 2
        val cy = h * 0.34f
        val big = 0.26f * m
        val pulse = wave(t, 3f)
        // a metallic reflection sweeping across
        val ph = (t % 9f) / 9f
        if (ph < 0.5f) {
            val bw = w * 0.6f
            val x = lerpF(-bw, w + bw, ph / 0.5f)
            mtx.setScale(bw, 1f)
            mtx.postTranslate(x - bw / 2, 0f)
            mtx.postRotate(20f, x, h / 2)
            shaders[0].setLocalMatrix(mtx)
            fill.shader = shaders[0]
            fill.alpha = alpha255(1f)
            cv.drawRect(0f, 0f, w, h, fill)
            fill.shader = null
            fill.alpha = 255
        }
        glow(cv, cx, cy, big * 1.7f, 0x3FD4FF, 0.16f + 0.12f * pulse)
        line.strokeWidth = 1f * d
        line.color = ca(0.15f, 0x6FC8E6)
        cv.drawPath(paths[1], line)
        for (n in 0 until 8) {
            val u = ((t * 0.12f + n * 0.17f) % 1f) * 3f
            val si = u.toInt().coerceAtMost(2)
            val fr = u - si
            val o = n * 8 + si * 2
            glow(cv, lerpF(nums[o], nums[o + 2], fr), lerpF(nums[o + 1], nums[o + 3], fr), 7f * d, 0x9BEAFF, 0.7f)
        }
        cv.save()
        cv.translate(cx, cy)
        oval.set(-big, -big, big, big)
        cv.save()
        cv.rotate(t * 10f)
        line.color = ca(0.5f, 0xF4CA78)
        line.strokeWidth = 3f * d
        for (i in 0 until 24) cv.drawArc(oval, i * 15f + 2f, 10f, false, line)
        cv.restore()
        oval.set(-big * 0.78f, -big * 0.78f, big * 0.78f, big * 0.78f)
        cv.save()
        cv.rotate(-t * 16f)
        line.color = ca(0.55f, 0x9BEAFF)
        line.strokeWidth = 2f * d
        for (i in 0 until 6) cv.drawArc(oval, i * 60f, 40f, false, line)
        cv.restore()
        line.color = ca(0.2f, 0x9BEAFF)
        line.strokeWidth = 1f * d
        cv.drawCircle(0f, 0f, big * 0.88f, line)
        line.color = ca(0.15f * (0.6f + 0.4f * pulse), 0x9BEAFF)
        line.strokeWidth = 9f * d
        cv.drawPath(paths[0], line)
        line.color = ca(0.55f + 0.3f * pulse, 0xBFF3FF)
        line.strokeWidth = 2.4f * d
        cv.drawPath(paths[0], line)
        cv.restore()
        glow(cv, cx, cy, big * 0.32f, 0xDFFAFF, 0.5f + 0.3f * pulse)
        // nanotech specks assemble into a ring, then scatter again
        val cyc = (t % 10f) / 10f
        for (i in 0 until 32) {
            val sx = nums2[i * 3] * w
            val sy = nums2[i * 3 + 1] * h
            val a = i * TAU / 32 + t * 0.2f
            val rx = cx + cos(a) * big * 1.32f
            val ry = cy + sin(a) * big * 1.32f
            val ex = w - sx
            val ey = h - sy
            val x: Float
            val y: Float
            when {
                cyc < 0.35f -> {
                    val q = ease(cyc / 0.35f)
                    x = lerpF(sx, rx, q)
                    y = lerpF(sy, ry, q)
                }
                cyc < 0.6f -> {
                    x = rx
                    y = ry
                }
                else -> {
                    val q = ease((cyc - 0.6f) / 0.35f)
                    x = lerpF(rx, ex, q)
                    y = lerpF(ry, ey, q)
                }
            }
            val al = sin(cyc * PI.toFloat()) * 0.7f
            fill.color = ca(al, 0xF4CA78)
            cv.drawRect(x - 1.4f * d, y - 1.4f * d, x + 1.4f * d, y + 1.4f * d, fill)
        }
    }

    // ── Speed Force: lightning bolts drawing themselves in and flickering out ──
    private fun buildVolt() {
        // two bolts, laid out on a 390 x 844 phone and stretched to fit
        paths += poly(
            floatArrayOf(390f, 70f, 300f, 110f, 322f, 132f, 220f, 180f, 246f, 200f, 120f, 270f, 150f, 286f, 40f, 340f),
            w / 390f,
            h / 844f,
        )
        paths += poly(
            floatArrayOf(0f, 240f, 90f, 280f, 70f, 300f, 180f, 350f, 156f, 370f, 280f, 420f, 252f, 440f, 390f, 490f),
            w / 390f,
            h / 844f,
        )
    }

    private fun poly(pts: FloatArray, sx: Float, sy: Float, ox: Float = 0f, oy: Float = 0f): Path {
        val p = Path()
        for (i in pts.indices step 2) {
            val x = ox + pts[i] * sx
            val y = oy + pts[i + 1] * sy
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        return p
    }

    private fun volt(cv: Canvas, t: Float) {
        fill.shader = shaders[0]
        fill.alpha = alpha255((110 + 145 * wave(t, 2.6f)) / 255f)
        cv.drawRect(0f, 0f, w, h, fill)
        fill.shader = null
        fill.alpha = 255
        bolt(cv, paths[0], t, 0f, 0x3FE0FF, 2f)
        bolt(cv, paths[1], t, 2.3f, 0xFFE14D, 1.5f)
    }

    /** Draws itself in, flickers like a bad wire, then fades */
    private fun bolt(cv: Canvas, p: Path, t: Float, offset: Float, rgb: Int, widthDp: Float) {
        val ph = ((t + offset) % 4.6f) / 4.6f
        val a = when {
            ph < 0.06f -> ph / 0.06f
            ph < 0.38f -> 1f
            ph < 0.46f -> 1f - (ph - 0.38f) / 0.08f * 0.85f
            ph < 0.50f -> 0.15f + (ph - 0.46f) / 0.04f * 0.85f
            ph < 0.54f -> 1f - (ph - 0.50f) / 0.04f * 0.7f
            ph < 0.70f -> 0.3f + (ph - 0.54f) / 0.16f * 0.4f
            ph < 0.80f -> 0.7f * (1f - (ph - 0.70f) / 0.10f)
            else -> 0f
        }
        if (a <= 0f) return
        pm.setPath(p, false)
        scratch.reset()
        pm.getSegment(0f, pm.length * ease(ph / 0.38f), scratch, true)
        line.color = ca(a * 0.3f, rgb)
        line.strokeWidth = widthDp * 4f * d
        cv.drawPath(scratch, line)
        line.color = ca(a, rgb)
        line.strokeWidth = widthDp * d
        cv.drawPath(scratch, line)
    }

    // ── Lunar Vengeance: an eclipse with a turning corona ──
    private fun buildEclipse() = Unit

    private fun eclipse(cv: Canvas, t: Float) {
        val cx = w / 2
        val cy = h * 0.24f
        val r = m * 0.34f
        val b = wave(t, 5f)
        cv.save()
        cv.scale(1f + 0.08f * b, 1f + 0.08f * b, cx, cy)
        fill.shader = shaders[0]
        fill.alpha = alpha255((140 + 115 * b) / 255f)
        cv.drawCircle(cx, cy, r * 1.5f, fill)
        cv.restore()
        fill.shader = null
        cv.save()
        cv.rotate(t * 360f / 14f, cx, cy)
        line.shader = shaders[1]
        line.alpha = alpha255(90 / 255f)
        line.strokeWidth = r * 0.3f
        cv.drawCircle(cx, cy, r, line)
        line.alpha = alpha255(1f)
        line.strokeWidth = r * 0.09f
        cv.drawCircle(cx, cy, r * 0.97f, line)
        cv.restore()
        cv.save()
        cv.rotate(-t * 360f / 22f, cx, cy)
        line.shader = shaders[2]
        line.alpha = alpha255(1f)
        line.strokeWidth = r * 0.05f
        cv.drawCircle(cx, cy, r * 0.93f, line)
        cv.restore()
        line.shader = null
        // the moon itself, in the theme's own background colour
        fill.color = (0xFF shl 24) or background
        fill.alpha = alpha255(1f)
        cv.drawCircle(cx, cy, r * 0.9f, fill)
    }

    // ── Beautiful Chaos: drifting comic halftone with a spinning burst ──
    private fun buildHalftone() {
        val star = floatArrayOf(50f, 2f, 56f, 30f, 74f, 8f, 66f, 36f, 94f, 22f, 72f, 44f, 98f, 50f, 72f, 56f, 94f, 78f, 66f, 64f, 74f, 92f, 56f, 70f, 50f, 98f, 44f, 70f, 26f, 92f, 34f, 64f, 6f, 78f, 28f, 56f, 2f, 50f, 28f, 44f, 6f, 22f, 34f, 36f, 26f, 8f, 44f, 30f)
        val s = w * 0.62f / 100f
        paths += poly(star, s, s, -50f * s, -50f * s).apply { close() }
    }

    private fun halftone(cv: Canvas, t: Float) {
        val off = -((t % 3f) / 3f) * 24f * d
        mtx.setTranslate(off, off)
        shaders[0].setLocalMatrix(mtx)
        fill.shader = shaders[0]
        fill.alpha = alpha255(1f)
        cv.drawRect(0f, 0f, w, h, fill)
        fill.shader = null
        fill.alpha = 255
        cv.save()
        cv.translate(w * 0.8f, h * 0.2f)
        cv.rotate(t * 12f)
        fill.color = ca(0.2f, 0x00A3E0)
        cv.drawPath(paths[0], fill)
        line.color = ca(0.4f, 0xFFD400)
        line.strokeWidth = 1.5f * d
        cv.drawPath(paths[0], line)
        cv.restore()
    }
}
// KMK <--
