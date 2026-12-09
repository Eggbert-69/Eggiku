package eu.kanade.presentation.more.settings.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.reader.eggiku.EggikuRing
import eu.kanade.tachiyomi.util.system.EggikuFoldState
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.roundToInt

// KMK -->
/**
 * Eggiku scroll ring calibration: finds the ring, learns which way is forward in each of its
 * modes, sets how far and how fast one roll moves, what its presses do, and has a strip to try it.
 */
class EggikuRingScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()

        val enabled by EggikuRing.enabled().collectAsState()
        val deviceName by EggikuRing.deviceName().collectAsState()
        val stepFolded by EggikuRing.stepFolded().collectAsState()
        val stepUnfolded by EggikuRing.stepUnfolded().collectAsState()
        val speed by EggikuRing.speedMs().collectAsState()
        val invertV by EggikuRing.invertVertical().collectAsState()
        val invertH by EggikuRing.invertHorizontal().collectAsState()
        val single by EggikuRing.singlePress().collectAsState()
        val double by EggikuRing.doublePress().collectAsState()
        val unfolded = remember { EggikuFoldState.isUnfolded() }

        var lastAxis by remember { mutableStateOf<EggikuRing.Axis?>(null) }
        var learning by remember { mutableStateOf(false) }
        var learnedV by remember { mutableStateOf(false) }
        var learnedH by remember { mutableStateOf(false) }
        var rolls by remember { mutableIntStateOf(0) }
        var presses by remember { mutableIntStateOf(0) }
        var lastWasForward by remember { mutableStateOf<Boolean?>(null) }

        // The try-it strip: every roll adds a step to where it's gliding to, so quick rolls stack up
        val listState = rememberLazyListState()
        val glide = remember { Animatable(0f) }
        var glideTarget by remember { mutableFloatStateOf(0f) }
        var stripHeightPx by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(Unit) {
            var applied = 0f
            snapshotFlow { glide.value }.collect { value ->
                val delta = value - applied
                applied = value
                if (delta != 0f) listState.scrollBy(delta)
            }
        }

        val currentLearning by rememberUpdatedState(learning)
        DisposableEffect(Unit) {
            val reader = EggikuRing.Reader(accept = EggikuRing::isCandidate) { gesture ->
                if (EggikuRing.deviceDescriptor().get() != gesture.device?.descriptor) {
                    EggikuRing.remember(gesture.device)
                }
                when (gesture) {
                    is EggikuRing.Gesture.Roll -> {
                        lastAxis = gesture.axis
                        if (currentLearning) {
                            // Whatever was just rolled is forward from now on
                            when (gesture.axis) {
                                EggikuRing.Axis.VERTICAL -> {
                                    EggikuRing.invertVertical().set(!gesture.negative)
                                    learnedV = true
                                }
                                EggikuRing.Axis.HORIZONTAL -> {
                                    EggikuRing.invertHorizontal().set(!gesture.negative)
                                    learnedH = true
                                }
                            }
                            learning = false
                        }
                        val forward = EggikuRing.isForward(gesture)
                        rolls++
                        lastWasForward = forward
                        val step = stripHeightPx * EggikuRing.step().get() / 100f
                        glideTarget += if (forward) step else -step
                        val target = glideTarget
                        scope.launch {
                            glide.animateTo(
                                target,
                                tween(EggikuRing.speedMs().get(), easing = LinearOutSlowInEasing),
                            )
                        }
                    }
                    is EggikuRing.Gesture.Press -> presses++
                }
            }
            EggikuRing.calibrationReader = reader
            onDispose {
                reader.release()
                if (EggikuRing.calibrationReader === reader) EggikuRing.calibrationReader = null
            }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.eggiku_ring_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    RingCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    stringResource(KMR.strings.eggiku_ring_enabled),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    stringResource(KMR.strings.eggiku_ring_enabled_summary),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(checked = enabled, onCheckedChange = { EggikuRing.enabled().set(it) })
                        }
                    }
                }

                item {
                    RingCard(title = stringResource(KMR.strings.eggiku_ring_connect_title)) {
                        if (deviceName.isBlank() && lastAxis == null) {
                            Text(stringResource(KMR.strings.eggiku_ring_waiting))
                        } else {
                            Text(
                                stringResource(
                                    KMR.strings.eggiku_ring_found,
                                    deviceName.ifBlank { stringResource(KMR.strings.eggiku_ring_unknown_name) },
                                ),
                                fontWeight = FontWeight.SemiBold,
                            )
                            lastAxis?.let {
                                Text(
                                    stringResource(
                                        if (it == EggikuRing.Axis.VERTICAL) {
                                            KMR.strings.eggiku_ring_mode_vertical
                                        } else {
                                            KMR.strings.eggiku_ring_mode_horizontal
                                        },
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (deviceName.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        EggikuRing.forget()
                                        lastAxis = null
                                    },
                                ) { Text(stringResource(KMR.strings.eggiku_ring_forget)) }
                            }
                        }
                    }
                }

                item {
                    RingCard(title = stringResource(KMR.strings.eggiku_ring_direction_title)) {
                        Text(
                            stringResource(KMR.strings.eggiku_ring_direction_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { learning = !learning }) {
                            Text(
                                stringResource(
                                    if (learning) KMR.strings.eggiku_ring_learning else KMR.strings.eggiku_ring_learn,
                                ),
                            )
                        }
                        AxisRow(
                            label = KMR.strings.eggiku_ring_axis_vertical,
                            learned = learnedV,
                            inverted = invertV,
                            onFlip = { EggikuRing.invertVertical().set(!invertV) },
                        )
                        AxisRow(
                            label = KMR.strings.eggiku_ring_axis_horizontal,
                            learned = learnedH,
                            inverted = invertH,
                            onFlip = { EggikuRing.invertHorizontal().set(!invertH) },
                        )
                    }
                }

                item {
                    RingCard(title = stringResource(KMR.strings.eggiku_ring_feel_title)) {
                        StepSlider(
                            label = KMR.strings.eggiku_ring_step_folded,
                            value = stepFolded,
                            isThisScreen = !unfolded,
                            onChange = { EggikuRing.stepFolded().set(it) },
                        )
                        StepSlider(
                            label = KMR.strings.eggiku_ring_step_unfolded,
                            value = stepUnfolded,
                            isThisScreen = unfolded,
                            onChange = { EggikuRing.stepUnfolded().set(it) },
                        )
                        Text(stringResource(KMR.strings.eggiku_ring_speed), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(KMR.strings.eggiku_ring_speed_value, speed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = speed.toFloat(),
                            onValueChange = { EggikuRing.speedMs().set((it / 20f).roundToInt() * 20) },
                            valueRange = EggikuRing.SPEED_MIN.toFloat()..EggikuRing.SPEED_MAX.toFloat(),
                        )
                    }
                }

                item {
                    RingCard(title = stringResource(KMR.strings.eggiku_ring_buttons_title)) {
                        PressPicker(
                            label = KMR.strings.eggiku_ring_single_press,
                            selected = single,
                            onPick = { EggikuRing.singlePress().set(it) },
                        )
                        Spacer(Modifier.height(8.dp))
                        PressPicker(
                            label = KMR.strings.eggiku_ring_double_press,
                            selected = double,
                            onPick = { EggikuRing.doublePress().set(it) },
                        )
                    }
                }

                item {
                    RingCard(title = stringResource(KMR.strings.eggiku_ring_try_title)) {
                        Text(
                            stringResource(KMR.strings.eggiku_ring_try_body),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        val density = LocalDensity.current
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            val heightPx = with(density) { maxHeight.toPx() }
                            LaunchedEffect(heightPx) { stripHeightPx = heightPx }
                            LazyColumn(
                                state = listState,
                                userScrollEnabled = true,
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(PREVIEW_PANELS) { index ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (index % 3 == 0) 180.dp else 120.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (index % 2 == 0) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            stringResource(KMR.strings.eggiku_ring_preview_panel, index + 1),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(KMR.strings.eggiku_ring_try_stats, rolls, presses) +
                                when (lastWasForward) {
                                    true -> "  ·  ↓"
                                    false -> "  ·  ↑"
                                    null -> ""
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun RingCard(title: String? = null, content: @Composable () -> Unit) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (title != null) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                }
                content()
            }
        }
    }

    @Composable
    private fun AxisRow(label: StringResource, learned: Boolean, inverted: Boolean, onFlip: () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                Text(
                    buildString {
                        val state = if (inverted) {
                            KMR.strings.eggiku_ring_axis_flipped
                        } else {
                            KMR.strings.eggiku_ring_axis_normal
                        }
                        append(stringResource(state))
                        if (learned) append(" · ").append(stringResource(KMR.strings.eggiku_ring_axis_learned))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (learned) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            TextButton(onClick = onFlip) { Text(stringResource(KMR.strings.eggiku_ring_flip)) }
        }
    }

    @Composable
    private fun StepSlider(label: StringResource, value: Int, isThisScreen: Boolean, onChange: (Int) -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(label), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (isThisScreen) {
                Text(
                    stringResource(KMR.strings.eggiku_ring_this_screen),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Text(
            stringResource(KMR.strings.eggiku_ring_step_value, value),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange((it / 5f).roundToInt() * 5) },
            valueRange = EggikuRing.STEP_MIN.toFloat()..EggikuRing.STEP_MAX.toFloat(),
        )
    }

    @Composable
    private fun PressPicker(
        label: StringResource,
        selected: EggikuRing.PressAction,
        onPick: (EggikuRing.PressAction) -> Unit,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EggikuRing.PressAction.entries.forEach { action ->
                FilterChip(
                    selected = action == selected,
                    onClick = { onPick(action) },
                    label = { Text(stringResource(action.label())) },
                )
            }
        }
    }

    private fun EggikuRing.PressAction.label(): StringResource = when (this) {
        EggikuRing.PressAction.MENU -> KMR.strings.eggiku_ring_action_menu
        EggikuRing.PressAction.MUSIC -> KMR.strings.eggiku_ring_action_music
        EggikuRing.PressAction.NEXT -> KMR.strings.eggiku_ring_action_next
        EggikuRing.PressAction.PREVIOUS -> KMR.strings.eggiku_ring_action_previous
        EggikuRing.PressAction.NOTHING -> KMR.strings.eggiku_ring_action_nothing
    }

    private companion object {
        const val PREVIEW_PANELS = 60
    }
}
// KMK <--
