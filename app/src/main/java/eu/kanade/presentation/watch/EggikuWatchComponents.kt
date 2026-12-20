package eu.kanade.presentation.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.data.watch.EggikuJellyfin
import eu.kanade.tachiyomi.data.watch.JfItem
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
// Eggiku Watch: cards for movies, shows and episodes

@Composable
internal fun rememberJellyfin(): EggikuJellyfin = remember { Injekt.get() }

/** A poster: movies and shows */
@Composable
fun WatchPosterCard(
    item: JfItem,
    width: Dp?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    // KMK -->
    // The Oculus shelf is all 3D already, so it shows a small "3D side by side" pill instead
    stamp3D: Boolean = true,
    // KMK <--
) {
    val jellyfin = rememberJellyfin()
    Column(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .clip(RoundedCornerShape(EggflixColors.corner))
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(EggflixColors.corner))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            WatchImage(jellyfin.posterUrl(item, 360))
            // KMK -->
            if (item.is3D && stamp3D) Watch3DLabel()
            CardBadges(item, show3DKind = item.is3D && !stamp3D, modifier = Modifier.align(Alignment.TopStart))
            // KMK <--
            val unwatched = item.userData?.unplayedItemCount ?: 0
            when {
                item.userData?.played == true -> Icon(
                    Icons.Filled.CheckCircle,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape),
                )
                item.isSeries && unwatched > 0 -> Text(
                    text = unwatched.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
            ProgressLine(item.progress.takeIf { it in 0.01f..0.99f }, Modifier.align(Alignment.BottomCenter))
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
        )
        // KMK -->
        // Episodes say which show and episode they are, since they share the show's cover
        val subtitle = if (item.isEpisode) {
            listOfNotNull(item.seriesName, item.episodeTag).joinToString(" · ").ifBlank { null }
        } else {
            item.productionYear?.toString()
        }
        // KMK <--
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

/** A wide card: episodes and things you're partway through */
@Composable
fun WatchWideCard(item: JfItem, width: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val jellyfin = rememberJellyfin()
    Column(
        modifier = modifier
            .width(width)
            .clip(RoundedCornerShape(EggflixColors.corner))
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(EggflixColors.corner))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            WatchImage(jellyfin.wideUrl(item, 520))
            if (item.is3D) Watch3DLabel()
            // KMK -->
            CardBadges(item, show3DKind = false, modifier = Modifier.align(Alignment.TopStart))
            // KMK <--
            ProgressLine(item.progress.takeIf { it > 0.01f }, Modifier.align(Alignment.BottomCenter))
        }
        Text(
            text = if (item.isEpisode) item.seriesName ?: item.name else item.name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
        )
        val sub = if (item.isEpisode) listOfNotNull(item.episodeTag, item.name).joinToString(" · ") else item.productionYear?.toString()
        if (!sub.isNullOrBlank()) {
            Text(
                sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

// KMK -->
/** EggFlix: the video's resolution (and for 3D movies, how it's packed) in the corner of a card */
@Composable
private fun CardBadges(item: JfItem, show3DKind: Boolean, modifier: Modifier = Modifier) {
    val resolution = item.resolution
    val kind = item.threeDKind.takeIf { show3DKind }
    if (resolution == null && kind == null) return
    Row(modifier.padding(6.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
        if (kind != null) EggflixBadge("3D " + kind, EggflixColors.oculus, filled = true)
        if (resolution != null) EggflixBadge(resolution, resolutionColor(resolution))
    }
}
// KMK <--

/**
 * A huge "3D" stamped across the cover of 3D movies, in the red and cyan of 3D glasses.
 * Sized from the picture it sits on, so it's big on posters and still fits on small cards.
 */
@Composable
fun Watch3DLabel(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val size = (minOf(maxWidth.value, maxHeight.value * 1.4f) * 0.42f).sp
        val nudge = (maxWidth.value * 0.018f).coerceIn(1.5f, 6f).dp
        val style = MaterialTheme.typography.displayLarge.copy(
            fontSize = size,
            lineHeight = size,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.02f).em,
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent))),
        )
        Text("3D", style = style, color = Color(0xFFFF2A4D).copy(alpha = 0.9f), modifier = Modifier.offset(x = -nudge))
        Text("3D", style = style, color = Color(0xFF00E5FF).copy(alpha = 0.9f), modifier = Modifier.offset(x = nudge))
        Text("3D", style = style, color = Color.White)
    }
}

@Composable
fun WatchImage(url: String?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
            Icons.Outlined.Movie,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(32.dp),
        )
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun ProgressLine(progress: Float?, modifier: Modifier = Modifier) {
    if (progress == null) return
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .background(Color.Black.copy(alpha = 0.45f)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(Brush.horizontalGradient(listOf(EggflixColors.gradientStart, EggflixColors.accent))),
        )
    }
}

/** Darkens the bottom of a picture so white text on it stays readable */
val WatchScrim = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))

@Composable
fun WatchSectionTitle(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        action()
    }
}

internal fun formatRuntime(ms: Long): String? {
    if (ms <= 0) return null
    val minutes = ms / 60_000
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}
// KMK <--
