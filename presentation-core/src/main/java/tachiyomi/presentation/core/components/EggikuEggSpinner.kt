package tachiyomi.presentation.core.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Egg
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.material.LocalEggikuMotion

// KMK -->
/** Eggiku's loading egg without a job icon, for anywhere that's simply loading */
@Composable
fun EggikuEggSpinner(modifier: Modifier = Modifier, size: Dp = 48.dp, color: Color = MaterialTheme.colorScheme.primary) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size + size / 4).progressSemantics()) {
        Icon(
            imageVector = Icons.Filled.Egg,
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .size(size)
                .eggikuEggSpin(size),
        )
    }
}

/** A loading egg in the middle of whatever it's given */
@Composable
fun EggikuCenteredEgg(modifier: Modifier = Modifier, size: Dp = 48.dp) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { EggikuEggSpinner(size = size) }
}

/** Spins, settles with a little wobble and bobs. Holds still unless Motion is on Full. */
@Composable
fun Modifier.eggikuEggSpin(size: Dp): Modifier {
    val motion = LocalEggikuMotion.current
    if (motion.still || motion.reduceMotion) return this
    val transition = rememberInfiniteTransition(label = "egg")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1800
                0f at 0 using FastOutSlowInEasing
                360f at 1100 using LinearEasing
                372f at 1300
                354f at 1450
                364f at 1600
                360f at 1800
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin",
    )
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = -1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob",
    )
    return graphicsLayer {
        rotationZ = rotation
        translationY = bob * size.toPx() * 0.11f
    }
}
// KMK <--
