package mihon.feature.migration.list.search

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.model.Manga
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.concurrent.ConcurrentHashMap

// KMK -->
/**
 * Eggiku: a tiny fingerprint of a cover (a 64-bit difference hash), to tell whether two sources
 * show the same cover art. Only ever a bonus: plenty of sources use different covers for the same
 * series, so different covers never count against a match.
 */
object EggikuCoverHash {

    private val app by lazy { Injekt.get<Application>() }
    private val hashes = ConcurrentHashMap<String, Long>()
    private const val TIMEOUT_MS = 8_000L

    private suspend fun hash(manga: Manga): Long? = withIOContext {
        val url = manga.thumbnailUrl?.takeIf { it.isNotBlank() } ?: return@withIOContext null
        hashes[url]?.let { return@withIOContext it }
        val image = withTimeoutOrNull(TIMEOUT_MS) {
            val request = ImageRequest.Builder(app)
                .data(manga)
                .size(64)
                .allowHardware(false)
                .build()
            app.imageLoader.execute(request).image
        } ?: return@withIOContext null
        val small = try {
            Bitmap.createScaledBitmap(image.toBitmap(), 9, 8, true)
        } catch (_: Exception) {
            return@withIOContext null
        }
        var bits = 0L
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                if (luma(small.getPixel(x, y)) > luma(small.getPixel(x + 1, y))) bits = bits or (1L shl (y * 8 + x))
            }
        }
        hashes[url] = bits
        bits
    }

    private fun luma(pixel: Int): Int = (Color.red(pixel) * 299 + Color.green(pixel) * 587 + Color.blue(pixel) * 114) / 1000

    /** 0..1 how alike the two covers look, or null if either couldn't be loaded */
    suspend fun similarity(a: Manga, b: Manga): Double? {
        val x = hash(a) ?: return null
        val y = hash(b) ?: return null
        return 1.0 - java.lang.Long.bitCount(x xor y) / 64.0
    }
}
// KMK <--
