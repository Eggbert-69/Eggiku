package mihon.feature.migration.list.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import eu.kanade.presentation.components.EggikuEggLoader
import eu.kanade.presentation.components.EggikuLoaderJob
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MigrationProgressDialog(
    progress: Float,
    exitMigration: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = {
            TextButton(onClick = exitMigration) {
                Text(text = stringResource(MR.strings.migrationListScreen_progressDialog_cancelLabel))
            }
        },
        text = {
            // KMK -->
            // The shared egg loader, wearing the migrate arrows
            val progressAnimated by animateFloatAsState(
                targetValue = if (progress.isNaN()) 0f else progress,
                animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                label = "migration_progress",
            )
            EggikuEggLoader(
                job = EggikuLoaderJob.MIGRATE,
                title = stringResource(KMR.strings.loader_migrating),
                progress = if (progress.isNaN()) null else progressAnimated,
                modifier = Modifier.fillMaxWidth(),
            )
            // KMK <--
        },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    )
}
