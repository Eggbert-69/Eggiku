package eu.kanade.presentation.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.reader.eggiku.EggikuEnhance
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->
/** Shown while AI enhance works through a chapter: the spinning egg, a page counter and Skip */
@Composable
fun EggikuEnhancingScreen() {
    val progress by EggikuEnhance.progress.collectAsState()
    val skipped by EggikuEnhance.skipped.collectAsState()
    val working = progress as? EggikuEnhance.Progress.Working
    val visible = working != null && working.chapterId !in skipped

    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        val shown = working ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(32.dp),
            ) {
                SpinningEgg()
                Text(
                    stringResource(KMR.strings.enhance_chapter_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = when {
                        shown.paused -> stringResource(KMR.strings.enhance_chapter_paused)
                        shown.total > 0 -> stringResource(KMR.strings.enhance_chapter_page, shown.done + 1, shown.total)
                        else -> stringResource(KMR.strings.enhance_chapter_loading)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (shown.total > 0) {
                    LinearProgressIndicator(
                        progress = { (shown.done + 1f) / shown.total },
                        modifier = Modifier.fillMaxWidth(0.7f),
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(0.7f))
                }
                OutlinedButton(onClick = { EggikuEnhance.skip(shown.chapterId) }) {
                    Text(stringResource(KMR.strings.enhance_chapter_skip))
                }
                Text(
                    stringResource(KMR.strings.enhance_chapter_skip_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
// KMK <--
