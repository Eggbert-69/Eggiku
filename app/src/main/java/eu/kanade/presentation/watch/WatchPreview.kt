package eu.kanade.presentation.watch

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.imageLoader
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import coil3.toBitmap
import eu.kanade.tachiyomi.data.watch.EggikuJellyfin
import eu.kanade.tachiyomi.data.watch.JfPreviews
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/**
 * The picture at a moment of the video, cut from the sheets the server made. While a new sheet loads, the last
 * picture stays up, so dragging never flashes black.
 */
@Composable
internal fun WatchPreview(previews: JfPreviews, positionMs: Long, modifier: Modifier = Modifier, width: Dp = 208.dp) {
    val context = LocalContext.current
    val spot = previews.spot(positionMs)
    var sheet by remember(previews) { mutableStateOf<Pair<Int, ImageBitmap>?>(null) }
    val last = remember(previews) { arrayOfNulls<JfPreviews.Spot>(1) }
    LaunchedEffect(previews, spot.sheet) {
        loadPreviewSheet(context, previews, spot.sheet)?.let { sheet = spot.sheet to it }
    }
    val loaded = sheet
    if (loaded != null && loaded.first == spot.sheet) last[0] = spot
    val shown = last[0]
    val info = previews.info
    val shape = RoundedCornerShape(14.dp)
    Canvas(
        modifier
            .width(width)
            .aspectRatio(info.width.toFloat() / info.height)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.6f))
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape),
    ) {
        if (loaded == null || shown == null) return@Canvas
        val from = IntOffset(shown.column * info.width, shown.row * info.height)
        // The last sheet can be cut short
        if (from.x + info.width > loaded.second.width || from.y + info.height > loaded.second.height) return@Canvas
        drawImage(
            image = loaded.second,
            srcOffset = from,
            srcSize = IntSize(info.width, info.height),
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            filterQuality = FilterQuality.Medium,
        )
    }
}

/** Also called when the controls come up, so the first picture is there as soon as the dot is held */
internal suspend fun loadPreviewSheet(context: Context, previews: JfPreviews, sheet: Int): ImageBitmap? {
    val jellyfin = Injekt.get<EggikuJellyfin>()
    val request = ImageRequest.Builder(context)
        .data(jellyfin.previewUrl(previews, sheet))
        .size(Size.ORIGINAL)
        // Unlike posters, these need you to be signed in
        .httpHeaders(NetworkHeaders.Builder().set("Authorization", jellyfin.authHeader()).build())
        .build()
    return (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()?.asImageBitmap()
}
// KMK <--
