package eu.kanade.presentation.more.settings.screen.appearance.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.EggikuCustomTheme
import eu.kanade.presentation.theme.EggikuCustomThemes
import eu.kanade.presentation.theme.eggikuCustomScheme
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

/**
 * The one bar for saving in the theme customizer: Undo, Redo, how much isn't saved yet, and Save
 * (with Save as a new theme and Throw away changes under its arrow)
 */
@Composable
internal fun StudioSaveBar(
    state: EggikuThemeStudioScreenModel.State,
    name: String,
    wide: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onSaveAsNew: () -> Unit,
    onThrowAway: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val canSave = state.hasUnsaved || !state.inUse
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = if (wide) RectangleShape else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = onUndo,
                enabled = state.canUndo,
                contentPadding = PaddingValues(start = 12.dp, end = 14.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(MR.strings.action_undo), maxLines = 1)
            }
            FilledTonalIconButton(onClick = onRedo, enabled = state.canRedo) {
                Icon(
                    Icons.AutoMirrored.Outlined.Redo,
                    contentDescription = stringResource(KMR.strings.theme_studio_redo),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.hasUnsaved) MaterialTheme.colorScheme.primary else SAVED_GREEN),
                    )
                    Text(
                        text = when {
                            state.hasUnsaved -> {
                                stringResource(KMR.strings.theme_studio_unsaved_count, state.unsavedCount)
                            }
                            state.inUse -> stringResource(KMR.strings.theme_studio_all_saved)
                            else -> stringResource(KMR.strings.theme_studio_saved_not_used)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (wide && state.hasUnsaved) {
                TextButton(onClick = onThrowAway) {
                    Text(
                        text = stringResource(KMR.strings.theme_studio_throw_away),
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Button(
                    onClick = onSave,
                    enabled = canSave,
                    shape = SaveShape,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                ) {
                    Text(
                        text = stringResource(
                            when {
                                state.hasUnsaved -> MR.strings.action_save
                                !state.inUse -> KMR.strings.theme_studio_use
                                else -> KMR.strings.theme_studio_saved
                            },
                        ),
                        maxLines = 1,
                    )
                }
                Box {
                    Button(
                        onClick = { menu = true },
                        shape = CaretShape,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.width(40.dp),
                    ) {
                        Icon(
                            Icons.Outlined.ArrowDropDown,
                            contentDescription = stringResource(KMR.strings.theme_studio_save_options),
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(KMR.strings.theme_studio_save_as_new)) },
                            onClick = {
                                menu = false
                                onSaveAsNew()
                            },
                        )
                        if (state.hasUnsaved) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(KMR.strings.theme_studio_throw_away),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    menu = false
                                    onThrowAway()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "Editing: <theme>" at the top; opens Your themes */
@Composable
internal fun StudioEditingChip(name: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(KMR.strings.theme_studio_editing).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Outlined.ArrowDropDown,
            contentDescription = stringResource(KMR.strings.theme_studio_your_themes),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Your themes: pick one to edit, use or heart one, start a new one or bring one in */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EggikuYourThemesSheet(
    state: EggikuThemeStudioScreenModel.State,
    name: String,
    isDark: Boolean,
    favorites: Set<String>,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onToggleFavorite: (EggikuCustomTheme) -> Unit,
    onEdit: (EggikuCustomTheme) -> Unit,
    onUse: (EggikuCustomTheme) -> Unit,
    onDuplicate: (EggikuCustomTheme) -> Unit,
    onDelete: (EggikuCustomTheme) -> Unit,
    onNew: () -> Unit,
    onDuplicateThis: () -> Unit,
    onImport: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(KMR.strings.theme_studio_your_themes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(KMR.strings.theme_studio_your_themes_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state.hasUnsaved) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                        .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(KMR.strings.theme_studio_switch_unsaved, name),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = onSave, modifier = Modifier.padding(start = 8.dp)) {
                        Text(stringResource(MR.strings.action_save))
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // A theme that hasn't been saved yet still shows, at the top
                if (!state.isSaved) {
                    YourThemeRow(
                        theme = state.draft.copy(name = name),
                        editing = true,
                        inUse = state.inUse,
                        unsaved = true,
                        isDark = isDark,
                        hearted = null,
                        onHeart = null,
                        onClick = onDismiss,
                        onUse = null,
                        onDuplicate = null,
                        onDelete = null,
                    )
                }
                state.saved.forEach { theme ->
                    val editing = theme.id == state.draft.id
                    val inUse = theme.id == state.activeId
                    YourThemeRow(
                        theme = if (editing) state.draft.copy(name = name) else theme,
                        editing = editing,
                        inUse = inUse,
                        unsaved = false,
                        isDark = isDark,
                        hearted = EggikuCustomThemes.favoriteKey(theme.id) in favorites,
                        onHeart = { onToggleFavorite(theme) },
                        onClick = { if (editing) onDismiss() else onEdit(theme) },
                        onUse = { onUse(theme) }.takeUnless { inUse },
                        onDuplicate = { onDuplicate(theme) },
                        onDelete = { onDelete(theme) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onNew, modifier = Modifier.weight(1f)) {
                    Text(stringResource(KMR.strings.theme_studio_new_theme), maxLines = 1)
                }
                FilledTonalButton(onClick = onDuplicateThis, modifier = Modifier.weight(1f)) {
                    Text(stringResource(KMR.strings.theme_studio_duplicate_this), maxLines = 1)
                }
            }
            TextButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(KMR.strings.theme_studio_import_code))
            }
        }
    }
}

@Composable
private fun YourThemeRow(
    theme: EggikuCustomTheme,
    editing: Boolean,
    inUse: Boolean,
    unsaved: Boolean,
    isDark: Boolean,
    /** Null for a theme that isn't saved yet: it can't be hearted */
    hearted: Boolean?,
    onHeart: (() -> Unit)?,
    onClick: () -> Unit,
    onUse: (() -> Unit)?,
    onDuplicate: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val scheme = remember(theme, isDark) { eggikuCustomScheme(theme, isDark) }
    val shape = RoundedCornerShape(18.dp)
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (editing) colors.surfaceContainerHigh else colors.surfaceContainerLow)
            .border(2.dp, if (editing) MaterialTheme.colorScheme.primary else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(scheme.background)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = theme.iconType.vector(),
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(scheme.tertiary)
                    .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = theme.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (editing) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (editing || inUse || unsaved) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (editing) {
                        Tag(
                            text = stringResource(KMR.strings.theme_studio_editing),
                            background = MaterialTheme.colorScheme.primary,
                            content = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    if (inUse) {
                        Tag(
                            text = stringResource(KMR.strings.theme_studio_in_use),
                            background = MaterialTheme.colorScheme.secondaryContainer,
                            content = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    if (unsaved) {
                        Tag(
                            text = stringResource(KMR.strings.theme_studio_not_saved_yet),
                            background = MaterialTheme.colorScheme.tertiaryContainer,
                            content = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
        if (hearted != null && onHeart != null) {
            IconButton(onClick = onHeart) {
                Icon(
                    imageVector = if (hearted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(KMR.strings.theme_studio_heart),
                    tint = if (hearted) HEART_RED else colors.onSurfaceVariant,
                )
            }
        }
        onUse?.let {
            FilledTonalButton(
                onClick = it,
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.height(36.dp),
            ) {
                Text(stringResource(KMR.strings.theme_studio_use))
            }
        }
        if (onDuplicate != null || onDelete != null) {
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = null)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    onDuplicate?.let {
                        DropdownMenuItem(
                            text = { Text(stringResource(KMR.strings.theme_studio_duplicate)) },
                            onClick = {
                                menu = false
                                it()
                            },
                        )
                    }
                    onDelete?.let {
                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_delete)) },
                            onClick = {
                                menu = false
                                it()
                            },
                        )
                    }
                }
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
private fun Tag(text: String, background: Color, content: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = content,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Leaving with unsaved changes: save them, drop them, or stay */
@Composable
internal fun StudioLeaveDialog(
    name: String,
    onSaveAndLeave: () -> Unit,
    onLeave: () -> Unit,
    onKeepEditing: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        icon = { Icon(Icons.Outlined.Save, contentDescription = null) },
        title = { Text(stringResource(KMR.strings.theme_studio_leave_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(KMR.strings.theme_studio_leave_body, name))
                Spacer(Modifier.height(8.dp))
                Button(onClick = onSaveAndLeave, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(KMR.strings.theme_studio_leave_save))
                }
                OutlinedButton(
                    onClick = onLeave,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(KMR.strings.theme_studio_leave_discard))
                }
                TextButton(onClick = onKeepEditing, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(KMR.strings.theme_studio_leave_keep))
                }
            }
        },
        confirmButton = {},
    )
}

private val SAVED_GREEN = Color(0xFF7FAF6E)
private val HEART_RED = Color(0xFFE5484D)
private val SaveShape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp, topEnd = 4.dp, bottomEnd = 4.dp)
private val CaretShape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp)
// KMK <--
