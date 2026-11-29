package eu.kanade.presentation.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.eggikuSlideHovered
import eu.kanade.presentation.components.eggikuSlideTarget
import eu.kanade.presentation.components.eggikuSlideTrigger
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

/** One tool in the Library tools sheet */
data class EggikuLibraryTool(
    val icon: ImageVector,
    val title: String,
    val subtitle: String? = null,
    val onClick: () -> Unit,
)

/** A named group of tools. [wide] tools are drawn as big buttons side by side */
data class EggikuLibraryToolGroup(
    val title: String,
    val tools: List<EggikuLibraryTool>,
    val wide: Boolean = false,
    val list: Boolean = false,
)

/**
 * Eggiku: the Library's ⋮ button. Opens the Library tools sheet; hold it and slide onto a tool,
 * then let go to use it straight away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EggikuLibraryToolsButton(title: String, groups: List<EggikuLibraryToolGroup>) {
    var open by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { open = false }
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .eggikuSlideTrigger(onOpen = { open = true }, onCancel = { close() }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(MR.strings.action_menu_overflow_description))
    }

    if (open) {
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = sheetState,
            sheetMaxWidth = 560.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                )
                groups.filter { it.tools.isNotEmpty() }.forEach { group ->
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 8.dp),
                    )
                    when {
                        group.wide -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.tools.forEachIndexed { index, tool ->
                                ToolTile(
                                    tool = tool,
                                    key = "libtool-${group.title}-$index",
                                    filled = index == 0,
                                    modifier = Modifier.weight(1f),
                                    onPicked = ::close,
                                    compact = true,
                                )
                            }
                        }
                        group.list -> Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Column {
                                group.tools.forEachIndexed { index, tool ->
                                    ToolRow(tool, "libtool-${group.title}-$index", onPicked = ::close)
                                }
                            }
                        }
                        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            group.tools.chunked(2).forEachIndexed { rowIndex, row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEachIndexed { index, tool ->
                                        ToolTile(
                                            tool = tool,
                                            key = "libtool-${group.title}-${rowIndex * 2 + index}",
                                            filled = false,
                                            modifier = Modifier.weight(1f),
                                            onPicked = ::close,
                                        )
                                    }
                                    if (row.size == 1) Box(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolTile(
    tool: EggikuLibraryTool,
    key: String,
    filled: Boolean,
    modifier: Modifier,
    onPicked: () -> Unit,
    compact: Boolean = false,
) {
    val pick = {
        onPicked()
        tool.onClick()
    }
    val hovered = eggikuSlideHovered(key)
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = when {
            hovered -> MaterialTheme.colorScheme.secondaryContainer
            filled -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (filled && !hovered) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .eggikuSlideTarget(key, pick)
            .clip(shape)
            .then(if (hovered) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable(onClick = pick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = if (compact) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start,
        ) {
            if (compact) {
                Icon(tool.icon, contentDescription = null, modifier = Modifier.size(18.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        tool.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Column(modifier = Modifier.padding(start = if (compact) 6.dp else 10.dp)) {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    tool.subtitle?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolRow(tool: EggikuLibraryTool, key: String, onPicked: () -> Unit) {
    val pick = {
        onPicked()
        tool.onClick()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .eggikuSlideTarget(key, pick)
            .background(if (eggikuSlideHovered(key)) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = pick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tool.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(tool.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 14.dp))
    }
}
// KMK <--
