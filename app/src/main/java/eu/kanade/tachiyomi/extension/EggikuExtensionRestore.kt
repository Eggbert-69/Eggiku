package eu.kanade.tachiyomi.extension

import android.content.Context
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.util.ExtensionLoader
import eu.kanade.tachiyomi.network.NetworkHelper
import exh.log.xLogE
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.Request
import tachiyomi.core.common.util.lang.withIOContext
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

// KMK -->
/**
 * Eggiku: puts a backup's extensions back after a restore. They're installed inside Eggiku
 * (the Private installer), so Android doesn't ask for a tap on each one.
 */
object EggikuExtensionRestore {

    data class Result(
        val installed: List<String>,
        val failed: List<String>,
        /** True when the repos couldn't be reached, so nothing could be looked up */
        val reposUnreachable: Boolean = false,
    )

    private val SOURCE_PREF_KEY = Regex("""^source_(-?\d+)$""")

    /** Source ids from a source-preferences key like "source_12345", or null */
    fun sourceIdFromPreferenceKey(key: String): Long? =
        SOURCE_PREF_KEY.find(key)?.groupValues?.get(1)?.toLongOrNull()

    /**
     * Installs every extension in [wantedPackages], plus any extension that provides one of
     * [sourceIds] (older backups only know source ids). Extensions already on the phone are skipped.
     */
    suspend fun reinstall(
        context: Context,
        wantedPackages: Set<String>,
        sourceIds: Set<Long>,
        onProgress: suspend (name: String, done: Int, total: Int) -> Unit,
    ): Result = withIOContext {
        val manager = Injekt.get<ExtensionManager>()
        manager.findAvailableExtensions()
        val available = manager.availableExtensionsNow()
        if (available.isEmpty()) return@withIOContext Result(emptyList(), emptyList(), reposUnreachable = true)

        val installedPackages = manager.installedExtensionsNow().map { it.pkgName }.toSet()
        val targets = available
            .filter { it.pkgName !in installedPackages }
            .filter { ext -> ext.pkgName in wantedPackages || ext.sources.any { it.id in sourceIds } }
            .sortedBy { it.name.lowercase() }
        if (targets.isEmpty()) return@withIOContext Result(emptyList(), emptyList())

        val installed = mutableListOf<String>()
        val failed = mutableListOf<String>()
        targets.forEachIndexed { index, ext ->
            currentCoroutineContext().ensureActive()
            onProgress(ext.name, index, targets.size)
            if (installBlocking(context, ext)) installed += ext.name else failed += ext.name
        }

        if (installed.isNotEmpty()) usePrivateInstaller()
        Result(installed, failed)
    }

    /** Keeps installs and updates tap-free from now on too (extension auto-update needs this) */
    fun usePrivateInstaller() {
        Injekt.get<BasePreferences>().extensionInstaller().set(BasePreferences.ExtensionInstaller.PRIVATE)
    }

    /** Downloads [ext] and installs it inside Eggiku, with no system prompt */
    suspend fun install(context: Context, ext: Extension.Available): Boolean = withIOContext {
        installBlocking(context, ext)
    }

    private fun installBlocking(context: Context, ext: Extension.Available): Boolean {
        val file = File(context.cacheDir, "eggiku_restore_${ext.pkgName}.apk")
        return try {
            val request = Request.Builder().url(ext.apkUrl).build()
            Injekt.get<NetworkHelper>().client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return false
                file.outputStream().use { out -> response.body.byteStream().use { it.copyTo(out) } }
            }
            ExtensionLoader.installPrivateExtensionFile(context, file)
        } catch (e: Exception) {
            xLogE("Couldn't reinstall ${ext.name} from backup", e)
            false
        } finally {
            file.delete()
        }
    }
}
// KMK <--
