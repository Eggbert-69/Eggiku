package tachiyomi.presentation.core.components.material

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

// KMK -->

/** Eggiku Comic Universe: the finish a theme's glass panels have */
enum class EggikuMaterialKind {
    /** Brushed metal with a trim edge and a slow shine */
    METAL,

    /** Smooth satin with a coloured top edge */
    SATIN,

    /** Glowing multi-colour edges and drifting motes of light */
    ARCANE,
}

/** The finish for a Comic Universe effect, or null for every other effect */
fun EggikuEffect.material(): EggikuMaterialKind? = when (this) {
    EggikuEffect.MYSTIC_SANCTUM,
    EggikuEffect.CHAOS_HEX,
    EggikuEffect.LUNAR_VENGEANCE,
    EggikuEffect.EMERALD_OATH,
    EggikuEffect.AZARATH,
    EggikuEffect.ATOMIC_BLOOM,
    -> EggikuMaterialKind.ARCANE
    EggikuEffect.ARC_REACTOR,
    EggikuEffect.WEAPON_X,
    EggikuEffect.GOTHAM_PROTOCOL,
    EggikuEffect.AMAZONIAN_LEGACY,
    EggikuEffect.UNBREAKABLE,
    EggikuEffect.COALITION_SCOUT,
    EggikuEffect.WARBORN,
    EggikuEffect.IMPERIAL_RUIN,
    EggikuEffect.VIBRANIUM,
    -> EggikuMaterialKind.METAL
    EggikuEffect.WEB_SLINGER,
    EggikuEffect.SYMBIOSIS,
    EggikuEffect.SOLAR_SENTINEL,
    EggikuEffect.SPEED_FORCE,
    EggikuEffect.LAST_LAUGH,
    EggikuEffect.BEAUTIFUL_CHAOS,
    EggikuEffect.VILTRUM_PRIME,
    -> EggikuMaterialKind.SATIN
    else -> null
}

/** The finish of the theme in use, or null */
val currentMaterial: EggikuMaterialKind?
    @Composable
    @ReadOnlyComposable
    get() = LocalEggikuEffect.current?.material()

/** The colour the finish is polished in: Arc Reactor trims in gold, the rest in their accent */
@Composable
@ReadOnlyComposable
fun eggikuMaterialBase(): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return if (LocalEggikuEffect.current == EggikuEffect.ARC_REACTOR) {
        scheme.secondary to scheme.onSecondary
    } else {
        scheme.primary to scheme.onPrimary
    }
}

/** A polished fill for selected tabs and chips: light on top, deeper underneath */
@Composable
@ReadOnlyComposable
fun eggikuMaterialPill(): Brush? {
    val kind = currentMaterial ?: return null
    val (base, _) = eggikuMaterialBase()
    val top = lerp(base, Color.White, 0.42f)
    val bottom = lerp(base, Color.Black, 0.28f)
    return when (kind) {
        EggikuMaterialKind.METAL -> Brush.verticalGradient(listOf(top, base, bottom))
        EggikuMaterialKind.SATIN -> Brush.verticalGradient(listOf(lerp(base, Color.White, 0.3f), base))
        EggikuMaterialKind.ARCANE -> Brush.radialGradient(listOf(top, base, bottom))
    }
}

/**
 * The finish on a glass panel: brushed lines (metal), a soft diagonal sheen (satin) or a faint
 * inner glow (arcane), plus its edge. Static, so it costs nothing while scrolling.
 */
@Composable
internal fun Modifier.eggikuMaterialFinish(kind: EggikuMaterialKind, shape: Shape, edged: Boolean = true): Modifier {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val (base, _) = eggikuMaterialBase()
    val ink = if (dark) Color.White else Color.Black
    val finish = when (kind) {
        EggikuMaterialKind.METAL -> drawWithCache {
            val step = 2.5.dp.toPx()
            val lines = Path()
            var x = 0f
            while (x < size.width) {
                lines.moveTo(x, 0f)
                lines.lineTo(x, size.height)
                x += step
            }
            val brushed = ink.copy(alpha = if (dark) 0.035f else 0.03f)
            val shine = Brush.linearGradient(
                listOf(ink.copy(alpha = if (dark) 0.09f else 0.12f), Color.Transparent, ink.copy(alpha = 0.04f)),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val hairline = 1.dp.toPx()
            onDrawBehind {
                drawPath(lines, brushed, style = Stroke(hairline * 0.6f))
                drawRect(shine)
            }
        }
        EggikuMaterialKind.SATIN -> drawWithCache {
            val satin = Brush.linearGradient(
                listOf(ink.copy(alpha = if (dark) 0.08f else 0.14f), Color.Transparent, ink.copy(alpha = 0.03f)),
                start = Offset.Zero,
                end = Offset(size.width * 0.8f, size.height),
            )
            onDrawBehind { drawRect(satin) }
        }
        EggikuMaterialKind.ARCANE -> drawWithCache {
            val glow = Brush.radialGradient(
                listOf(base.copy(alpha = if (dark) 0.12f else 0.08f), Color.Transparent),
                center = Offset(0f, 0f),
                radius = size.maxDimension * 0.9f,
            )
            onDrawBehind { drawRect(glow) }
        }
    }
    val edge = when (kind) {
        EggikuMaterialKind.METAL -> Brush.verticalGradient(
            listOf(base.copy(alpha = 0.6f), base.copy(alpha = 0.18f)),
        )
        EggikuMaterialKind.SATIN -> Brush.verticalGradient(
            listOf(base.copy(alpha = 0.65f), scheme.outline.copy(alpha = 0.2f), scheme.outline.copy(alpha = 0.2f)),
        )
        EggikuMaterialKind.ARCANE -> Brush.horizontalGradient(
            listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.primary).map { it.copy(alpha = 0.55f) },
        )
    }
    return if (edged) this.then(finish).border(1.dp, edge, shape) else this.then(finish)
}
// KMK <--
