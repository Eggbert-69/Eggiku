package eu.kanade.tachiyomi.ui.reader.eggiku

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.Keep
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import exh.log.xLogE
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.core.common.preference.PreferenceStore
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.io.InputStream
import java.util.WeakHashMap
import kotlin.math.max

// KMK -->
/** The native side: Real-CUGAN through ncnn, on the GPU with Vulkan (CPU if there's no GPU) */
@Keep
object EggikuEnhanceNative {
    val loaded: Boolean = runCatching { System.loadLibrary("eggiku_enhance") }
        .onFailure { xLogE("AI enhance library not available", it) }
        .isSuccess

    external fun hasGpu(): Boolean
    external fun create(param: String, model: String, useGpu: Boolean, threads: Int): Long
    external fun usesGpu(handle: Long): Boolean
    external fun process(handle: Long, input: Bitmap, output: Bitmap, toneGuard: Float): Int
    external fun destroy(handle: Long)
}

/**
 * Eggiku AI enhance. Only runs when you tap Enhance in the reader's custom filter tab: every page
 * of the chapter that's smaller than your screen is redrawn at twice the size by a conservative
 * anime/manga upscaler (Real-CUGAN), with screentones kept close to the original. Enhanced pages
 * are saved, so that chapter opens with them straight away next time.
 */
object EggikuEnhance {

    sealed interface Progress {
        val chapterId: Long

        data class Working(override val chapterId: Long, val done: Int, val total: Int, val paused: Boolean) : Progress
        data class Done(override val chapterId: Long, val enhanced: Int, val total: Int) : Progress
        data class Failed(override val chapterId: Long, val message: String?) : Progress
    }

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val engineDispatcher = Dispatchers.Default.limitedParallelism(1)
    private val engineLock = Mutex()
    private var engine = 0L

    private val preferenceStore: PreferenceStore by lazy { Injekt.get() }

    /** Most space saved enhanced pages may take, in MB */
    fun cacheLimitMb() = preferenceStore.getInt("eggiku_enhance_cache_mb", 2048)

    private val mutableProgress = MutableStateFlow<Progress?>(null)

    /** What the current chapter is doing: drives the egg screen and the button */
    val progress: StateFlow<Progress?> = mutableProgress.asStateFlow()

    private val mutableSkipped = MutableStateFlow<Set<Long>>(emptySet())
    val skipped: StateFlow<Set<Long>> = mutableSkipped.asStateFlow()

    /** True while "Hold to compare" is pressed: pages show their originals */
    val comparing = MutableStateFlow(false)

    /** Chapter ids that have saved enhanced pages, for the button's label */
    private val mutableSavedChapters = MutableStateFlow<Set<Long>>(emptySet())
    val savedChapters: StateFlow<Set<Long>> = mutableSavedChapters.asStateFlow()

    private var currentChapter: ReaderChapter? = null
    private val jobs = mutableMapOf<Long, Job>()
    private var watchers = mutableListOf<Job>()
    private var compareWatcher: Job? = null

    private val originals = WeakHashMap<ReaderPage, () -> InputStream>()
    private val enhancedStreams = WeakHashMap<ReaderPage, () -> InputStream>()

    private const val MAX_OUTPUT_PIXELS = 36_000_000L
    private const val JPEG_QUALITY = 95

    val isSupported: Boolean get() = EggikuEnhanceNative.loaded

    fun currentChapterId(): Long? = currentChapter?.chapter?.id

    fun skip(chapterId: Long) {
        mutableSkipped.value = mutableSkipped.value + chapterId
    }

    /** Called whenever the reader's chapters change: puts saved enhanced pages back in place */
    fun onChapters(context: Context, chapters: ViewerChapters?) {
        val current = chapters?.currChapter ?: return
        val app = context.applicationContext
        currentChapter = current
        val id = current.chapter.id ?: return
        val running = jobs[id]?.isActive == true
        if (!running) {
            mutableProgress.value = savedCount(app, id).takeIf { it > 0 }?.let { Progress.Done(id, it, it) }
        }
        refreshSavedChapters(app)
        watchers.forEach { it.cancel() }
        watchers = listOfNotNull(chapters.prevChapter, current, chapters.nextChapter)
            .mapNotNull { chapter -> watchSaved(app, chapter) }
            .toMutableList()
        if (compareWatcher == null) {
            compareWatcher = scope.launch {
                comparing.collect { on -> swapForCompare(on) }
            }
        }
    }

    /** The Enhance button */
    fun enhanceCurrent(context: Context) {
        val chapter = currentChapter ?: return
        val id = chapter.chapter.id ?: return
        if (jobs[id]?.isActive == true) return
        val app = context.applicationContext
        mutableSkipped.value = mutableSkipped.value - id
        mutableProgress.value = Progress.Working(id, 0, chapter.pages?.size ?: 0, paused = false)
        jobs[id] = scope.launch {
            try {
                val (enhanced, total) = enhanceChapter(app, chapter, id)
                report(Progress.Done(id, enhanced, total))
                refreshSavedChapters(app)
                trimCache(app)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                xLogE("AI enhance failed", e)
                report(Progress.Failed(id, e.message))
            } finally {
                jobs.remove(id)
            }
        }
    }

    fun cancelAll() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        watchers.forEach { it.cancel() }
        watchers.clear()
        compareWatcher?.cancel()
        compareWatcher = null
        comparing.value = false
        mutableProgress.value = null
        currentChapter = null
        scope.launch(engineDispatcher) {
            engineLock.withLock {
                if (engine != 0L) EggikuEnhanceNative.destroy(engine)
                engine = 0L
            }
        }
    }

    private fun report(progress: Progress) {
        if (progress.chapterId == currentChapter?.chapter?.id) mutableProgress.value = progress
    }

    private suspend fun enhanceChapter(context: Context, chapter: ReaderChapter, id: Long): Pair<Int, Int> {
        chapter.stateFlow.first { it is ReaderChapter.State.Loaded || it is ReaderChapter.State.Error }
        val pages = chapter.pages ?: error("The chapter didn't load")
        val total = pages.size
        val handle = engine(context) ?: error("AI enhance couldn't start on this phone")
        val metrics = context.resources.displayMetrics
        // Pages at least this wide already look sharp on this screen
        val smallBelow = max(max(metrics.widthPixels, metrics.heightPixels) * 0.9f, 1400f)
        val folder = chapterDir(context, id)
        var enhanced = 0

        pages.forEachIndexed { i, page ->
            waitWhileHot(context, id, i, total)
            report(Progress.Working(id, i, total, paused = false))
            val existing = savedFile(folder, page.index)
            if (existing != null) {
                enhanced++
                apply(page, existing)
                return@forEachIndexed
            }
            val bytes = loadBytes(chapter, page) ?: return@forEachIndexed
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return@forEachIndexed
            if (w >= smallBelow) return@forEachIndexed
            if (4L * w * h > MAX_OUTPUT_PIXELS) return@forEachIndexed

            val file = File(folder, "${page.index}_${w}x$h.jpg")
            val ok = withContext(engineDispatcher) {
                engineLock.withLock { upscale(handle, bytes, w, h, file) }
            }
            if (ok) {
                enhanced++
                apply(page, file)
            }
        }
        return enhanced to total
    }

    private fun upscale(handle: Long, bytes: ByteArray, w: Int, h: Int, file: File): Boolean {
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return false
        val input = if (decoded.config == Bitmap.Config.ARGB_8888) {
            decoded
        } else {
            decoded.copy(Bitmap.Config.ARGB_8888, false).also { decoded.recycle() }
        }
        var output: Bitmap? = null
        try {
            output = Bitmap.createBitmap(w * 2, h * 2, Bitmap.Config.ARGB_8888)
            val result = EggikuEnhanceNative.process(handle, input, output, 1f)
            if (result != 0) {
                xLogE("AI enhance: page failed ($result)")
                return false
            }
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.outputStream().buffered().use { output.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            return tmp.renameTo(file)
        } catch (e: OutOfMemoryError) {
            xLogE("AI enhance: not enough memory for a ${w}x$h page", e)
            return false
        } finally {
            input.recycle()
            output?.recycle()
        }
    }

    private suspend fun engine(context: Context): Long? = withContext(engineDispatcher) {
        engineLock.withLock {
            if (engine != 0L) return@withLock engine
            if (!EggikuEnhanceNative.loaded) return@withLock null
            val dir = File(context.filesDir, "eggiku_enhance").apply { mkdirs() }
            val param = File(dir, "up2x-conservative.param")
            val model = File(dir, "up2x-conservative.bin")
            listOf(param, model).forEach { f ->
                if (!f.exists()) {
                    val tmp = File(dir, f.name + ".tmp")
                    context.assets.open("eggiku_enhance/${f.name}").use { input -> tmp.outputStream().use { input.copyTo(it) } }
                    tmp.renameTo(f)
                }
            }
            val gpu = runCatching { EggikuEnhanceNative.hasGpu() }.getOrDefault(false)
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
            engine = EggikuEnhanceNative.create(param.absolutePath, model.absolutePath, gpu, threads)
            engine.takeIf { it != 0L }
        }
    }

    private suspend fun waitWhileHot(context: Context, id: Long, done: Int, total: Int) {
        var heat = EggikuCoolEgg.current(context)
        while (heat == EggikuCoolEgg.Heat.HOT) {
            report(Progress.Working(id, done, total, paused = true))
            delay(10_000)
            heat = EggikuCoolEgg.current(context, heat)
        }
    }

    private suspend fun loadBytes(chapter: ReaderChapter, page: ReaderPage): ByteArray? {
        if (page.status != Page.State.Ready || page.stream == null) {
            val loader = chapter.pageLoader ?: return null
            val loading = scope.launch(Dispatchers.IO) { runCatching { loader.loadPage(page) } }
            val state = withTimeoutOrNull(90_000) {
                page.statusFlow.first { it == Page.State.Ready || it is Page.State.Error }
            }
            loading.cancel()
            if (state != Page.State.Ready) return null
        }
        // Always read the original, even if this page already shows an enhanced version
        val stream = originals[page] ?: page.stream ?: return null
        return withContext(Dispatchers.IO) { runCatching { stream().use { it.readBytes() } }.getOrNull() }
    }

    // Showing enhanced pages

    private suspend fun apply(page: ReaderPage, file: File) {
        withContext(Dispatchers.Main) {
            val current = page.stream ?: return@withContext
            if (enhancedStreams[page] === current) return@withContext
            originals[page] = current
            val enhanced: () -> InputStream = { file.inputStream() }
            enhancedStreams[page] = enhanced
            if (!comparing.value) {
                page.stream = enhanced
                redraw(page)
            }
        }
    }

    /** Makes the page's view load its image again */
    private suspend fun redraw(page: ReaderPage) {
        if (page.status != Page.State.Ready) return
        page.status = Page.State.DownloadImage
        delay(60)
        page.status = Page.State.Ready
    }

    private suspend fun swapForCompare(on: Boolean) {
        val pages = currentChapter?.pages ?: return
        withContext(Dispatchers.Main) {
            pages.forEach { page ->
                val enhanced = enhancedStreams[page] ?: return@forEach
                val original = originals[page] ?: return@forEach
                val want = if (on) original else enhanced
                if (page.stream !== want) {
                    page.stream = want
                    launch { redraw(page) }
                }
            }
        }
    }

    /** Puts saved enhanced pages in place as a chapter's pages load */
    private fun watchSaved(context: Context, chapter: ReaderChapter): Job? {
        val id = chapter.chapter.id ?: return null
        val folder = File(baseDir(context), id.toString())
        if (!folder.isDirectory) return null
        return scope.launch {
            chapter.stateFlow.first { it is ReaderChapter.State.Loaded }
            val pages = chapter.pages ?: return@launch
            folder.setLastModified(System.currentTimeMillis())
            pages.forEach { page ->
                val file = savedFile(folder, page.index) ?: return@forEach
                launch {
                    page.statusFlow.collect { state ->
                        if (state != Page.State.Ready || comparing.value) return@collect
                        val stream = page.stream ?: return@collect
                        if (enhancedStreams[page] === stream) return@collect
                        if (matchesOriginal(stream, file)) {
                            apply(page, file)
                        } else {
                            // The original changed (new scan or source): this one is out of date
                            file.delete()
                        }
                    }
                }
            }
        }
    }

    private suspend fun matchesOriginal(stream: () -> InputStream, file: File): Boolean = withContext(Dispatchers.IO) {
        val size = file.name.substringAfter('_').substringBefore('.').split('x')
        val w = size.getOrNull(0)?.toIntOrNull() ?: return@withContext false
        val h = size.getOrNull(1)?.toIntOrNull() ?: return@withContext false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { stream().use { BitmapFactory.decodeStream(it, null, bounds) } }
        bounds.outWidth == w && bounds.outHeight == h
    }

    // Saving

    private fun baseDir(context: Context) = File(context.cacheDir, "eggiku_enhanced").apply { mkdirs() }

    private fun chapterDir(context: Context, id: Long) = File(baseDir(context), id.toString()).apply {
        mkdirs()
        setLastModified(System.currentTimeMillis())
    }

    private fun savedFile(folder: File, index: Int): File? =
        folder.listFiles()?.firstOrNull { it.name.startsWith("${index}_") && it.name.endsWith(".jpg") }

    private fun savedCount(context: Context, id: Long): Int =
        File(baseDir(context), id.toString()).listFiles()?.count { it.name.endsWith(".jpg") } ?: 0

    private fun refreshSavedChapters(context: Context) {
        mutableSavedChapters.value = baseDir(context).listFiles()
            ?.filter { dir -> dir.listFiles()?.any { it.name.endsWith(".jpg") } == true }
            ?.mapNotNull { it.name.toLongOrNull() }
            ?.toSet()
            .orEmpty()
    }

    /** Space used by saved enhanced pages, in bytes */
    fun savedBytes(context: Context): Long =
        baseDir(context).walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    /** Drops the least recently opened chapters until everything fits under the limit */
    fun trimCache(context: Context) {
        val limit = cacheLimitMb().get().toLong() * 1024 * 1024
        val keep = currentChapter?.chapter?.id?.toString()
        val dirs = baseDir(context).listFiles()?.filter { it.isDirectory }?.sortedBy { it.lastModified() } ?: return
        var used = dirs.sumOf { dir -> dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() } }
        for (dir in dirs) {
            if (used <= limit) break
            if (dir.name == keep) continue
            val size = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
            if (dir.deleteRecursively()) used -= size
        }
        refreshSavedChapters(context)
    }

    /** For settings: wipe every saved enhanced page */
    fun clearSaved(context: Context) {
        runCatching { baseDir(context).deleteRecursively() }
        mutableSavedChapters.value = emptySet()
    }
}
// KMK <--
