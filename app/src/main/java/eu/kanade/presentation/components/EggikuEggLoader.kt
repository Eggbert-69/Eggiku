package eu.kanade.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Egg
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.material.LocalEggikuMotion

// KMK -->

/** What the egg loader is busy with; each job wears its own little icon */
enum class EggikuLoaderJob(val icon: ImageVector) {
    TRANSLATE(Icons.Outlined.Translate),
    BACKUP(Icons.Outlined.CloudUpload),
    RESTORE(Icons.Outlined.CloudDownload),
    SEARCH(Icons.Outlined.Search),
    PICTURE(Icons.Outlined.ImageSearch),
    MIGRATE(Icons.Outlined.SwapHoriz),
    DOWNLOAD(Icons.Outlined.Download),
    LOADING(Icons.Outlined.AutoStories),
}

/**
 * Eggiku's one loader: an egg that spins and settles with a little wobble, wearing an icon for the
 * job (a speech bubble for translating, a cloud for backups, a magnifying glass for search…), with
 * a title, a line on how far along it is, and a progress bar when the amount is known.
 */
@Composable
fun EggikuEggLoader(
    job: EggikuLoaderJob,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    /** 0..1 when known; null shows a bar that keeps moving */
    progress: Float? = null,
    showBar: Boolean = true,
    eggSize: Dp = 88.dp,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.padding(16.dp),
    ) {
        EggikuSpinningEgg(job = job, size = eggSize)
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        detail?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (showBar) {
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(0.7f),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(0.7f))
            }
        }
    }
}

/** The egg on its own, wearing [job]'s icon. Holds still when Motion is off */
@Composable
fun EggikuSpinningEgg(job: EggikuLoaderJob, size: Dp = 88.dp, modifier: Modifier = Modifier) {
    val motion = LocalEggikuMotion.current
    val spin = if (motion.still || motion.reduceMotion) Modifier else spinningEggMotion()
    Box(modifier = modifier.size(size + size / 4)) {
        Icon(
            imageVector = Icons.Filled.Egg,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.Center)
                .size(size)
                .then(spin),
        )
        // The job's icon sits on the egg and doesn't spin, so it's always readable
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(size * 0.42f)
                .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                .padding(2.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        ) {
            Icon(
                imageVector = job.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(size * 0.24f),
            )
        }
    }
}

@Composable
private fun spinningEggMotion(): Modifier {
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
        targetValue = -10f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob",
    )
    return Modifier.graphicsLayer {
        rotationZ = rotation
        translationY = bob * density
    }
}
// KMK <--
