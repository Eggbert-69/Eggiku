package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.eggiku.EggikuEnhance
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/**
 * Eggiku AI enhance in the custom filter tab. Nothing runs until Enhance is tapped; it then does
 * the chapter you're on, behind the egg screen.
 */
@Composable
internal fun EggikuEnhanceSection(onStarted: () -> Unit) {
    val context = LocalContext.current
    HeadingItem(stringResource(KMR.strings.enhance_heading))

    if (!EggikuEnhance.isSupported) {
        Text(
            text = stringResource(KMR.strings.enhance_unsupported),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal),
        )
        return
    }

    val progress by EggikuEnhance.progress.collectAsState()
    val chapterId = EggikuEnhance.currentChapterId()
    val mine = progress?.takeIf { it.chapterId == chapterId }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp),
    ) {
        Text(
            text = when (mine) {
                is EggikuEnhance.Progress.Working ->
                    stringResource(KMR.strings.enhance_chapter_page, mine.done + 1, mine.total)
                is EggikuEnhance.Progress.Done ->
                    if (mine.enhanced == 0) {
                        stringResource(KMR.strings.enhance_none_needed)
                    } else {
                        stringResource(KMR.strings.enhance_done, mine.enhanced)
                    }
                is EggikuEnhance.Progress.Failed -> stringResource(KMR.strings.enhance_failed)
                null -> stringResource(KMR.strings.enhance_summary)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                EggikuEnhance.enhanceCurrent(context)
                onStarted()
            },
            enabled = chapterId != null && mine !is EggikuEnhance.Progress.Working,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
            Text(
                text = stringResource(
                    if (mine is EggikuEnhance.Progress.Done && mine.enhanced > 0) {
                        KMR.strings.enhance_button_again
                    } else {
                        KMR.strings.enhance_button
                    },
                ),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }

    if (mine is EggikuEnhance.Progress.Done && mine.enhanced > 0) {
        DisposableEffect(Unit) { onDispose { EggikuEnhance.comparing.value = false } }
        OutlinedCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            EggikuEnhance.comparing.value = true
                            tryAwaitRelease()
                            EggikuEnhance.comparing.value = false
                        },
                    )
                },
        ) {
            Text(
                text = stringResource(KMR.strings.enhance_hold_to_compare),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            )
        }
    }
}
// KMK <--
