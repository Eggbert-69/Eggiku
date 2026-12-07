package eu.kanade.presentation.more.settings.screen.appearance.studio

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.screen.appearance.studio.EggikuThemeStudioScreenModel.Section
import eu.kanade.presentation.theme.EggikuCustomThemes
import eu.kanade.presentation.theme.EggikuThemeColorRole
import eu.kanade.presentation.theme.eggikuCustomScheme
import eu.kanade.presentation.theme.eggikuThemeScheme
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.LocalEggikuEffect
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.rememberEggikuHaptics
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.runtime.collectAsState as collectFlowAsState

// KMK -->

/**
 * Eggiku theme customizer: make your own theme with a live preview (Colors), pick corners, glass,
 * tab bar and font (Style), add any theme's effect (Effects), and share or bundle your themes (Share).
 * One bar at the bottom holds Undo, Redo and Save. Unfolded, the preview sits next to the controls.
 * [importCode] opens a shared theme straight away (from a link or QR code).
 */
class EggikuThemeStudioScreen(private val importCode: String? = null) : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val systemDark = isSystemInDarkTheme()
        val screenModel = rememberScreenModel { EggikuThemeStudioScreenModel(importCode, systemDark) }
        val state by screenModel.state.collectFlowAsState()
        val prefs = remember { Injekt.get<UiPreferences>() }
        val favorites by remember { prefs.favoriteThemes() }.collectAsState()
        val advancedPref = remember { eggikuThemeStudioAdvanced() }
        val advanced by advancedPref.collectAsState()
        val scheme = remember(state.draft, state.editingDark) { eggikuCustomScheme(state.draft, state.editingDark) }
        val defaultName = stringResource(KMR.strings.theme_studio_default_name, state.saved.size + 1)
        val shownName = state.draft.name.trim().ifBlank { defaultName }
        val savedText = stringResource(KMR.strings.theme_studio_saved_to, shownName)
        val thrownAwayText = stringResource(KMR.strings.theme_studio_thrown_away)
        var showThemes by remember { mutableStateOf(false) }
        var showLeave by remember { mutableStateOf(false) }
        val restart: () -> Unit = { (context as? Activity)?.let { ActivityCompat.recreate(it) } }
        val haptics = rememberEggikuHaptics()
        val save: () -> Unit = {
            haptics()
            screenModel.saveAndUse(defaultName)
            context.toast(savedText)
            restart()
        }
        // Leaving on purpose drops unsaved work; anything else (the screen being rebuilt) keeps it
        val leaveNow: () -> Unit = {
            screenModel.discardUnsaved()
            navigator.pop()
        }
        val leave: () -> Unit = {
            if (state.hasUnsaved) {
                showLeave = true
            } else {
                leaveNow()
            }
        }
        BackHandler(onBack = leave)

        LaunchedEffect(state.imported) {
            if (state.imported) {
                context.toast(KMR.strings.theme_studio_imported)
                screenModel.dismissImported()
            }
        }

        val sections: @Composable () -> Unit = {
            when (state.section) {
                Section.COLORS -> ColorsSection(state = state, scheme = scheme, screenModel = screenModel)
                Section.STYLE -> EggikuStyleSection(
                    style = state.style,
                    covers = state.covers,
                    onChange = screenModel::changeStyle,
                    onPicture = screenModel::setBackgroundPicture,
                    onCover = screenModel::setBackgroundCover,
                )
                Section.EFFECTS -> EggikuEffectsSection(
                    prefs = prefs,
                    scheme = scheme,
                    effectsOn = state.style.effects,
                    onEffectsOn = { on -> screenModel.changeStyle { it.copy(effects = on) } },
                    strength = state.style.effectStrength,
                    onStrength = { level ->
                        screenModel.changeStyle { it.copy(effectStrength = level) }
                    },
                    effectColors = state.style.effectColors,
                    onEffectColors = { mode ->
                        screenModel.changeStyle { it.copy(effectColors = mode) }
                    },
                    selected = state.draft.eggikuEffect,
                    onSelect = screenModel::setEffect,
                )
                Section.MOTION -> EggikuMotionSection(
                    style = state.style,
                    onChange = screenModel::changeStyle,
                )
                Section.SHARE -> EggikuShareSection(
                    state = state,
                    screenModel = screenModel,
                    defaultName = defaultName,
                    onRestart = restart,
                )
            }
        }
        // The simple page (one color, the look, the effect) unless Advanced is switched on
        val controls: @Composable () -> Unit = {
            EggikuSimpleSection(state = state, scheme = scheme, screenModel = screenModel, prefs = prefs)
        }
        val tabs: @Composable (Modifier) -> Unit = { modifier ->
            StudioSegmented(
                options = Section.entries,
                selected = state.section,
                label = { stringResource(it.title()) },
                onSelect = screenModel::setSection,
                modifier = modifier,
            )
        }
        val modeToggle: @Composable (Modifier) -> Unit = { modifier ->
            StudioSegmented(
                options = listOf(true, false),
                selected = state.editingDark,
                label = {
                    stringResource(if (it) KMR.strings.theme_studio_dark else KMR.strings.theme_studio_light)
                },
                onSelect = screenModel::setEditingDark,
                modifier = modifier,
            )
        }

        // The customizer itself has no effect behind it, so its controls stay easy to read; the preview shows yours
        CompositionLocalProvider(LocalEggikuEffect provides null) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val wide = maxWidth >= 700.dp
                Scaffold(
                    topBar = { scrollBehavior ->
                        AppBar(
                            title = stringResource(KMR.strings.theme_studio_title),
                            navigateUp = leave,
                            actions = {
                                StudioAdvancedSwitch(
                                    checked = advanced,
                                    onChange = { advancedPref.set(it) },
                                )
                                Spacer(Modifier.width(if (wide) 10.dp else 8.dp))
                                if (wide) {
                                    StudioEditingChip(
                                        name = shownName,
                                        onClick = { showThemes = true },
                                        modifier = Modifier.width(260.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    modeToggle(Modifier.width(180.dp))
                                    Spacer(Modifier.width(12.dp))
                                }
                            },
                            scrollBehavior = scrollBehavior,
                        )
                    },
                    bottomBar = {
                        StudioSaveBar(
                            state = state,
                            name = shownName,
                            wide = wide,
                            onUndo = screenModel::undo,
                            onRedo = screenModel::redo,
                            onSave = save,
                            onSaveAsNew = {
                                screenModel.saveAsNew(defaultName)
                                context.toast(savedText)
                                restart()
                            },
                            onThrowAway = {
                                screenModel.throwAway()
                                context.toast(thrownAwayText)
                            },
                        )
                    },
                ) { contentPadding ->
                    EggikuStylePreview(state.style) {
                        if (wide) {
                            // Unfolded: a big preview on the left, the controls on the right
                            Row(
                                modifier = Modifier
                                    .padding(contentPadding)
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(0.45f)
                                        .fillMaxHeight()
                                        .padding(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    EggikuThemePreviewCard(
                                        scheme = scheme,
                                        effect = state.draft.eggikuEffect.takeIf { state.style.effects },
                                        covers = state.covers,
                                        tall = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = stringResource(KMR.strings.theme_studio_preview_caption),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(0.55f)
                                        .fillMaxHeight(),
                                ) {
                                    if (advanced) {
                                        tabs(
                                            Modifier
                                                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)
                                                .fillMaxWidth(),
                                        )
                                        Box(Modifier.weight(1f)) { sections() }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(top = 8.dp),
                                        ) { controls() }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .padding(contentPadding)
                                    .fillMaxSize(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StudioEditingChip(
                                        name = shownName,
                                        onClick = { showThemes = true },
                                        modifier = Modifier.weight(1f),
                                    )
                                    modeToggle(Modifier.width(150.dp))
                                }
                                if (!advanced || state.section != Section.SHARE) {
                                    EggikuThemePreviewCard(
                                        scheme = scheme,
                                        effect = state.draft.eggikuEffect.takeIf { state.style.effects },
                                        covers = state.covers,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                }
                                if (advanced) {
                                    tabs(
                                        Modifier
                                            .padding(horizontal = 16.dp, vertical = 8.dp)
                                            .fillMaxWidth(),
                                    )
                                    Box(Modifier.weight(1f)) { sections() }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(top = 8.dp),
                                    ) { controls() }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showThemes) {
            EggikuYourThemesSheet(
                state = state,
                name = shownName,
                isDark = state.editingDark,
                favorites = favorites,
                onDismiss = { showThemes = false },
                onToggleFavorite = { EggikuCustomThemes.toggleFavorite(prefs, it.id) },
                onSave = {
                    showThemes = false
                    save()
                },
                onEdit = {
                    showThemes = false
                    screenModel.edit(it)
                },
                onUse = {
                    showThemes = false
                    screenModel.use(it)
                    restart()
                },
                onDuplicate = { screenModel.duplicate(it) },
                onDelete = screenModel::delete,
                onNew = {
                    showThemes = false
                    screenModel.newTheme()
                },
                onDuplicateThis = {
                    showThemes = false
                    screenModel.duplicateAndEdit(defaultName)
                },
                onImport = {
                    showThemes = false
                    screenModel.setSection(Section.SHARE)
                },
            )
        }

        if (showLeave) {
            StudioLeaveDialog(
                name = shownName,
                onSaveAndLeave = {
                    showLeave = false
                    screenModel.saveAndUse(defaultName)
                    screenModel.discardUnsaved()
                    context.toast(savedText)
                    navigator.pop()
                    restart()
                },
                onLeave = {
                    showLeave = false
                    leaveNow()
                },
                onKeepEditing = { showLeave = false },
            )
        }

        state.picking?.let { role ->
            // What this color would be on Automatic
            val autoColor = remember(role, state.draft, state.editingDark) {
                val withoutRole = state.draft.withRoles(state.editingDark, state.roles.with(role, 0))
                role.colorIn(eggikuCustomScheme(withoutRole, state.editingDark))
            }
            EggikuColorPickerSheet(
                role = role,
                initial = state.roles[role],
                autoColor = autoColor,
                scheme = scheme,
                customText = state.roles.text.takeIf { it != 0 }?.let(::Color),
                recent = state.recent,
                covers = state.covers,
                coverSwatches = state.coverSwatches,
                loadingCover = state.loadingCover,
                onPickCover = screenModel::loadCoverSwatches,
                onDismiss = screenModel::closePicker,
                onApply = { color ->
                    screenModel.setColor(role, color)
                    screenModel.closePicker()
                },
            )
        }
    }
}

/** Opens the customizer over everything, so it fills the screen even when Settings is split in two */
fun Navigator.openThemeCustomizer(importCode: String? = null) {
    generateSequence(this) { it.parent }.last().push(EggikuThemeStudioScreen(importCode))
}

private fun Section.title() = when (this) {
    Section.COLORS -> KMR.strings.theme_studio_tab_colors
    Section.STYLE -> KMR.strings.theme_studio_tab_style
    Section.EFFECTS -> KMR.strings.theme_studio_tab_effects
    Section.MOTION -> KMR.strings.theme_studio_tab_motion
    Section.SHARE -> KMR.strings.theme_studio_tab_share
}

@Composable
private fun ColorsSection(
    state: EggikuThemeStudioScreenModel.State,
    scheme: ColorScheme,
    screenModel: EggikuThemeStudioScreenModel,
) {
    val context = LocalContext.current
    val prefs = remember { Injekt.get<UiPreferences>() }
    var showCovers by remember { mutableStateOf(false) }
    val presets = remember {
        AppTheme.entries.filter { it.titleRes != null && it != AppTheme.CUSTOM && prefs.isThemeAvailable(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_start_from),
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "cover") {
                    StartChip(
                        label = stringResource(KMR.strings.theme_studio_from_cover),
                        onClick = { showCovers = true },
                    ) {
                        if (state.loadingCover && state.picking == null) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Image, null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                items(presets, key = { it.name }) { theme ->
                    val preview = remember(theme, state.editingDark) {
                        eggikuThemeScheme(context, theme, state.editingDark)
                    }
                    StartChip(
                        label = theme.titleRes?.let { stringResource(it) } ?: theme.name,
                        onClick = { screenModel.startFrom(context, theme) },
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Dot(preview.background)
                            Dot(preview.primary)
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_colors_label),
                trailing = stringResource(
                    if (state.editingDark) KMR.strings.theme_studio_dark else KMR.strings.theme_studio_light,
                ),
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 6.dp),
            )
            val roles = EggikuThemeColorRole.entries
            roles.forEachIndexed { index, role ->
                RoleRow(
                    role = role,
                    stored = state.roles[role],
                    shown = role.colorIn(scheme),
                    index = index,
                    count = roles.size,
                    onClick = { screenModel.openPicker(role) },
                )
            }
            Text(
                text = stringResource(KMR.strings.theme_studio_modes_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp),
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ContrastBadge(scheme)
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = screenModel::resetColors) {
                Text(stringResource(KMR.strings.theme_studio_reset), maxLines = 1)
            }
        }
    }

    if (showCovers) {
        EggikuCoverPickerDialog(
            covers = state.covers,
            onDismiss = { showCovers = false },
            onPick = {
                showCovers = false
                screenModel.startFromCover(it)
            },
        )
    }
}

@Composable
private fun ContrastBadge(scheme: ColorScheme) {
    val ratio = minOf(
        EggikuContrast.ratio(scheme.onBackground, scheme.background),
        EggikuContrast.ratio(scheme.onPrimary, scheme.primary),
    )
    val good = ratio >= 4.5
    val tone = EggikuContrast.tone(ratio)
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(tone.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = if (good) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = tone,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = stringResource(EggikuContrast.verdict(ratio)),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tone,
            maxLines = 1,
        )
    }
}

@Composable
private fun StartChip(label: String, onClick: () -> Unit, leading: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading()
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun Dot(color: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
}

/** One color of the theme, as a segment of a rounded card */
@Composable
private fun RoleRow(
    role: EggikuThemeColorRole,
    stored: Int,
    shown: Color,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    val big = LocalEggikuCorners.current.card + 4.dp
    val small = 6.dp
    val shape = RoundedCornerShape(
        topStart = if (index == 0) big else small,
        topEnd = if (index == 0) big else small,
        bottomStart = if (index == count - 1) big else small,
        bottomEnd = if (index == count - 1) big else small,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(shown)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )
        Column(Modifier.weight(1f)) {
            Text(text = stringResource(role.title()), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = if (stored == 0) {
                    stringResource(KMR.strings.theme_studio_automatic) + " · " + stringResource(role.summary())
                } else {
                    "#%06X".format(stored and 0xFFFFFF) + " · " + stringResource(role.summary())
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
// KMK <--
