package eu.kanade.presentation.music

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import eu.kanade.tachiyomi.data.music.EggikuAudioOutput
import eu.kanade.tachiyomi.data.music.EggikuMusic
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/** Eggiku: opens the big music player from anywhere (the reader capsule or the tab bar) */
object EggikuMusicUi {
    val bigPlayerOpen = MutableStateFlow(false)
}

/** Shows the big player sheet while it's open. Place once per screen that can open it. */
@Composable
fun EggikuBigPlayerHost() {
    val open by EggikuMusicUi.bigPlayerOpen.collectAsState()
    val nowPlaying by EggikuMusic.nowPlaying.collectAsState()
    if (!open) return
    val playing = nowPlaying
    if (playing == null) {
        LaunchedEffect(Unit) { EggikuMusicUi.bigPlayerOpen.value = false }
        return
    }
    EggikuBigPlayer(playing, onDismiss = { EggikuMusicUi.bigPlayerOpen.value = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EggikuBigPlayer(nowPlaying: EggikuMusic.NowPlaying, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val tint = rememberMusicTint(nowPlaying.art)
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = lerp(surface, tint, 0.16f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Art
            val art = remember(nowPlaying.art) { nowPlaying.art?.takeUnless { it.isRecycled }?.asImageBitmap() }
            Box(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth(0.78f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(tint.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                if (art != null) {
                    Image(
                        bitmap = art,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    )
                } else {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = tint, modifier = Modifier.size(72.dp))
                }
            }

            // Title
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = nowPlaying.title.ifBlank { nowPlaying.appName },
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = listOfNotNull(nowPlaying.artist.takeIf { it.isNotBlank() }, nowPlaying.appName).joinToString(" · ")
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Drag to seek
            SeekBar(nowPlaying, tint)

            // Main controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                IconButton(onClick = EggikuMusic::previous, modifier = Modifier.size(56.dp)) {
                    Icon(
                        Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(KMR.strings.music_previous),
                        modifier = Modifier.size(34.dp),
                    )
                }
                FilledIconButton(
                    onClick = EggikuMusic::togglePlayPause,
                    modifier = Modifier.size(72.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = tint, contentColor = onTint(tint)),
                ) {
                    Icon(
                        imageVector = if (nowPlaying.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (nowPlaying.isPlaying) KMR.strings.music_pause else KMR.strings.music_play,
                        ),
                        modifier = Modifier.size(38.dp),
                    )
                }
                IconButton(onClick = EggikuMusic::next, modifier = Modifier.size(56.dp)) {
                    Icon(
                        Icons.Filled.SkipNext,
                        contentDescription = stringResource(KMR.strings.music_next),
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            // The music app's own extra buttons (thumbs up, shuffle, repeat...), when it shares them
            if (nowPlaying.customActions.isNotEmpty()) {
                val onSurface = MaterialTheme.colorScheme.onSurface
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    nowPlaying.customActions.take(5).forEach { action ->
                        val icon = remember(nowPlaying.packageName, action.iconRes) {
                            EggikuMusic.actionIcon(context, nowPlaying.packageName, action.iconRes)
                                ?.let { runCatching { it.toBitmap(72, 72).asImageBitmap() }.getOrNull() }
                        }
                        IconButton(onClick = { EggikuMusic.customAction(action.action) }) {
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = action.name,
                                    colorFilter = ColorFilter.tint(onSurface),
                                    modifier = Modifier.size(24.dp),
                                )
                            } else {
                                Text(action.name.take(2), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Volume
            VolumeRow(tint)

            OutlinedButton(
                onClick = { if (!EggikuAudioOutput.show(context)) context.toast(KMR.strings.audio_output_unavailable) },
            ) {
                Icon(Icons.Outlined.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(KMR.strings.audio_output), modifier = Modifier.padding(start = 8.dp))
            }

            // Up next
            if (nowPlaying.upNext.isNotEmpty()) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(KMR.strings.music_up_next),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    nowPlaying.upNext.forEach { entry ->
                        val entryArt = remember(entry.art) { entry.art?.takeUnless { it.isRecycled }?.asImageBitmap() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { EggikuMusic.playFromQueue(entry.id) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tint.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (entryArt != null) {
                                    Image(entryArt, null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp))
                                } else {
                                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = tint)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    entry.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (entry.subtitle.isNotBlank()) {
                                    Text(
                                        entry.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekBar(nowPlaying: EggikuMusic.NowPlaying, tint: Color) {
    val duration = nowPlaying.durationMs
    var position by remember { mutableStateOf(nowPlaying.positionNow()) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(nowPlaying) {
        while (true) {
            position = nowPlaying.positionNow()
            if (!nowPlaying.isPlaying) break
            delay(500)
        }
    }
    val fraction = dragging ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = fraction,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { EggikuMusic.seekTo((it * duration).toLong()) }
                position = ((dragging ?: 0f) * duration).toLong()
                dragging = null
            },
            enabled = nowPlaying.canSeek && duration > 0,
            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                formatTime(if (dragging != null) ((dragging ?: 0f) * duration).toLong() else position),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (duration > 0) {
                Text(
                    formatTime(duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun VolumeRow(tint: Color) {
    val context = LocalContext.current
    val max = remember { EggikuMusic.maxVolume(context).coerceAtLeast(1) }
    var volume by remember { mutableIntStateOf(EggikuMusic.currentVolume(context)) }
    var sliding by remember { mutableFloatStateOf(-1f) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.AutoMirrored.Outlined.VolumeDown, contentDescription = null)
        Slider(
            value = if (sliding >= 0f) sliding else volume.toFloat(),
            onValueChange = {
                sliding = it
                val step = it.toInt()
                if (step != volume) {
                    volume = step
                    EggikuMusic.setVolume(context, step)
                }
            },
            onValueChangeFinished = { sliding = -1f },
            valueRange = 0f..max.toFloat(),
            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )
        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = null)
    }
}

internal fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
// KMK <--
