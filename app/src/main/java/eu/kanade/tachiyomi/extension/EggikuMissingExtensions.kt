package eu.kanade.tachiyomi.extension

import android.content.Context
import eu.kanade.tachiyomi.extension.model.Extension
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/**
 * Eggiku: finds the extensions your library needs but aren't installed (for example right after
 * restoring a backup on a new phone) and installs them from your extension repos.
 */
object EggikuMissingExtensions {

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
    suspend fun installAll(context: Context, extensions: List<Extension.Available>): Int {
        val installed = extensions.count { EggikuExtensionRestore.install(context, it) }
        if (installed > 0) EggikuExtensionRestore.usePrivateInstaller()
        return installed
    }
}
// KMK <--
