package eu.kanade.tachiyomi.data.watch

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import eu.kanade.tachiyomi.data.download.EggikuCoolEgg
import eu.kanade.tachiyomi.util.system.EggikuSuperSaver
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import logcat.LogPriority
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

// KMK -->

/**
 * EggFlix smart downloads: on Wi-Fi while charging and resting (usually overnight), save the next
 * few episodes of the shows being watched, and clear the ones it saved once they've been watched
 * (or a month later, if the show was dropped).
 * Videos you downloaded yourself are never touched.
 */
object EggikuWatchSmartDownloads {

    private const val TAG = "EggikuWatchSmartDownloads"
    private const val RECENT_DAYS = 30L
    private const val MAX_SHOWS = 5

    private val preferences: EggikuWatchPreferences by lazy { Injekt.get() }
    private val jellyfin: EggikuJellyfin by lazy { Injekt.get() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncing = Mutex()

    private fun isOn() = preferences.smartDownloads().get() && preferences.pretendPlus().get() && jellyfin.isSignedIn

    fun setup(context: Context) {
        syncFinishedLater()
        val wm = context.workManager
        if (!preferences.smartDownloads().get()) {
            wm.cancelUniqueWork(TAG)
            return
        }
        val request = PeriodicWorkRequestBuilder<Worker>(6, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresCharging(true)
                    .setRequiresDeviceIdle(true)
                    .build(),
            )
            .addTag(TAG)
            .build()
        wm.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    // ---- videos finished without a connection

    /** Remembers that a downloaded video was watched to the end, in case the server couldn't be told */
    fun noteFinished(id: String) {
        preferences.finishedOffline().getAndSet { it + id }
        syncFinishedLater()
    }

    private fun syncFinishedLater() {
        if (preferences.finishedOffline().get().isEmpty()) return
        scope.launch { syncFinished() }
    }

    private suspend fun syncFinished() = syncing.withLock {
        if (!jellyfin.isSignedIn) return@withLock
        preferences.finishedOffline().get().forEach { id ->
            try {
                if (jellyfin.item(id).userData?.played != true) jellyfin.setPlayed(id, true)
                preferences.finishedOffline().getAndSet { it - id }
            } catch (e: CancellationException) {
                throw e
            } catch (e: EggikuJellyfin.JellyfinException) {
                // Gone from the server: nothing left to tell it
                if (e.code == 404) preferences.finishedOffline().getAndSet { it - id }
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e) { "EggFlix couldn't mark a finished video as watched yet" }
            }
        }
    }

    // ---- the nightly run

    suspend fun run(context: Context) {
        if (!isOn()) return
        // Already warm (charging does that): try again next time instead of adding to it
        if (EggikuCoolEgg.current(context) != EggikuCoolEgg.Heat.COOL) return
        syncFinished()

        val now = System.currentTimeMillis()
        var stored = EggikuWatchDownloads.stored(context)
        // Forget the ones that failed or were deleted
        var ours = read().filter { it.id in stored.all }

        // 1) Clear what this downloaded, once watched
        val clearing = preferences.smartDownloadsClear().get()
        val playing = EggikuWatchPlayer.now.value?.item?.id
        if (clearing) {
            val watched = ours.filter { entry ->
                entry.id != playing && attempt { jellyfin.item(entry.id).userData?.played } == true
            }
            watched.forEach { EggikuWatchDownloads.clear(context, it.id) }
            ours = ours - watched.toSet()
        }
        save(ours)

        // 2) Find the next episodes. A failure here ends the run, so nothing is cleared by mistake
        val ahead = preferences.smartDownloadsAhead().get().coerceIn(1, 10)
        val shows = jellyfin.watchingNow(Instant.now().minus(RECENT_DAYS, ChronoUnit.DAYS))
            .take(MAX_SHOWS)
            .map { jellyfin.upcoming(it, ahead) }
        val wanted = shows.flatten().map { it.id }.toSet()
        val stale = ours.filter { clearing && it.id != playing && EggikuWatchSmartPlan.isStale(it, wanted, now) }
        stale.forEach { EggikuWatchDownloads.clear(context, it.id) }
        ours = ours - stale.toSet()
        save(ours)

        // 3) Download the ones that are missing and fit
        stored = EggikuWatchDownloads.stored(context)
        val budget = EggikuWatchSmartPlan.budget(
            limit = preferences.smartDownloadsLimitGb().get() * EggikuWatchSmartPlan.GB,
            used = ours.sumOf { it.bytes },
            free = stored.freeBytes,
            stillComing = ours.filter { it.id in stored.downloading }.sumOf { it.bytes },
        )
        EggikuWatchSmartPlan.choose(shows, stored.all, preferences.smartDownloadsSkipped().get(), budget).forEach { pick ->
            // Saved one at a time: if this is cut short, everything it started is still known as its own
            ours = ours + EggikuWatchSmartPlan.Entry(pick.item.id, pick.bytes, now)
            save(ours)
            EggikuWatchDownloads.startSmart(context, pick.item)
        }
    }

    /** Whether [id] was saved by this instead of by hand */
    fun isOurs(id: String): Boolean = read().any { it.id == id }

    /** Deleting or cancelling one by hand means it isn't wanted, so it isn't fetched again */
    fun onRemovedByHand(id: String) {
        if (!isOurs(id)) return
        preferences.smartDownloadsSkipped().getAndSet { it + id }
        preferences.smartDownloaded().getAndSet { all -> all.filterNot { it.startsWith("$id:") }.toSet() }
    }

    private fun read() = preferences.smartDownloaded().get().mapNotNull(EggikuWatchSmartPlan.Entry::parse)

    private fun save(entries: List<EggikuWatchSmartPlan.Entry>) =
        preferences.smartDownloaded().set(entries.map { it.toString() }.toSet())

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    class Worker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            // Super battery saver: skip this run
            if (EggikuSuperSaver.isOn()) return Result.success()
            return try {
                run(applicationContext)
                Result.success()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "EggFlix smart downloads failed" }
                Result.success()
            }
        }
    }
}
// KMK <--
