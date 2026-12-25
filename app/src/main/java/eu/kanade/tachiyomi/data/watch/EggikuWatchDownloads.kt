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
        /** [waiting] while it holds for Wi-Fi or a connection */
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
        if (prefs(context).contains(id)) return@withContext null
        videoFile(context, id)?.takeIf { it.length() > 0 }
    }

    /** Everything that's downloaded or downloading, newest first */
    suspend fun list(context: Context): List<JfItem> = withContext(Dispatchers.IO) {
        folder(context).listFiles { f -> f.extension == "json" }.orEmpty()
            .map { it to it.lastModified() }
            .sortedByDescending { it.second }
            .mapNotNull { (file, _) -> runCatching { json.decodeFromString<JfItem>(file.readText()) }.getOrNull() }
            // KMK -->
            // What you watched without a connection shows on the card too
            .map { EggikuWatchSpots.applyTo(context, it) }
        // KMK <--
    }

    // KMK -->
    private const val WAITING_FOR_NEXT = "eggiku_watch_next"

    private fun nextPrefs(context: Context) = context.getSharedPreferences(WAITING_FOR_NEXT, Context.MODE_PRIVATE)

    /** You're finishing an episode you had downloaded: line up the next ones, if that's turned on */
    fun onNearlyDone(context: Context, item: JfItem) {
        val seriesId = item.seriesId ?: return
        if (Injekt.get<EggikuWatchPreferences>().keepNextDownloaded().get() <= 0) return
        val app = context.applicationContext
        scope.launch {
            if ((videoFile(app, item.id)?.length() ?: 0) <= 0) return@launch
            // Written down first: finishing it on a plane still gets the next one once there's a connection
            nextPrefs(app).edit { putString(seriesId, item.id) }
            downloadNext(app)
        }
    }

    /** Downloads the next episodes of every show waiting for them. Those that can't be reached yet keep waiting. */
    fun catchUp(context: Context) {
        val app = context.applicationContext
        scope.launch { downloadNext(app) }
    }

    private suspend fun downloadNext(app: Context) {
        val count = Injekt.get<EggikuWatchPreferences>().keepNextDownloaded().get()
        val waiting = nextPrefs(app)
        if (count <= 0) {
            waiting.edit { clear() }
            return
        }
        waiting.all.forEach { (seriesId, episodeId) ->
            if (episodeId !is String) return@forEach
            val next = runCatching { jellyfin.episodesAfter(seriesId, episodeId, count) }.getOrElse { return@forEach }
            next.forEach { start(app, it) }
            // Another episode may have been finished while this one was being looked up
            if (waiting.getString(seriesId, null) == episodeId) waiting.edit { remove(seriesId) }
        }
    }
    // KMK <--

    fun start(context: Context, item: JfItem) {
        // KMK -->
        if (!Injekt.get<EggikuWatchPreferences>().pretendPlus().get()) return
        // KMK <--
        val app = context.applicationContext
        scope.launch {
            if (prefs(app).contains(item.id) || (videoFile(app, item.id)?.length() ?: 0) > 0) return@launch
            val anyNetwork = !Injekt.get<EggikuWatchPreferences>().downloadOnWifiOnly().get()
            runCatching { enqueue(app, item, anyNetwork) }.onFailure {
                _states.value = _states.value + (item.id to State.Failed)
            }
        }
    }

    /** Stops waiting for Wi-Fi and downloads this one on mobile data */
    fun useMobileData(context: Context, item: JfItem) {
        val app = context.applicationContext
        scope.launch {
            val prefs = prefs(app)
            // Finished or cancelled in the meantime
            if (!prefs.contains(item.id)) return@launch
            manager(app).remove(prefs.getLong(item.id, -1))
            prefs.edit { remove(item.id) }
            runCatching { enqueue(app, item, anyNetwork = true) }.onFailure {
                _states.value = _states.value + (item.id to State.Failed)
            }
        }
    }

    private fun enqueue(app: Context, item: JfItem, anyNetwork: Boolean) {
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
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(anyNetwork)
            .setAllowedOverRoaming(false)
        val downloadId = manager(app).enqueue(request)
        prefs(app).edit { putLong(item.id, downloadId) }
        _states.value = _states.value + (item.id to State.Downloading(null))
        refresh(app)
    }

    /** Cancels a download or deletes a finished one */
    fun remove(context: Context, id: String) {
        val app = context.applicationContext
        scope.launch {
            val prefs = prefs(app)
            if (prefs.contains(id)) {
                manager(app).remove(prefs.getLong(id, -1))
                prefs.edit { remove(id) }
            }
            deleteFiles(app, id)
            _states.value = _states.value - id
        }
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
                // Nothing moves while everything waits for Wi-Fi, so look less often
                val moving = _states.value.values.any { it is State.Downloading && !it.waiting }
                delay(if (moving) 1_000 else 5_000)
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
                        val reason = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                        val waiting = status == DownloadManager.STATUS_PAUSED &&
                            (reason == DownloadManager.PAUSED_QUEUED_FOR_WIFI || reason == DownloadManager.PAUSED_WAITING_FOR_NETWORK)
                        result[id] = State.Downloading(if (total > 0) done.toFloat() / total else null, waiting)
                    }
                }
            }
        }
        _states.value = result
        return active
    }
}
// KMK <--
