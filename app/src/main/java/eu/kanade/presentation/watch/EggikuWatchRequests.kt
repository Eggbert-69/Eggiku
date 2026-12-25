package eu.kanade.presentation.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.watch.EggikuRequests
import eu.kanade.tachiyomi.data.watch.SeerrMedia
import eu.kanade.tachiyomi.data.watch.SeerrResult
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
// Eggiku Watch: movies and shows that aren't on the server yet, and asking for them

@Composable
internal fun rememberRequests(): EggikuRequests = remember { Injekt.get() }

/** Poster for something not on the server, with a tag once it's been asked for */
@Composable
fun WatchRequestCard(result: SeerrResult, status: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            WatchImage(EggikuRequests.posterUrl(result.posterPath))
            requestTag(status)?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = result.displayName,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
        )
        Text(
            text = listOfNotNull(result.year, stringResource(kindLabel(result))).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

/** The details of something not on the server, with the button that asks for it */
@Composable
fun WatchRequestDialog(result: SeerrResult, status: Int, onStatus: (Int) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val requests = rememberRequests()
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    val canAsk = status == SeerrMedia.UNKNOWN || status == SeerrMedia.PARTIALLY_AVAILABLE
    val title = listOfNotNull(result.displayName, result.year?.let { "($it)" }).joinToString(" ")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Text(
                text = result.overview.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(KMR.strings.watch_close)) } },
        confirmButton = {
            if (canAsk) {
                Button(
                    enabled = !sending,
                    onClick = {
                        sending = true
                        scope.launch {
                            runCatching { requests.request(result) }
                                .onSuccess {
                                    onStatus(it)
                                    context.toast(context.stringResource(KMR.strings.watch_request_done, result.displayName))
                                    onDismiss()
                                }
                                .onFailure { context.toast(KMR.strings.watch_request_failed) }
                            sending = false
                        }
                    },
                ) {
                    if (sending) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.padding(end = 8.dp).size(16.dp))
                    }
                    Text(
                        stringResource(
                            if (status == SeerrMedia.PARTIALLY_AVAILABLE) KMR.strings.watch_request_ask_rest else KMR.strings.watch_request_ask,
                        ),
                    )
                }
            } else {
                requestTag(status)?.let { TextButton(onClick = onDismiss, enabled = false) { Text(stringResource(it)) } }
            }
        },
    )
}

private fun requestTag(status: Int) = when (status) {
    SeerrMedia.PENDING -> KMR.strings.watch_request_asked
    SeerrMedia.PROCESSING -> KMR.strings.watch_request_coming
    else -> null
}

private fun kindLabel(result: SeerrResult) =
    if (result.mediaType == SeerrResult.TV) KMR.strings.watch_request_show else KMR.strings.watch_request_movie
// KMK <--
