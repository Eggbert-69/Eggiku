package eu.kanade.presentation.watch

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.watch.EggikuWatchDownloads
import eu.kanade.tachiyomi.data.watch.EggikuWatchPlayer
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import eu.kanade.tachiyomi.data.watch.JfItem
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** Everything saved to this phone; plays without a connection */
class EggikuWatchDownloadsScreen : Screen() {

    // KMK -->
    // Opened from EggFlix, so it keeps EggFlix's look
    @Composable
    override fun Content() {
        EggflixTheme { Body() }
    }

    @Composable
    private fun Body() {
        // KMK <--
        val navigator = LocalNavigator.currentOrThrow
        val items = rememberWatchDownloads()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(title = stringResource(KMR.strings.watch_downloads), navigateUp = navigator::pop, scrollBehavior = scrollBehavior)
            },
        ) { padding ->
            val downloads = items ?: return@Scaffold
            if (downloads.isEmpty()) {
                Box(
                    Modifier
                        .padding(padding)
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(KMR.strings.watch_downloads_empty),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return@Scaffold
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(118.dp),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
            ) {
                items(downloads, key = { it.id }) { item ->
                    WatchDownloadCard(item)
                }
            }
        }
    }
}

/** What's saved or on its way to this phone, newest first. Null until it's been read. */
@Composable
internal fun rememberWatchDownloads(finishedOnly: Boolean = false): List<JfItem>? {
    val context = LocalContext.current
    val items by produceState<List<JfItem>?>(null, context) {
        EggikuWatchDownloads.states
            .map { states -> states.filterValues { !finishedOnly || it == EggikuWatchDownloads.State.Done }.keys }
            .distinctUntilChanged()
            .collect { ids ->
                val saved = EggikuWatchDownloads.list(context)
                value = if (finishedOnly) saved.filter { it.id in ids } else saved
            }
    }
    LaunchedEffect(Unit) { EggikuWatchDownloads.refresh(context) }
    return items
}

@Composable
internal fun WatchDownloadCard(item: JfItem) {
    val context = LocalContext.current
    Box(Modifier.padding(6.dp)) {
        WatchPosterCard(item = item, width = null, onClick = { EggikuWatchPlayer.play(context, item) })
        WatchDownloadButton(
            item,
            Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f), CircleShape),
        )
    }
}

/** Download / progress / downloaded button for a movie or episode */
@Composable
fun WatchDownloadButton(item: JfItem, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by remember(item.id) {
        EggikuWatchDownloads.states.map { it[item.id] }.distinctUntilChanged()
    }.collectAsState(EggikuWatchDownloads.states.value[item.id])
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { EggikuWatchDownloads.refresh(context) }
    // KMK -->
    val plus = LocalPretendPlus.current
    var offer by remember(item.id) { mutableStateOf(false) }
    if (offer) {
        EggflixPlusOffer(
            onDismiss = { offer = false },
            onAccepted = {
                offer = false
                startDownload(context, item)
            },
        )
    }
    // KMK <--

    IconButton(
        onClick = {
            when (state) {
                is EggikuWatchDownloads.State.Downloading -> confirmStop = true
                EggikuWatchDownloads.State.Done -> confirmDelete = true
                // KMK -->
                else -> if (plus) {
                    startDownload(context, item)
                } else {
                    offer = true
                }
                // KMK <--
            }
        },
        modifier = modifier,
    ) {
        when (val current = state) {
            is EggikuWatchDownloads.State.Downloading -> Box(contentAlignment = Alignment.Center) {
                if (current.waiting) {
                    Icon(
                        Icons.Outlined.Wifi,
                        stringResource(KMR.strings.watch_waiting_wifi),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (current.progress == null) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                } else {
                    CircularProgressIndicator(progress = { current.progress }, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                }
            }
            EggikuWatchDownloads.State.Done -> Icon(
                Icons.Filled.DownloadDone,
                stringResource(KMR.strings.watch_downloaded),
                tint = MaterialTheme.colorScheme.primary,
            )
            EggikuWatchDownloads.State.Failed -> Icon(
                Icons.Outlined.ErrorOutline,
                stringResource(KMR.strings.watch_download_failed),
                tint = MaterialTheme.colorScheme.error,
            )
            // KMK -->
            null -> Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Outlined.Download,
                    stringResource(KMR.strings.watch_download),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!plus) {
                    Icon(
                        Icons.Outlined.Lock,
                        stringResource(KMR.strings.fx_join),
                        tint = EggflixColors.accent,
                        modifier = Modifier.align(Alignment.BottomEnd)
                            .background(EggflixColors.background, CircleShape)
                            .size(14.dp),
                    )
                }
            }
            // KMK <--
        }
    }
    val downloading = state as? EggikuWatchDownloads.State.Downloading
    if (confirmStop && downloading != null) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text(stringResource(if (downloading.waiting) KMR.strings.watch_waiting_wifi else KMR.strings.watch_stop_title)) },
            text = { Text(item.name) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmStop = false
                        EggikuWatchDownloads.remove(context, item.id)
                    },
                ) { Text(stringResource(KMR.strings.watch_download_cancel)) }
            },
            dismissButton = {
                if (downloading.waiting) {
                    TextButton(
                        onClick = {
                            confirmStop = false
                            EggikuWatchDownloads.useMobileData(context, item)
                        },
                    ) { Text(stringResource(KMR.strings.watch_use_mobile_data)) }
                } else {
                    TextButton(onClick = { confirmStop = false }) { Text(stringResource(KMR.strings.watch_keep_going)) }
                }
            },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(KMR.strings.watch_download_delete_title)) },
            text = { Text(stringResource(KMR.strings.watch_download_delete_text, item.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        EggikuWatchDownloads.remove(context, item.id)
                    },
                ) { Text(stringResource(KMR.strings.watch_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(KMR.strings.watch_cancel)) } },
        )
    }
}

private fun startDownload(context: Context, item: JfItem) {
    EggikuWatchDownloads.start(context, item)
    val metered = context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered == true
    if (metered && Injekt.get<EggikuWatchPreferences>().downloadOnWifiOnly().get()) context.toast(KMR.strings.watch_will_wait)
}
// KMK <--
