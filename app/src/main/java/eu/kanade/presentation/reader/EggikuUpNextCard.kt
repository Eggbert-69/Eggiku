// KMK -->
package eu.kanade.presentation.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import kotlinx.coroutines.launch
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.EggikuGuiPart
import tachiyomi.presentation.core.components.material.GlassDefaults
import tachiyomi.presentation.core.components.material.Icon
import tachiyomi.presentation.core.components.material.LocalEggikuGui
import tachiyomi.presentation.core.components.material.LocalEggikuGuiMix
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** The next issue in a reading list */
data class UpNext(
    val key: Long,
    val series: String,
    val issue: String,
    val manga: Manga,
    val position: Int,
    val total: Int,
    /** Issues passed over because no source had them */
    val skipped: Int,
)

private val Settle = keyframes<Float> {
    durationMillis = 220
    1f at 0
    1.03f at 70
    0.988f at 150
    1f at 220
}

/**
 * Springs up on the last page of an issue. Tap it to carry on, or swipe it down to put it away.
 * Floating Islands gets a glass capsule, Aurora a sheet that sits on the bottom edge.
 */
@Composable
fun EggikuUpNextCard(
    next: UpNext?,
    visible: Boolean,
    onOpen: (still: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Something else holds the bottom edge, so float above it in either look */
    floating: Boolean = false,
    /** Cool egg or Super battery saver is on, so nothing moves */
    calm: Boolean = false,
) {
    val motion = LocalEggikuMotion.current
    val still = calm || motion.still || motion.reduceMotion
    val travel = with(LocalDensity.current) { 120.dp.toPx() }
    val scope = rememberCoroutineScope()
    val enter = remember { Animatable(0f) }
    val settle = remember { Animatable(1f) }
    val drag = remember { Animatable(0f) }
    var putAway by remember { mutableStateOf<Long?>(null) }
    // Keeps what's on screen while it leaves
    var shown by remember { mutableStateOf<UpNext?>(null) }
    val show = visible && next != null && putAway != next.key

    LaunchedEffect(show, next?.key) {
        if (show) {
            shown = next
            drag.snapTo(0f)
            if (still) {
                enter.snapTo(1f)
            } else {
                enter.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 500f))
                settle.animateTo(1f, Settle)
            }
        } else {
            if (still) enter.snapTo(0f) else enter.animateTo(0f, tween(140, easing = EaseIn))
            shown = null
        }
    }

    val item = shown ?: return
    val gui = LocalEggikuGuiMix.current?.get(EggikuGuiPart.READER) ?: LocalEggikuGui.current
    val docked = gui == EggikuGui.AURORA && !floating
    val shape = if (docked) RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp) else GlassDefaults.BarShape
    val colors = MaterialTheme.colorScheme

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Row(
            modifier = Modifier
                .then(if (docked) Modifier else Modifier.padding(horizontal = 12.dp, vertical = 14.dp))
                .widthIn(max = if (docked) 640.dp else 460.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = enter.value.coerceIn(0f, 1f)
                    // A docked sheet mustn't lift off the edge when the spring overshoots
                    val place = if (docked) enter.value.coerceAtMost(1f) else enter.value
                    translationY = (1f - place) * travel + drag.value
                    scaleX = settle.value
                    scaleY = settle.value
                }
                .pointerInput(item.key) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (drag.value > 40.dp.toPx()) {
                                putAway = item.key
                            } else {
                                scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 500f)) }
                            }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f) } },
                    ) { change, amount ->
                        change.consume()
                        scope.launch { drag.snapTo((drag.value + amount).coerceAtLeast(0f)) }
                    }
                }
                .glass(shape = shape)
                .clip(shape)
                .background(
                    if (docked) {
                        Brush.horizontalGradient(listOf(colors.primary.copy(alpha = 0.34f), colors.tertiary.copy(alpha = 0.12f)))
                    } else {
                        Brush.horizontalGradient(listOf(colors.primary.copy(alpha = 0.16f), colors.primary.copy(alpha = 0.16f)))
                    },
                )
                .clickable(role = Role.Button) { onOpen(still) }
                .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = if (docked) 18.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MangaCover.Book(data = item.manga, modifier = Modifier.width(44.dp), shape = RoundedCornerShape(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(KMR.strings.eggiku_rl_next_label, item.position, item.total),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    stringResource(KMR.strings.eggiku_rl_issue, item.series, item.issue),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.skipped > 0) {
                    Text(
                        pluralStringResource(KMR.plurals.eggiku_rl_passed, item.skipped, item.skipped),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Box(Modifier.size(44.dp).background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.onPrimary)
            }
        }
    }
}
// KMK <--
