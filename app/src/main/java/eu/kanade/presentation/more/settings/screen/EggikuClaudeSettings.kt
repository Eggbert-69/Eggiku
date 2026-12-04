package eu.kanade.presentation.more.settings.screen

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.data.backup.EggikuCloudBackup
import eu.kanade.tachiyomi.data.claude.EggikuClaudeSnapshot
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->

/** Settings → Backup and sync → Share with Claude: a readable snapshot in Google Drive */
@Composable
internal fun eggikuClaudeGroup(): Preference.PreferenceGroup {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriRaw by remember { EggikuClaudeSnapshot.fileUri() }.collectPrefAsState()
    val last by remember { EggikuClaudeSnapshot.lastWritten() }.collectPrefAsState()
    val error by remember { EggikuClaudeSnapshot.lastError() }.collectPrefAsState()

    fun writeNow() {
        scope.launchIO {
            val ok = EggikuClaudeSnapshot.write(context)
            withUIContext {
                context.toast(if (ok) KMR.strings.claude_written else KMR.strings.claude_failed_toast)
            }
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: Exception) {
            // Some providers grant access without persistable permissions
        }
        EggikuClaudeSnapshot.fileUri().set(uri.toString())
        writeNow()
    }

    val parsed = uriRaw.takeIf { it.isNotBlank() }?.toUri()
    val where = parsed?.let { EggikuCloudBackup.providerName(it) } ?: stringResource(KMR.strings.cloud_backup_cloud)
    val status = when {
        parsed == null -> stringResource(KMR.strings.claude_off)
        error.isNotBlank() -> stringResource(KMR.strings.claude_failed, error)
        last > 0 -> stringResource(KMR.strings.claude_last, where, relativeTimeSpanString(last))
        else -> stringResource(KMR.strings.claude_waiting)
    }

    val items = buildList {
        add(Preference.PreferenceItem.InfoPreference(stringResource(KMR.strings.claude_info)))
        add(
            Preference.PreferenceItem.TextPreference(
                title = stringResource(if (parsed == null) KMR.strings.claude_pick else KMR.strings.claude_change),
                subtitle = status,
                onClick = { pick.launch(EggikuClaudeSnapshot.FILE_NAME) },
            ),
        )
        if (parsed != null) {
            add(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(KMR.strings.claude_update_now),
                    subtitle = stringResource(KMR.strings.claude_update_now_summary),
                    onClick = { writeNow() },
                ),
            )
            add(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(KMR.strings.claude_stop),
                    onClick = {
                        try {
                            context.contentResolver.releasePersistableUriPermission(
                                parsed,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                            )
                        } catch (_: Exception) {
                            // Already released
                        }
                        EggikuClaudeSnapshot.fileUri().set("")
                        EggikuClaudeSnapshot.lastError().set("")
                    },
                ),
            )
        }
    }
    return Preference.PreferenceGroup(
        title = stringResource(KMR.strings.claude_title),
        preferenceItems = items.toImmutableList(),
    )
}
// KMK <--
