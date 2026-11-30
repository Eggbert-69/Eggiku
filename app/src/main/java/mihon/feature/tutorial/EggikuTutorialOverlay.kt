package mihon.feature.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.Navigator
import kotlinx.coroutines.delay
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.rememberReduceMotion
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

// KMK -->
/**
 * Eggiku tutorial overlay, drawn over the whole app: dims everything except the button the step is
 * about, and shows the step's card next to it. Tapping the spotlight or Next goes on; back stops.
 */
@Composable
fun EggikuTutorialOverlay(navigator: Navigator?) {
    val run = EggikuTutorial.run ?: return
    val context = LocalContext.current
    val density = LocalDensity.current
    val reduceMotion = rememberReduceMotion()
    val step = run.current

    // Bring up the screen this step is about
    LaunchedEffect(run.section.id, run.step) {
        val go = run.go
        if (go != null && navigator != null) {
            runCatching { go(navigator) }
        }
    }

    // Wait a moment for the screen to settle before falling back to a centred card
    var settled by remember(run.section.id, run.step) { mutableStateOf(false) }
    LaunchedEffect(run.section.id, run.step) {
        delay(SETTLE_MS)
        settled = true
    }

    val ids = remember(run.section.id, run.step) { step.targets.map { it.id(context) } }
    val target: Rect? = ids.firstNotNullOfOrNull { EggikuTutorial.targets[it] }
        ?.takeIf { it.width > 0f && it.height > 0f }
    val spotPadding = with(density) { 6.dp.toPx() }
    val spot = target?.inflate(spotPadding)

    BackHandler { EggikuTutorial.stop() }

    if (spot == null && !settled && step.targets.isNotEmpty()) {
        // Screen still coming up: keep the app covered so taps don't land underneath
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { } },
        )
        return
    }

    val animatedSpot by animateRectAsState(
        targetValue = spot ?: Rect.Zero,
        animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        label = "tutorialSpot",
    )
    val pulse by rememberInfiniteTransition(label = "tutorialPulse").animateFloat(
        initialValue = 0f,
        targetValue = if (reduceMotion) 0f else 1f,
        animationSpec = infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse),
        label = "tutorialPulseValue",
    )
    val ring = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(spot) {
                detectTapGestures { position ->
                    if (spot != null && spot.contains(position)) EggikuTutorial.next()
                }
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            drawRect(Color.Black.copy(alpha = SCRIM_ALPHA))
            if (spot != null) {
                val radius = CornerRadius(minOf(animatedSpot.height, animatedSpot.width) / 2f)
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = animatedSpot.topLeft,
                    size = animatedSpot.size,
                    cornerRadius = radius,
                    blendMode = BlendMode.Clear,
                )
                val grow = 4.dp.toPx() * pulse
                drawRoundRect(
                    color = ring.copy(alpha = 0.9f - 0.4f * pulse),
                    topLeft = Offset(animatedSpot.left - grow, animatedSpot.top - grow),
                    size = Size(animatedSpot.width + grow * 2, animatedSpot.height + grow * 2),
                    cornerRadius = CornerRadius(radius.x + grow),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }

        val heightPx = constraints.maxHeight.toFloat()
        val gapPx = with(density) { 16.dp.toPx() }
        val cardModifier = Modifier
            .padding(horizontal = 16.dp)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
        when {
            spot == null -> Box(Modifier.align(Alignment.Center)) {
                StepCard(run, cardModifier)
            }
            spot.center.y < heightPx / 2 -> Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, (spot.bottom + gapPx).roundToInt()) },
            ) { StepCard(run, cardModifier) }
            else -> Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .offset { IntOffset(0, -(heightPx - spot.top + gapPx).roundToInt()) },
            ) { StepCard(run, cardModifier) }
        }
    }
}

@Composable
private fun StepCard(run: EggikuTutorial.Run, modifier: Modifier) {
    val step = run.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        AnimatedContent(
            targetState = run.section.id to run.step,
            transitionSpec = { fadeIn(tween(CARD_FADE_MS)) togetherWith fadeOut(tween(CARD_FADE_MS)) },
            label = "tutorialCard",
        ) { _ ->
            Column(
                modifier = Modifier.padding(start = 20.dp, top = 18.dp, end = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(
                        KMR.strings.tut_step_of,
                        stringResource(run.section.title),
                        run.step + 1,
                        run.section.steps.size,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(step.title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(step.body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { EggikuTutorial.stop() }) {
                        Text(stringResource(KMR.strings.tut_stop))
                    }
                    Box(Modifier.weight(1f))
                    val canGoBack = run.step > 0 || (run.tour && EggikuTutorialSections.all.first() != run.section)
                    if (canGoBack) {
                        TextButton(onClick = { EggikuTutorial.back() }) {
                            Text(stringResource(KMR.strings.tut_back))
                        }
                    }
                    Button(onClick = { EggikuTutorial.next() }) {
                        Text(stringResource(if (run.isLast) KMR.strings.tut_done else KMR.strings.tut_next))
                    }
                }
            }
        }
    }
}

private const val SETTLE_MS = 700L
private const val PULSE_MS = 900
private const val CARD_FADE_MS = 150
private const val SCRIM_ALPHA = 0.62f
// KMK <--
