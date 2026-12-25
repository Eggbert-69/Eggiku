package eu.kanade.presentation.library.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.offline.EggikuOffline
import eu.kanade.tachiyomi.data.shelves.EggikuShelves
import kotlinx.coroutines.delay
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.fadeIn
import tachiyomi.presentation.core.components.material.fadeOut
import tachiyomi.presentation.core.components.material.slideIn
import tachiyomi.presentation.core.components.material.slideOut
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/**
 * Eggiku Offline mode on top of the whole app: the "You're offline" sheet, the short "showing
 * downloads" pill when the shelf opened by itself, and the "Back online" recap.
 */
@Composable
fun EggikuOfflineOverlay() {
    val notice by EggikuOffline.notice.collectAsState()
    val motion = LocalEggikuMotion.current

    // Switched by itself: a pill at the top for a few seconds
    AnimatedVisibility(
        visible = notice == EggikuOffline.Notice.Switched,
        enter = motion.slideIn { -it },
        exit = motion.slideOut { -it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        LaunchedEffect(Unit) {
            delay(4_000)
            if (EggikuOffline.notice.value == EggikuOffline.Notice.Switched) EggikuOffline.dismissNotice()
        }
        Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
            val color = MaterialTheme.colorScheme.primary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
                Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                Text(
                    text = stringResource(KMR.strings.offline_switched),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = color,
                )
            }
        }
    }

    val sheet = notice.takeIf { it is EggikuOffline.Notice.Ask || it is EggikuOffline.Notice.BackOnline }
    var lastSheet by remember { mutableStateOf<EggikuOffline.Notice?>(null) }
    if (sheet != null) lastSheet = sheet

    AnimatedVisibility(visible = sheet != null, enter = motion.fadeIn(), exit = motion.fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    EggikuOffline.dismissNotice()
                },
        )
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = sheet != null,
            enter = motion.slideIn { it },
            exit = motion.slideOut { it },
        ) {
            val shape = RoundedCornerShape(34.dp)
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(12.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    // Taps on the sheet shouldn't reach the scrim behind it
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    // Solid, not glass: the library showing through made it hard to read
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
                    .padding(horizontal = 22.dp, vertical = 22.dp),
            ) {
                when (val shown = lastSheet) {
                    EggikuOffline.Notice.Ask -> AskContent()
                    is EggikuOffline.Notice.BackOnline -> BackOnlineContent(shown.recap)
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun AskContent() {
    val context = LocalContext.current
    var autoNextTime by remember { mutableStateOf(true) }
    val stats by produceState<Triple<Int, Int, String>?>(null) {
        value = withIOContext {
            val shelf = EggikuOffline.loadShelf(Injekt.get<GetLibraryManga>().await())
            val unread = shelf.sumOf { it.unreadDownloaded }.toLong()
            Triple(
                shelf.size,
                shelf.sumOf { it.downloaded },
                EggikuShelves.formatTime(context, EggikuShelves.bingeSeconds(unread)),
            )
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(22.dp)),
        ) {
            Icon(
                Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(KMR.strings.offline_ask_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = stringResource(KMR.strings.offline_ask_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            )
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val s = stats
        Stat(s?.first?.toString() ?: "–", stringResource(KMR.strings.offline_stat_series), Modifier.weight(1f))
        Stat(s?.second?.toString() ?: "–", stringResource(KMR.strings.offline_stat_chapters), Modifier.weight(1f))
        Stat(s?.third ?: "–", stringResource(KMR.strings.offline_stat_reading), Modifier.weight(1f), accent = true)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = {
                if (autoNextTime) EggikuOffline.mode().set(EggikuOffline.Mode.SWITCH)
                EggikuOffline.openShelf()
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(stringResource(KMR.strings.offline_open_shelf), fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = EggikuOffline::dismissNotice,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(stringResource(KMR.strings.offline_keep_library))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { autoNextTime = !autoNextTime },
        ) {
            Checkbox(checked = autoNextTime, onCheckedChange = { autoNextTime = it })
            Text(
                text = stringResource(KMR.strings.offline_auto_next_time),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier, accent: Boolean = false) {
    val tint = if (accent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .background(
                if (accent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                RoundedCornerShape(18.dp),
            )
            .padding(vertical = 12.dp, horizontal = 6.dp),
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = tint,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BackOnlineContent(recap: EggikuOffline.Recap) {
    var secondsLeft by remember(recap) { mutableIntStateOf(3) }
    LaunchedEffect(recap) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
        // Only if the recap is still up: "Stay" or a tap outside already decided
        if (EggikuOffline.notice.value is EggikuOffline.Notice.BackOnline) {
            EggikuOffline.closeShelf()
            EggikuOffline.dismissNotice()
        }
    }

    Column {
        Text(
            text = stringResource(KMR.strings.offline_back_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
        )
        Text(
            text = stringResource(KMR.strings.offline_back_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val nothing = recap.chaptersRead == 0 && recap.newChapters == 0 && recap.toppingUp == 0
        if (recap.chaptersRead > 0) {
            RecapRow(
                Icons.Outlined.CheckCircle,
                pluralStringResource(KMR.plurals.offline_back_read, recap.chaptersRead, recap.chaptersRead),
                MaterialTheme.colorScheme.tertiary,
            )
        }
        if (recap.newChapters > 0) {
            RecapRow(
                Icons.Outlined.NewReleases,
                pluralStringResource(KMR.plurals.offline_back_new, recap.newChapters, recap.newChapters),
                MaterialTheme.colorScheme.primary,
            )
        }
        if (recap.toppingUp > 0) {
            RecapRow(
                Icons.Outlined.Download,
                pluralStringResource(KMR.plurals.offline_back_top_up, recap.toppingUp, recap.toppingUp),
                MaterialTheme.colorScheme.onSurface,
            )
        }
        if (nothing) {
            RecapRow(
                Icons.Outlined.CheckCircle,
                stringResource(KMR.strings.offline_back_nothing),
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            )
        }
    }

    Button(
        onClick = {
            EggikuOffline.closeShelf()
            EggikuOffline.dismissNotice()
        },
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Text(stringResource(KMR.strings.offline_back_countdown, secondsLeft.coerceAtLeast(1)), fontWeight = FontWeight.Bold)
    }
    TextButton(onClick = EggikuOffline::dismissNotice, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(KMR.strings.offline_back_stay))
    }
}

@Composable
private fun RecapRow(icon: ImageVector, text: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}
// KMK <--
