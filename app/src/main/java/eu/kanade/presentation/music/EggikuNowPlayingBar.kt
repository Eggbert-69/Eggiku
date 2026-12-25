package eu.kanade.presentation.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.music.EggikuMusic
import eu.kanade.tachiyomi.data.music.EggikuMusicPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.GlassDefaults
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.growIn
import tachiyomi.presentation.core.components.material.shrinkOut
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.abs
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->
/**
 * Eggiku: a slim now-playing bar above the main tabs. Shows only while music is playing (and stays
 * if you pause it from here). Tap for the big player, swipe sideways to skip.
 */
@Composable
fun EggikuNowPlayingBar(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val preferences = remember { Injekt.get<EggikuMusicPreferences>() }
    val enabled by preferences.tabBar().collectPrefAsState()
    if (!enabled) return

    DisposableEffect(Unit) {
        EggikuMusic.start(context)
        onDispose { EggikuMusic.stop() }
    }
    val nowPlaying by EggikuMusic.nowPlaying.collectAsState()
    var pausedHere by remember { mutableStateOf(false) }
    LaunchedEffect(nowPlaying?.isPlaying) {
        if (nowPlaying?.isPlaying == true) pausedHere = false
    }
    val playing = nowPlaying
    val visible = playing != null && (playing.isPlaying || pausedHere)

    val motion = LocalEggikuMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = motion.growIn(),
        exit = motion.shrinkOut(),
        modifier = modifier,
    ) {
        val shown = playing ?: return@AnimatedVisibility
        NowPlayingRow(
            nowPlaying = shown,
            onPlayPause = {
                if (shown.isPlaying) pausedHere = true
                EggikuMusic.togglePlayPause()
            },
        )
    }
}

@Composable
private fun NowPlayingRow(nowPlaying: EggikuMusic.NowPlaying, onPlayPause: () -> Unit) {
    val tint = rememberMusicTint(nowPlaying.art)
    val scope = rememberCoroutineScope()
    val motion = LocalEggikuMotion.current
    val offset = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(nowPlaying) {
        while (true) {
            val d = nowPlaying.durationMs
            progress.animateTo(if (d > 0) (nowPlaying.positionNow().toFloat() / d).coerceIn(0f, 1f) else 0f, motion.tween(250))
            if (!nowPlaying.isPlaying) break
            delay(1_000)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = offset.value
                    alpha = 1f - (abs(offset.value) / (size.width.coerceAtLeast(1f))).coerceIn(0f, 0.6f)
                }
                .glass(shape = GlassDefaults.BarShape)
                .clip(GlassDefaults.BarShape)
                .background(tint.copy(alpha = 0.16f))
                .pointerInput(motion) {
                    val threshold = 72.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val dx = offset.value
                            scope.launch {
                                if (abs(dx) > threshold) {
                                    if (dx < 0) EggikuMusic.next() else EggikuMusic.previous()
                                    offset.animateTo(if (dx < 0) -size.width.toFloat() else size.width.toFloat(), motion.tween(120))
                                    offset.snapTo(0f)
                                } else {
                                    offset.animateTo(0f, motion.spring())
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f, motion.spring()) } },
                    ) { change, amount ->
                        change.consume()
                        scope.launch { offset.snapTo(offset.value + amount) }
                    }
                }
                .clickable { EggikuMusicUi.bigPlayerOpen.value = true },
        ) {
            Row(
                modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val art = remember(nowPlaying.art) { nowPlaying.art?.takeUnless { it.isRecycled }?.asImageBitmap() }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (art != null) {
                        Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.size(36.dp))
                    } else {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        text = nowPlaying.title.ifBlank { nowPlaying.appName },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = nowPlaying.artist.ifBlank { nowPlaying.appName },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (nowPlaying.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (nowPlaying.isPlaying) KMR.strings.music_pause else KMR.strings.music_play,
                        ),
                    )
                }
                IconButton(onClick = EggikuMusic::next) {
                    Icon(Icons.Filled.SkipNext, contentDescription = stringResource(KMR.strings.music_next))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .padding(horizontal = 18.dp)
                    .drawBehind {
                        drawRect(color = tint.copy(alpha = 0.2f))
                        drawRect(color = tint, size = size.copy(width = size.width * progress.value))
                    },
            )
            Box(Modifier.height(4.dp))
        }
    }
}
// KMK <--
