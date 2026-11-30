package mihon.feature.tutorial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

// KMK -->
/** Eggiku: More → Tutorial. Take the whole tour, or replay just one part of it. */
class EggikuTutorialScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val done by remember { EggikuTutorial.donePref() }.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.tutorial_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            LazyColumn(
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(KMR.strings.tutorial_tour_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(KMR.strings.tutorial_tour_body),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Button(onClick = { EggikuTutorial.startTour() }) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(stringResource(KMR.strings.tutorial_tour_start), modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = stringResource(KMR.strings.tutorial_parts),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 28.dp, top = 12.dp, bottom = 2.dp),
                    )
                }
                items(EggikuTutorialSections.all, key = { it.id }) { section ->
                    Surface(
                        onClick = { EggikuTutorial.start(section) },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(section.title), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = stringResource(
                                        KMR.strings.tutorial_part_summary,
                                        stringResource(section.summary),
                                        section.steps.size,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = if (section.id in done) Icons.Outlined.CheckCircle else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Asked once, after the intro and patch notes: want the tour? */
@Composable
fun EggikuTutorialOffer(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = {
            EggikuTutorial.offeredPref().set(true)
            onDismiss()
        },
        title = { Text(stringResource(KMR.strings.tutorial_offer_title)) },
        text = { Text(stringResource(KMR.strings.tutorial_offer_body)) },
        confirmButton = {
            Button(
                onClick = {
                    EggikuTutorial.startTour()
                    onDismiss()
                },
            ) { Text(stringResource(KMR.strings.tutorial_tour_start)) }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    EggikuTutorial.offeredPref().set(true)
                    onDismiss()
                },
            ) { Text(stringResource(KMR.strings.tutorial_offer_later)) }
        },
    )
}
// KMK <--
