package eu.kanade.presentation.avatar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import eu.kanade.tachiyomi.data.avatar.EggikuAvatar
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarCatalog
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarProgress
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

/** Your avatar up close, with a small pencil that opens the editor. Tap outside to close. */
@Composable
fun EggikuAvatarViewer(
    avatar: EggikuAvatar,
    progress: EggikuAvatarProgress,
    catalog: EggikuAvatarCatalog.Catalog,
    name: String,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.widthIn(max = 420.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BoxWithConstraints(contentAlignment = Alignment.Center) {
                    val side = minOf(maxWidth, 360.dp)
                    Box(modifier = Modifier.size(side)) {
                        EggikuAvatarImage(
                            avatar = avatar,
                            size = side,
                            border = progress.border(catalog, avatar),
                            bounce = true,
                        )
                        SmallFloatingActionButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = stringResource(KMR.strings.avatar_customize),
                            )
                        }
                    }
                }
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = eggikuRankTitle(progress, catalog),
                    style = MaterialTheme.typography.bodyMedium,
                    color = eggikuBranchColor(progress.standing.branch, MaterialTheme.colorScheme.primary),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
// KMK <--
