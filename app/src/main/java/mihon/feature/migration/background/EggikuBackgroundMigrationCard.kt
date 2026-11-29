package mihon.feature.migration.background

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/**
 * Eggiku: live background migration status pinned to the top of a screen (the errors screen), so
 * coming back to it shows how the run is going without digging through notifications.
 * Stays up after the run finishes, with the results, until you close it.
 */
@Composable
fun EggikuBackgroundMigrationCard(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val report by EggikuBackgroundMigration.report.collectAsState()
    val visible = report.startedAt > 0L && (report.running || !report.cardDismissed)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        Card(
            onClick = onOpen,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = when {
                            report.running && report.paused -> stringResource(KMR.strings.eggiku_bg_migration_paused)
                            report.running ->
                                stringResource(KMR.strings.eggiku_bg_migration_progress, report.done, report.total)
                            report.cancelled -> stringResource(KMR.strings.eggiku_bg_migration_stopped)
                            else -> stringResource(KMR.strings.eggiku_bg_migration_done)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (!report.running) {
                        IconButton(onClick = { EggikuBackgroundMigration.dismissCard() }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(KMR.strings.eggiku_bg_migration_close),
                            )
                        }
                    }
                }
                if (report.running) {
                    LinearProgressIndicator(
                        progress = { if (report.total == 0) 0f else report.done.toFloat() / report.total },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, end = 8.dp),
                    )
                    if (report.current.isNotBlank()) {
                        Text(
                            text = report.current,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp, end = 8.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        KMR.strings.eggiku_bg_migration_summary,
                        report.moved.size,
                        report.held.size,
                        report.notFound.size + report.failed.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 4.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (report.running) {
                        TextButton(onClick = { EggikuBackgroundMigration.cancel(context) }) {
                            Text(stringResource(KMR.strings.eggiku_bg_migration_stop))
                        }
                    }
                    TextButton(onClick = onOpen) {
                        Text(
                            if (report.held.isNotEmpty()) {
                                stringResource(KMR.strings.eggiku_bg_migration_review, report.held.size)
                            } else {
                                stringResource(KMR.strings.eggiku_bg_migration_details)
                            },
                        )
                    }
                }
            }
        }
    }
}
// KMK <--
