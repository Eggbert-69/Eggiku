package eu.kanade.tachiyomi.data.watch

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.util.system.EggikuSuperSaver
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import logcat.LogPriority
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat
import tachiyomi.presentation.widget.eggiku.EggikuMissionControlWidget
import tachiyomi.presentation.widget.eggiku.EggikuMissionControlWidgetData
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

// KMK -->

/**
 * Mission Control (the media PC's dashboard) on the phone. Lives behind the Eggflix server at
 * `/mc`. Pairing needs the Eggflix admin sign-in plus pressing Allow on the PC; after that this
 * phone has its own key, kept out of backups. Everything here only reads.
 */
object EggikuMissionControl {

    class NotPairedException : IOException("This phone isn't paired")

    private val store: PreferenceStore by lazy { Injekt.get() }
    private val jellyfin: EggikuJellyfin by lazy { Injekt.get() }

    /** This phone's key; private, so it never goes into backups */
    fun key() = store.getString(Preference.privateKey("eggiku_mc_key"), "")

    /** Whether the signed-in Eggflix account is the server's admin (last time we checked) */
    fun admin() = store.getBoolean(Preference.appStateKey("eggiku_mc_admin"), false)

    val isPaired: Boolean get() = key().get().isNotBlank()

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    private val client: OkHttpClient by lazy {
        Injekt.get<NetworkHelper>().client.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val base: String get() = jellyfin.baseUrl + "/mc"

    private suspend fun request(build: Request.Builder.() -> Unit): okhttp3.Response = withContext(Dispatchers.IO) {
        if (jellyfin.baseUrl.isBlank()) throw IOException("No Eggflix server set")
        client.newCall(Request.Builder().apply(build).build()).execute()
    }

    private suspend fun authed(path: String): ByteArray {
        val key = key().get().ifBlank { throw NotPairedException() }
        request {
            url(base + path)
            header("Authorization", "Bearer $key")
        }.use { response ->
            if (response.code == 401) {
                // Removed on the PC: forget the key so the app offers pairing again
                key().delete()
                throw NotPairedException()
            }
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            return response.body.bytes()
        }
    }

    /** Checks with Jellyfin whether this account is the admin, and remembers the answer */
    suspend fun refreshAdmin(): Boolean {
        val isAdmin = runCatching { jellyfin.isAdmin() }.getOrElse { return admin().get() }
        admin().set(isAdmin)
        return isAdmin
    }

    // ---- pairing

    @Serializable
    data class Pairing(val id: String, val code: String, val expires: Int = 300)

    @Serializable
    private data class PairState(val state: String, val key: String? = null, val error: String? = null)

    private fun deviceName(context: Context): String =
        runCatching { Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(Build.MANUFACTURER?.replaceFirstChar(Char::uppercase), Build.MODEL).joinToString(" ")

    /** Asks the PC to show an Allow prompt; returns the code both screens show */
    suspend fun startPairing(context: Context): Pairing {
        val body = buildJsonObject { put("device", deviceName(context)) }.toString()
        request {
            url("$base/pair/start")
            header("X-Jellyfin-Token", jellyfin.token)
            post(body.toRequestBody("application/json".toMediaType()))
        }.use { response ->
            val text = response.body.string()
            if (response.code == 404) throw IOException("Mission Control isn't reachable at this server address")
            if (!response.isSuccessful) {
                val message = runCatching { json.decodeFromString<PairState>(text).error }.getOrNull()
                throw IOException(message ?: "HTTP ${response.code}")
            }
            return json.decodeFromString(text)
        }
    }

    /** "waiting", "allowed", "denied" or "expired". On "allowed" the key is saved here. */
    suspend fun pairingState(context: Context, id: String): String {
        request { url("$base/pair/status?id=$id") }.use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val state = json.decodeFromString<PairState>(response.body.string())
            if (state.state == "allowed" && !state.key.isNullOrBlank()) {
                key().set(state.key)
                setup(context)
                syncNow(context)
            }
            return state.state
        }
    }

    fun unpair(context: Context) {
        key().delete()
        setup(context)
        EggikuMissionControlWidgetData.dir(context).deleteRecursively()
        EggikuMissionControlWidget.refreshAsync(context)
    }

    // ---- reading

    @Serializable
    data class Summary(
        val now: Double = 0.0,
        val health: List<Health> = emptyList(),
        val queue: Queue = Queue(),
        val downloading: Downloading = Downloading(),
        val pc: Pc = Pc(),
        val drives: List<Drive> = emptyList(),
        val fresh: List<Fresh> = emptyList(),
    )

    @Serializable
    data class Health(val name: String, val ok: Boolean)

    @Serializable
    data class Queue(val total: Int = 0, val waiting: Int = 0, val paused: Int = 0, val stalled: Int = 0)

    @Serializable
    data class Downloading(
        val count: Int = 0,
        val fetching: Int = 0,
        val speed: Long = 0,
        val items: List<Download> = emptyList(),
    )

    @Serializable
    data class Download(
        val title: String? = null,
        val progress: Double = 0.0,
        val speed: Long = 0,
        val eta: Long? = null,
        val seeds: Int? = null,
    )

    @Serializable
    data class Pc(val cpu: Int? = null, val gpu: Int? = null, val disk: DiskBusy? = null)

    @Serializable
    data class DiskBusy(val drive: String, val busy: Int)

    @Serializable
    data class Drive(
        val drive: String,
        val label: String = "",
        val total: Double = 0.0,
        val free: Double = 0.0,
        val busy: Int? = null,
    )

    @Serializable
    data class Fresh(
        val id: String,
        val title: String? = null,
        val kind: String? = null,
        val sub: String? = null,
        val count: Int = 1,
        @SerialName("age") val ageSeconds: Long? = null,
    )

    suspend fun summaryRaw(): String = authed("/summary").decodeToString()

    fun parse(raw: String): Summary = json.decodeFromString(raw)

    suspend fun summary(): Summary = parse(summaryRaw())

    /** A poster from the server, 240 or 480 pixels tall */
    suspend fun poster(id: String, tall: Boolean = false): ByteArray =
        authed("/img?id=$id&h=${if (tall) 480 else 240}")

    // ---- the home screen widget

    /** Fetches a fresh summary and the posters it needs, then redraws the widget */
    suspend fun syncWidget(context: Context) {
        if (!isPaired) return
        val raw = summaryRaw()
        val summary = parse(raw)
        val dir = EggikuMissionControlWidgetData.dir(context).apply { mkdirs() }
        val wanted = summary.fresh.take(EggikuMissionControlWidgetData.MAX_POSTERS).map { it.id }
        wanted.forEach { id ->
            val file = EggikuMissionControlWidgetData.posterFile(context, id)
            if (!file.exists()) {
                runCatching { poster(id) }.getOrNull()?.let { bytes ->
                    val tmp = File(dir, "$id.tmp")
                    tmp.writeBytes(bytes)
                    tmp.renameTo(file)
                }
            }
        }
        dir.listFiles()?.filter { it.name.endsWith(".jpg") && it.nameWithoutExtension !in wanted }?.forEach(File::delete)
        val tmp = File(dir, "summary.tmp")
        tmp.writeText(raw)
        tmp.renameTo(EggikuMissionControlWidgetData.summaryFile(context))
        EggikuMissionControlWidget.refresh(context)
    }

    private const val TAG = "EggikuMissionControl"
    private const val TAG_NOW = "EggikuMissionControlNow"

    /** Keeps the widget fresh every 30 minutes while this phone is paired */
    fun setup(context: Context) {
        val wm = context.workManager
        if (!isPaired) {
            wm.cancelUniqueWork(TAG)
            return
        }
        val request = PeriodicWorkRequestBuilder<Worker>(30, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag(TAG)
            .build()
        wm.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** The widget's refresh button */
    fun syncNow(context: Context) {
        if (!isPaired) return
        val request = OneTimeWorkRequestBuilder<Worker>()
            .setInputData(androidx.work.workDataOf(KEY_BY_HAND to true))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        context.workManager.enqueueUniqueWork(TAG_NOW, ExistingWorkPolicy.REPLACE, request)
    }

    private const val KEY_BY_HAND = "by_hand"

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val byHand = inputData.getBoolean(KEY_BY_HAND, false)
            if (!byHand) {
                // Background refreshes take a break for Super battery saver, battery saver and a warm phone
                val power = applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
                if (EggikuSuperSaver.isOn() || power.isPowerSaveMode) return Result.success()
                if (EggikuCoolEgg.current(applicationContext) != EggikuCoolEgg.Heat.COOL) return Result.success()
                if (!EggikuMissionControlWidget.isPlaced(applicationContext)) return Result.success()
            }
            return try {
                syncWidget(applicationContext)
                Result.success()
            } catch (e: NotPairedException) {
                setup(applicationContext)
                EggikuMissionControlWidget.refresh(applicationContext)
                Result.success()
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "Mission Control widget refresh failed" }
                Result.success()
            }
        }
    }
}
// KMK <--
