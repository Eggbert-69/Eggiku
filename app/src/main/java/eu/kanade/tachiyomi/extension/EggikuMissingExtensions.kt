package eu.kanade.tachiyomi.extension

// KMK -->
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Eggiku: finds the extensions your library needs but aren't installed (for example right after
 * restoring a backup on a new phone) and installs them from your extension repos.
 */
object EggikuMissingExtensions {

    val active = MutableStateFlow(0)
    val summary = MutableStateFlow<String?>(null)

    fun <T> monitor(steps: Flow<T>): Flow<T> = flow {
        active.update { it + 1 }
        try {
            emitAll(steps)
        } finally {
            active.update { it - 1 }
        }
    }

    fun enqueue(context: Context) {
        summary.value = null
        context.workManager.enqueueUniqueWork(
            "missing-extensions",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<EggikuExtensionInstallWorker>().build(),
        )
    }

    data class Report(
        /** Extensions in your repos that provide a missing source */
        val installable: List<Extension.Available>,
        /** Sources your library uses that no repo provides */
        val notFound: Int,
    )

    suspend fun find(): Report {
        val sourceManager = Injekt.get<SourceManager>()
        val extensionManager = Injekt.get<ExtensionManager>()

        val missingIds = Injekt.get<GetFavorites>().await()
            .map { it.source }
            .distinct()
            .filter { id -> sourceManager.get(id) == null && id > 0 }
            .toSet()
        if (missingIds.isEmpty()) return Report(emptyList(), 0)

        try {
            extensionManager.findAvailableExtensions()
        } catch (_: Exception) {
            // Offline: use what's cached
        }
        val available = extensionManager.availableExtensionsNow()
        val installable = available.filter { ext -> ext.sources.any { it.id in missingIds } }
        val covered = installable.flatMap { ext -> ext.sources.map { it.id } }.toSet()
        return Report(installable, missingIds.count { it !in covered })
    }

    /** Installs one after another inside Eggiku, so there's no system prompt for each. Returns how many finished. */
    suspend fun installAll(context: Context, extensions: List<Extension.Available>, progress: suspend (Int, String) -> Unit = { _, _ -> }): Int {
        var installed = 0
        extensions.forEachIndexed { index, ext ->
            currentCoroutineContext().ensureActive()
            progress(index, ext.name)
            if (EggikuExtensionRestore.install(context, ext)) installed++
        }
        if (installed > 0) EggikuExtensionRestore.usePrivateInstaller()
        return installed
    }
}

class EggikuExtensionInstallWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private var done = 0
    private var total = 0

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = applicationContext.notificationBuilder(Notifications.CHANNEL_LIBRARY_PROGRESS) {
            setSmallIcon(R.drawable.ic_komikku)
            setContentTitle(applicationContext.stringResource(KMR.strings.install_missing_extensions))
            setProgress(total, done, total == 0)
            setOnlyAlertOnce(true)
            setOngoing(true)
        }.build()
        return ForegroundInfo(id.hashCode(), notification, if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0)
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val context = applicationContext
        try {
            setForegroundSafely()
            val report = EggikuMissingExtensions.find()
            total = report.installable.size
            val installed = EggikuMissingExtensions.installAll(context, report.installable) { index, name ->
                done = index
                setProgress(workDataOf("done" to done, "total" to total, "name" to name.take(150)))
                try {
                    setForeground(getForegroundInfo())
                } catch (_: IllegalStateException) {
                    // WorkManager may restrict foreground updates while the app is backgrounded.
                }
            }
            EggikuMissingExtensions.summary.value = when {
                total > 0 -> context.stringResource(KMR.strings.missing_extensions_done, installed, total, report.notFound)
                report.notFound > 0 -> context.stringResource(KMR.strings.missing_extensions_none_in_repos, report.notFound)
                else -> context.stringResource(KMR.strings.missing_extensions_none)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            EggikuMissingExtensions.summary.value = context.stringResource(KMR.strings.hub_install_failed)
            Result.failure()
        }
    }
}
// KMK <--
