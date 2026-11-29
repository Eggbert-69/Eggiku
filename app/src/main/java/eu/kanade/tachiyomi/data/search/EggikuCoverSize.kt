package eu.kanade.tachiyomi.data.search

import android.app.Application
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.online.HttpSource
import exh.log.xLogE
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.model.Manga
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.io.InputStream
import kotlin.math.ln

// KMK -->
/**
 * Eggiku: how big each cover really is (width × height), read from the first few KB of the image
 * file without downloading or decoding the whole thing. Sizes are kept on disk so a cover is only
 * measured once. Used as a tie-breaker when picking the best source for a series.
 */
object EggikuCoverSize {

    data class Size(val width: Int, val height: Int) {
        val pixels: Long get() = width.toLong() * height
        override fun toString() = "$width×$height"
    }

    /** Header bytes to read; enough for JPEG files with big EXIF blocks before the frame header */
    private const val HEAD_BYTES = 96 * 1024
    private const val MAX_SAVED = 4000
    private const val TIMEOUT_MS = 8_000L

    private val app by lazy { Injekt.get<Application>() }
    private val network by lazy { Injekt.get<NetworkHelper>() }
    private val file by lazy { File(app.filesDir, "eggiku_cover_sizes.txt") }

    private val _known = MutableStateFlow<Map<String, Size>>(emptyMap())

    /** Every size measured so far, by cover url */
    val known: StateFlow<Map<String, Size>> = _known.asStateFlow()

    @Volatile private var loaded = false
    private val failed = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val semaphore = Semaphore(6)

    fun get(url: String?): Size? = url?.let { _known.value[it] }

    fun get(manga: Manga): Size? = get(manga.thumbnailUrl)

    /**
     * Sizes this close together count as the same, so a few stray pixels never decide anything:
     * each step is about 15% more pixels. -1 when the size isn't known.
     */
    fun bucket(size: Size?): Int = if (size == null || size.pixels <= 0) -1 else (ln(size.pixels.toDouble()) / ln(1.15)).toInt()

    fun bucket(manga: Manga): Int = bucket(get(manga))

    /** Measures every cover that isn't known yet. Safe to call again with the same series */
    suspend fun measure(entries: List<Pair<Source?, Manga>>) = withIOContext {
        ensureLoaded()
        val todo = entries
            .filter { (_, manga) ->
                val url = manga.thumbnailUrl
                !url.isNullOrBlank() && url.startsWith("http") && url !in _known.value && url !in failed
            }
            .distinctBy { it.second.thumbnailUrl }
        if (todo.isEmpty()) return@withIOContext
        coroutineScope {
            todo.map { (source, manga) ->
                async {
                    semaphore.withPermit {
                        // Only Cool egg mode slows this down: pause while hot, go gently while warm
                        when (EggikuCoolEgg.current(app)) {
                            EggikuCoolEgg.Heat.HOT -> return@withPermit
                            EggikuCoolEgg.Heat.WARM -> delay(400)
                            EggikuCoolEgg.Heat.COOL -> Unit
                        }
                        val url = manga.thumbnailUrl ?: return@withPermit
                        val size = withTimeoutOrNull(TIMEOUT_MS) { fetch(url, source) }
                        if (size != null) {
                            _known.update { it + (url to size) }
                        } else {
                            failed += url
                        }
                    }
                }
            }.awaitAll()
        }
        save()
    }

    private fun fetch(url: String, source: Source?): Size? {
        val http = source as? HttpSource
        val client: OkHttpClient = http?.client ?: network.client
        val headers: Headers = http?.headers ?: Headers.Builder().build()
        val request = Request.Builder()
            .url(url)
            .headers(headers)
            .header("Range", "bytes=0-${HEAD_BYTES - 1}")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val head = response.body.byteStream().readUpTo(HEAD_BYTES)
                EggikuImageHeader.size(head)
            }
        } catch (e: Exception) {
            xLogE("Eggiku: couldn't measure cover $url", e)
            null
        }
    }

    private fun InputStream.readUpTo(max: Int): ByteArray {
        val out = ByteArray(max)
        var total = 0
        while (total < max) {
            val read = read(out, total, max - total)
            if (read <= 0) break
            total += read
        }
        return out.copyOf(total)
    }

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val saved = try {
                if (file.exists()) {
                    file.readLines().mapNotNull { line ->
                        val parts = line.split('\t')
                        if (parts.size != 3) return@mapNotNull null
                        val w = parts[1].toIntOrNull() ?: return@mapNotNull null
                        val h = parts[2].toIntOrNull() ?: return@mapNotNull null
                        parts[0] to Size(w, h)
                    }.toMap()
                } else {
                    emptyMap()
                }
            } catch (e: Exception) {
                emptyMap()
            }
            _known.update { saved + it }
            loaded = true
        }
    }

    private fun save() {
        try {
            val lines = _known.value.entries.toList().takeLast(MAX_SAVED)
                .joinToString("\n") { (url, size) -> "$url\t${size.width}\t${size.height}" }
            file.writeText(lines)
        } catch (e: Exception) {
            xLogE("Eggiku: couldn't save cover sizes", e)
        }
    }
}

/** Reads width and height from the start of a JPEG, PNG, WebP or GIF file */
internal object EggikuImageHeader {

    fun size(b: ByteArray): EggikuCoverSize.Size? = when {
        b.size >= 24 && b.u8(0) == 0x89 && b.ascii(1, 3) == "PNG" ->
            ok(b.be32(16), b.be32(20))
        b.size >= 10 && b.ascii(0, 3) == "GIF" ->
            ok(b.le16(6), b.le16(8))
        b.size >= 30 && b.ascii(0, 4) == "RIFF" && b.ascii(8, 4) == "WEBP" -> webp(b)
        b.size >= 4 && b.u8(0) == 0xFF && b.u8(1) == 0xD8 -> jpeg(b)
        else -> null
    }

    private fun ok(w: Int, h: Int) = if (w in 1..60_000 && h in 1..60_000) EggikuCoverSize.Size(w, h) else null

    private fun webp(b: ByteArray): EggikuCoverSize.Size? = when (b.ascii(12, 4)) {
        "VP8X" -> ok(1 + b.le24(24), 1 + b.le24(27))
        "VP8L" -> {
            val bits = b.le32(21)
            ok(1 + (bits and 0x3FFF), 1 + ((bits shr 14) and 0x3FFF))
        }
        "VP8 " -> ok(b.le16(26) and 0x3FFF, b.le16(28) and 0x3FFF)
        else -> null
    }

    private fun jpeg(b: ByteArray): EggikuCoverSize.Size? {
        var i = 2
        while (i + 9 < b.size) {
            if (b.u8(i) != 0xFF) {
                i++
                continue
            }
            val marker = b.u8(i + 1)
            when {
                marker == 0xFF -> i++
                marker == 0xD8 || marker == 0x01 || marker in 0xD0..0xD7 -> i += 2
                // Start of frame (baseline, progressive, ...), but not DHT / JPG / DAC
                marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC ->
                    return ok(b.be16(i + 7), b.be16(i + 5))
                else -> {
                    val length = b.be16(i + 2)
                    if (length < 2) return null
                    i += 2 + length
                }
            }
        }
        return null
    }

    private fun ByteArray.u8(i: Int) = this[i].toInt() and 0xFF
    private fun ByteArray.be16(i: Int) = (u8(i) shl 8) or u8(i + 1)
    private fun ByteArray.be32(i: Int) = (u8(i) shl 24) or (u8(i + 1) shl 16) or (u8(i + 2) shl 8) or u8(i + 3)
    private fun ByteArray.le16(i: Int) = u8(i) or (u8(i + 1) shl 8)
    private fun ByteArray.le24(i: Int) = u8(i) or (u8(i + 1) shl 8) or (u8(i + 2) shl 16)
    private fun ByteArray.le32(i: Int) = u8(i) or (u8(i + 1) shl 8) or (u8(i + 2) shl 16) or (u8(i + 3) shl 24)
    private fun ByteArray.ascii(i: Int, n: Int) = if (i + n <= size) String(this, i, n, Charsets.US_ASCII) else ""
}
// KMK <--
