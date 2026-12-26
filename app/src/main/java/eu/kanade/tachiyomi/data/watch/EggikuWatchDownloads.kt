package eu.kanade.tachiyomi.data.watch

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

// KMK -->

/**
 * Eggiku Watch downloads: saves the original video file to the phone so it plays without a
 * connection. Uses Android's download manager, so a download keeps going with the app closed and
 * shows in the notification shade. Files stay in the app's own folder and go away with the app.
 */
object EggikuWatchDownloads {

    sealed interface State {
        /** [waiting]: a smart download holding on until there's Wi-Fi again */
        data class Downloading(val progress: Float?, val waiting: Boolean = false) : State
        data object Done : State
        data object Failed : State
    }

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
    // Serialize file mutations and polling so an older scan can't resurrect a cancelled download.
    private val worker = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + worker)
    private val jellyfin: EggikuJellyfin by lazy { Injekt.get() }

    private val _states = MutableStateFlow<Map<String, State>>(emptyMap())

    /** What's downloaded or downloading, by item id */
    val states: StateFlow<Map<String, State>> = _states.asStateFlow()

    private var watchJob: Job? = null

    private fun folder(context: Context): File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "watch").apply { mkdirs() }

    private fun prefs(context: Context) = context.getSharedPreferences("eggiku_watch_downloads", Context.MODE_PRIVATE)

    private fun manager(context: Context) = context.getSystemService(DownloadManager::class.java)

    private fun videoFile(context: Context, id: String): File? =
        folder(context).listFiles()?.firstOrNull { it.nameWithoutExtension == id && it.extension != "json" }

    /** The downloaded file for [id], if it finished */
    suspend fun localFile(context: Context, id: String): File? = withContext(worker) {
        // It may have finished while the app was closed
        if (prefs(context).contains(id)) update(context)
        if (prefs(context).contains(id)) return@withContext null
        videoFile(context, id)?.takeIf { it.length() > 0 }
    }

    /** Everything that's downloaded or downloading, newest first */
    suspend fun list(context: Context): List<JfItem> = withContext(Dispatchers.IO) {
        folder(context).listFiles { f -> f.extension == "json" }.orEmpty()
            .map { it to it.lastModified() }
            .sortedByDescending { it.second }
            .mapNotNull { (file, _) -> runCatching { json.decodeFromString<JfItem>(file.readText()) }.getOrNull() }
    }

    fun start(context: Context, item: JfItem) {
        // KMK -->
        if (!Injekt.get<EggikuWatchPreferences>().pretendPlus().get()) return
        // KMK <--
        val app = context.applicationContext
        scope.launch {
            if (prefs(app).contains(item.id) || (videoFile(app, item.id)?.length() ?: 0) > 0) return@launch
            runCatching { enqueue(app, item) }.onFailure {
                _states.value = _states.value + (item.id to State.Failed)
            }
        }
    }

    /** What's on the phone right now, for smart downloads */
    data class Stored(val downloading: Set<String>, val done: Set<String>, val freeBytes: Long) {
        val all: Set<String> get() = downloading + done
    }

    suspend fun stored(context: Context): Stored = withContext(worker) {
        val app = context.applicationContext
        update(app)
        val states = _states.value
        Stored(
            downloading = states.filterValues { it is State.Downloading }.keys,
            done = states.filterValues { it == State.Done }.keys,
            freeBytes = folder(app).usableSpace,
        )
    }

    /** Starts a smart download: Wi-Fi only, and quiet once it's done */
    suspend fun startSmart(context: Context, item: JfItem) = withContext(worker) {
        val app = context.applicationContext
        if (prefs(app).contains(item.id) || (videoFile(app, item.id)?.length() ?: 0) > 0) return@withContext
        enqueue(app, item, smart = true)
    }

    /** Deletes a smart download that's no longer needed */
    suspend fun clear(context: Context, id: String) = withContext(worker) {
        delete(context.applicationContext, id)
    }

    private fun enqueue(app: Context, item: JfItem, smart: Boolean = false) {
        val ext = item.path?.substringAfterLast('.', "")?.takeIf { it.length in 2..4 } ?: "mkv"
        val dir = folder(app)
        File(dir, "${item.id}.json").writeText(json.encodeToString(JfItem.serializer(), item))
        val target = File(dir, "${item.id}.$ext")
        target.delete()
        val title = listOfNotNull(item.seriesName, item.episodeTag, item.name).joinToString(" · ")
        val request = DownloadManager.Request(Uri.parse("${jellyfin.baseUrl}/Items/${item.id}/Download"))
            .addRequestHeader("Authorization", jellyfin.authHeader())
            .setTitle(title)
            .setDescription("Eggiku Watch")
            .setDestinationUri(Uri.fromFile(target))
            .setNotificationVisibility(
                if (smart) {
                    DownloadManager.Request.VISIBILITY_VISIBLE
                } else {
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                },
            )
            .setAllowedOverMetered(!smart)
            .setAllowedOverRoaming(false)
        val downloadId = manager(app).enqueue(request)
        prefs(app).edit { putLong(item.id, downloadId) }
        _states.value = _states.value + (item.id to State.Downloading(null))
        // A nightly run has nobody watching the progress; screens refresh when they open
        if (!smart) refresh(app)
    }

    /** Cancels a download or deletes a finished one */
    fun remove(context: Context, id: String) {
        val app = context.applicationContext
        scope.launch {
            EggikuWatchSmartDownloads.onRemovedByHand(id)
            delete(app, id)
        }
    }

    private fun delete(app: Context, id: String) {
        val prefs = prefs(app)
        if (prefs.contains(id)) {
            manager(app).remove(prefs.getLong(id, -1))
            prefs.edit { remove(id) }
        }
        deleteFiles(app, id)
        _states.value = _states.value - id
    }

    private fun deleteFiles(context: Context, id: String) {
        folder(context).listFiles { f -> f.nameWithoutExtension == id }?.forEach { it.delete() }
    }

    /** Reads the download states and keeps them current while something is downloading */
    @Synchronized
    fun refresh(context: Context) {
        val app = context.applicationContext
        if (watchJob?.isActive == true) return
        watchJob = scope.launch {
            while (isActive) {
                val active = update(app)
                if (!active) break
                // Smart downloads can wait hours for Wi-Fi; no need to look every second then
                val moving = _states.value.values.any { it is State.Downloading && !it.waiting }
                delay(if (moving) 1_000 else 10_000)
            }
        }
    }

    private fun update(context: Context): Boolean {
        val prefs = prefs(context)
        val result = mutableMapOf<String, State>()
        // Finished ones: a file with no download still running
        val files = folder(context).listFiles().orEmpty()
        val videos = files.asSequence().filter { it.extension != "json" }.associateBy { it.nameWithoutExtension }
        for (meta in files) {
            if (meta.extension != "json") continue
            val id = meta.nameWithoutExtension
            if (!prefs.contains(id) && (videos[id]?.length() ?: 0L) > 0) result[id] = State.Done
        }
        var active = false
        prefs.all.forEach { (id, value) ->
            val downloadId = value as? Long ?: return@forEach
            manager(context).query(DownloadManager.Query().setFilterById(downloadId)).use { c ->
                if (!c.moveToFirst()) {
                    prefs.edit { remove(id) }
                    deleteFiles(context, id)
                    result[id] = State.Failed
                    return@use
                }
                val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        prefs.edit { remove(id) }
                        result[id] = State.Done
                    }
                    DownloadManager.STATUS_FAILED -> {
                        prefs.edit { remove(id) }
                        manager(context).remove(downloadId)
                        deleteFiles(context, id)
                        result[id] = State.Failed
                    }
                    else -> {
                        active = true
                        val waiting = status == DownloadManager.STATUS_PAUSED && EggikuWatchSmartDownloads.isOurs(id)
                        val progress = if (total > 0) done.toFloat() / total else null
                        // No endless spinner for one that isn't moving
                        result[id] = State.Downloading(if (waiting) progress ?: 0f else progress, waiting)
                    }
                }
            }
        }
        _states.value = result
        return active
    }
}
// KMK <--
