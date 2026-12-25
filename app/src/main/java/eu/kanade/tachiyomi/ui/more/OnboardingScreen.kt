package eu.kanade.tachiyomi.ui.more

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.more.onboarding.OnboardingScreen
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.SettingsDataScreen
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.theme.EggikuGuiApply
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.extension.EggikuExtensionRestore
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class OnboardingScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        val basePreferences = remember { Injekt.get<BasePreferences>() }
        val shownOnboardingFlow by basePreferences.shownOnboardingFlow().collectAsState()

        // KMK -->
        val context = LocalContext.current
        val activity = context as? Activity
        // KMK <--
        val finishOnboarding: () -> Unit = {
            // KMK -->
            // A new phone starts with the installer that never asks
            if (!shownOnboardingFlow && !basePreferences.extensionInstaller().isSet()) {
                EggikuExtensionRestore.usePrivateInstaller()
            }
            // KMK <--
            basePreferences.shownOnboardingFlow().set(true)
            navigator.pop()
        }

        val restoreSettingKey = stringResource(SettingsDataScreen.restorePreferenceKeyString)

        // KMK -->
        val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            // Hold on to the file so backups can keep going to it after the restore
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: Exception) {
                // Read-only or no persistable access: the restore still works
            }
            finishOnboarding()
            navigator.push(RestoreBackupScreen(uri.toString(), adoptCloudFile = true))
        }
        // KMK <--

        BackHandler(enabled = !shownOnboardingFlow) {
            // Prevent exiting if onboarding hasn't been completed
        }

        OnboardingScreen(
            // KMK -->
            onComplete = {
                finishOnboarding()
                // The GUI picked during onboarding shows now
                EggikuGuiApply.restart(activity)
            },
            // KMK <--
            onRestoreBackup = {
                // KMK -->
                // Eggiku: open the file picker straight away; Google Drive shows up there,
                // so a new phone can be restored from the Drive copy in one step
                try {
                    pickBackup.launch(arrayOf("*/*"))
                } catch (_: Exception) {
                    finishOnboarding()
                    SearchableSettings.highlightKey = restoreSettingKey
                    navigator.push(SettingsScreen(SettingsScreen.Destination.DataAndStorage))
                }
                // KMK <--
            },
        )
    }
}
