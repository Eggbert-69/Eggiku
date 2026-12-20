package eu.kanade.tachiyomi.data.backup

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.hippo.unifile.UniFile
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.storage.service.StorageManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

// KMK -->

/**
 * Eggiku: keeps a copy of the newest backup in a file the user picked once,
 * usually in Google Drive. Cloud apps keep older versions of the file themselves.
 */
object EggikuCloudBackup {

    private val backupPreferences: BackupPreferences by lazy { Injekt.get() }

    fun targetUri(): Uri? = backupPreferences.cloudCopyUri().get().takeIf { it.isNotBlank() }?.toUri()

    /** Copies [source] over the chosen cloud file. Never throws: failures are recorded for the settings screen. */
    fun copy(context: Context, source: UniFile) {
        val target = targetUri() ?: return
        try {
            val input = source.openInputStream()
            input.use {
                val output = try {
                    context.contentResolver.openOutputStream(target, "wt")
                } catch (_: Exception) {
                    // Some providers don't support truncate mode
                    context.contentResolver.openOutputStream(target, "w")
                } ?: throw IllegalStateException("Couldn't open the cloud backup file")
                output.use { input.copyTo(it) }
            }
            backupPreferences.cloudCopyLastTime().set(System.currentTimeMillis())
            backupPreferences.cloudCopyLastError().set("")
            copyAppIfNeeded(context)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Eggiku: couldn't copy backup to cloud" }
            val reason = EggikuBackupHealth.reasonFor(context, e)
            backupPreferences.cloudCopyLastError().set(reason)
            try {
                BackupNotifier(context).showCloudCopyError(reason)
            } catch (_: Exception) {
                // Notifications may be off
            }
        }
    }

    /**
     * Keeps the installed Eggiku app file in the cloud too (when the user picked a file for it), so a
     * new phone can install Eggiku straight from Drive. Only copies after Eggiku was updated.
     * Returns false when the copy failed.
     */
    fun copyAppIfNeeded(context: Context, force: Boolean = false): Boolean {
        val target = backupPreferences.cloudApkUri().get().takeIf { it.isNotBlank() }?.toUri() ?: return true
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val version = "${info.versionName}:${info.lastUpdateTime}"
            if (!force && version == backupPreferences.cloudApkVersion().get()) return true
            val appInfo = context.applicationInfo
            // Split installs (e.g. from Android Studio) can't be installed from a single file
            if (!appInfo.splitSourceDirs.isNullOrEmpty()) return false
            val output = try {
                context.contentResolver.openOutputStream(target, "wt")
            } catch (_: Exception) {
                context.contentResolver.openOutputStream(target, "w")
            } ?: return false
            output.use { out -> File(appInfo.sourceDir).inputStream().use { it.copyTo(out) } }
            backupPreferences.cloudApkVersion().set(version)
            true
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Eggiku: couldn't copy the app to the cloud" }
            false
        }
    }

    /** The Eggiku version last copied to the cloud, like "1.2.3" */
    fun copiedAppVersion(): String? =
        backupPreferences.cloudApkVersion().get().substringBefore(':').takeIf { it.isNotBlank() }

    /** Copies the newest automatic backup, e.g. right after the user picks a cloud file. */
    fun copyLatest(context: Context): Boolean {
        val latest = Injekt.get<StorageManager>().getAutomaticBackupsDirectory()
            ?.listFiles()
            ?.filter { it.name?.endsWith(".tachibk") == true }
            ?.maxByOrNull { it.lastModified() }
            ?: return false
        copy(context, latest)
        return backupPreferences.cloudCopyLastError().get().isEmpty()
    }

    /**
     * Sends the newest backup straight to the Google Drive app ("Save to Drive"), for phones
     * where Drive doesn't show up in Android's save screen. Falls back to the share sheet.
     */
    fun sendLatestToDrive(context: Context): Boolean {
        val latest = Injekt.get<StorageManager>().getAutomaticBackupsDirectory()
            ?.listFiles()
            ?.filter { it.name?.endsWith(".tachibk") == true }
            ?.maxByOrNull { it.lastModified() }
            ?: return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, latest.uri)
            putExtra(Intent.EXTRA_TITLE, latest.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(Intent(send).setPackage(DRIVE_PACKAGE))
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        return true
    }

    /**
     * After restoring from a backup in Google Drive (or another cloud app) on a new phone, keep
     * copying new backups to that same file. Does nothing when a cloud file is already set, the
     * file isn't in a cloud app, or the app won't let Eggiku write to it.
     */
    fun adoptRestoredFile(context: Context, uri: Uri): Boolean {
        if (targetUri() != null || providerName(uri) == null) return false
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: Exception) {
            return false
        }
        backupPreferences.cloudCopyUri().set(uri.toString())
        backupPreferences.cloudCopyLastError().set("")
        return true
    }

    private const val DRIVE_PACKAGE = "com.google.android.apps.docs"

    /** "Google Drive", "Dropbox"... from the document provider, or null when unknown. */
    fun providerName(uri: Uri): String? {
        val authority = uri.authority.orEmpty()
        return when {
            "com.google.android.apps.docs" in authority -> "Google Drive"
            "dropbox" in authority -> "Dropbox"
            "skydrive" in authority || "onedrive" in authority -> "OneDrive"
            "nextcloud" in authority -> "Nextcloud"
            "com.android.externalstorage" in authority -> null
            else -> null
        }
    }

    fun displayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Turns a storage access URI into something like "Internal storage/Komikku/autobackup". */
    fun readablePath(uri: Uri?): String? {
        if (uri == null) return null
        if (uri.scheme == "file") return uri.path
        val documentId = try {
            DocumentsContract.getDocumentId(uri)
        } catch (_: Exception) {
            try {
                DocumentsContract.getTreeDocumentId(uri)
            } catch (_: Exception) {
                return uri.toString()
            }
        }
        val volume = documentId.substringBefore(':', "")
        val path = documentId.substringAfter(':')
        val volumeName = when {
            volume.equals("primary", ignoreCase = true) -> "Internal storage"
            volume.isEmpty() -> return documentId
            else -> "SD card ($volume)"
        }
        return if (path.isBlank()) volumeName else "$volumeName/$path"
    }
}
// KMK <--
