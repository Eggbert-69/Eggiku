package eu.kanade.presentation.more

import android.app.Activity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import eu.kanade.presentation.components.EggikuLeafEgg
import eu.kanade.presentation.more.settings.screen.appearance.EggikuLookScreen
import eu.kanade.presentation.more.settings.screen.appearance.studio.openThemeCustomizer
import eu.kanade.presentation.more.settings.screen.data.CreateBackupScreen
import eu.kanade.tachiyomi.data.cache.ChapterCache
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.more.EggikuUpdateScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.stats.StatsScreen
import eu.kanade.tachiyomi.util.system.EggikuSuperSaver
import eu.kanade.tachiyomi.util.system.rememberSuperSaver
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import mihon.feature.tutorial.EggikuTutorialScreen
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** The four buttons on the Me tab that you fill with whatever settings or actions you use most */
object EggikuMeShortcuts {
    const val SLOTS = 4

    enum class Kind(val label: StringResource) {
        SWITCH(KMR.strings.me_kind_switch),
        ACTION(KMR.strings.me_kind_action),
        OPENS(KMR.strings.me_kind_opens),
    }

    enum class Group(val label: StringResource) {
        LOOK(KMR.strings.me_group_look),
        LIBRARY(KMR.strings.me_group_library),
        APP(KMR.strings.me_group_app),
    }

    /** Every shortcut you can pick. Keys are saved, so never rename one */
    enum class Shortcut(
        val key: String,
        val group: Group,
        val kind: Kind,
        val short: StringResource,
        val long: StringResource,
        val icon: ImageVector,
    ) {
        DARK("dark", Group.LOOK, Kind.SWITCH, KMR.strings.me_sc_dark, KMR.strings.me_sc_dark_long, Icons.Outlined.DarkMode),
        BLACK("black", Group.LOOK, Kind.SWITCH, KMR.strings.me_sc_black, KMR.strings.me_sc_black_long, Icons.Outlined.Contrast),
        LOOK("look", Group.LOOK, Kind.OPENS, KMR.strings.me_sc_look, KMR.strings.me_sc_look_long, Icons.Outlined.Palette),
        STUDIO("studio", Group.LOOK, Kind.OPENS, KMR.strings.me_sc_studio, KMR.strings.me_sc_studio_long, Icons.Outlined.Brush),
        UPDATE("update", Group.LIBRARY, Kind.ACTION, KMR.strings.me_sc_update, KMR.strings.me_sc_update_long, Icons.Outlined.Refresh),
        OFFLINE("offline", Group.LIBRARY, Kind.SWITCH, KMR.strings.me_sc_offline, MR.strings.label_downloaded_only, Icons.Outlined.CloudOff),
        INCOGNITO("incognito", Group.LIBRARY, Kind.SWITCH, KMR.strings.me_sc_incognito, MR.strings.pref_incognito_mode, Icons.Outlined.VisibilityOff),
        DOWNLOADS("downloads", Group.LIBRARY, Kind.OPENS, KMR.strings.me_sc_downloads, MR.strings.label_download_queue, Icons.Outlined.GetApp),
        CATEGORIES("categories", Group.LIBRARY, Kind.OPENS, KMR.strings.me_sc_categories, MR.strings.categories, Icons.AutoMirrored.Outlined.Label),
        STATS("stats", Group.LIBRARY, Kind.OPENS, KMR.strings.me_sc_stats, MR.strings.label_stats, Icons.Outlined.QueryStats),
        BACKUP("backup", Group.APP, Kind.OPENS, KMR.strings.me_sc_backup, MR.strings.pref_create_backup, Icons.Outlined.CloudUpload),
        APP_UPDATE("appupd", Group.APP, Kind.OPENS, KMR.strings.me_sc_appupdate, KMR.strings.me_sc_appupdate_long, Icons.Outlined.SystemUpdate),
        SAVER("saver", Group.APP, Kind.SWITCH, KMR.strings.me_sc_saver, KMR.strings.super_saver, EggikuLeafEgg),
        CACHE("cache", Group.APP, Kind.ACTION, KMR.strings.me_sc_cache, KMR.strings.me_sc_cache_long, Icons.Outlined.DeleteSweep),
        SETTINGS("settings", Group.APP, Kind.OPENS, KMR.strings.me_sc_settings, MR.strings.label_settings, Icons.Outlined.Settings),
        TUTORIAL("tutorial", Group.APP, Kind.OPENS, KMR.strings.me_sc_tutorial, KMR.strings.tutorial_title, Icons.Outlined.School),
        ;

        companion object {
            fun of(key: String): Shortcut? = entries.firstOrNull { it.key == key }
        }
    }

    private val store: PreferenceStore by lazy { Injekt.get() }

    /** Four keys, comma separated; an empty key is an empty slot */
    fun pref() = store.getString("eggiku_me_shortcuts_v1", ",,,")

    fun decode(raw: String): List<Shortcut?> {
        val keys = raw.split(',')
        return List(SLOTS) { i -> keys.getOrNull(i)?.let { Shortcut.of(it) } }
    }

    fun set(slot: Int, shortcut: Shortcut?) {
        val slots = decode(pref().get()).toMutableList()
        // A shortcut lives in one slot at a time
        if (shortcut != null) {
            slots.indices.forEach { if (slots[it] == shortcut) slots[it] = null }
        }
        slots[slot] = shortcut
        pref().set(slots.joinToString(",") { it?.key.orEmpty() })
    }
}

/** The row of four shortcut buttons. Tap an empty one to fill it, hold a filled one to change it */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EggikuMeShortcutRow(aurora: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val raw by remember { EggikuMeShortcuts.pref() }.collectAsState()
    val slots = remember(raw) { EggikuMeShortcuts.decode(raw) }
    var picking by rememberSaveable { mutableStateOf<Int?>(null) }

    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val basePreferences = remember { Injekt.get<BasePreferences>() }
    val themeMode by uiPreferences.themeMode().collectAsState()
    val amoled by uiPreferences.themeDarkAmoled().collectAsState()
    val blackForced = eggikuGui.look?.trueBlack == true
    val downloadedOnly by basePreferences.downloadedOnly().collectAsState()
    val incognito by basePreferences.incognitoMode().collectAsState()
    val superSaver = rememberSuperSaver()
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        else -> systemDark
    }

    fun isOn(shortcut: EggikuMeShortcuts.Shortcut): Boolean = when (shortcut) {
        EggikuMeShortcuts.Shortcut.DARK -> isDark
        // Some GUIs (Aurora) are true black whatever the setting says
        EggikuMeShortcuts.Shortcut.BLACK -> amoled || blackForced
        EggikuMeShortcuts.Shortcut.OFFLINE -> downloadedOnly
        EggikuMeShortcuts.Shortcut.INCOGNITO -> incognito
        EggikuMeShortcuts.Shortcut.SAVER -> superSaver
        else -> false
    }

    fun run(shortcut: EggikuMeShortcuts.Shortcut) {
        when (shortcut) {
            EggikuMeShortcuts.Shortcut.DARK -> {
                val mode = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
                uiPreferences.themeMode().set(mode)
                setAppCompatDelegateThemeMode(mode)
            }
            EggikuMeShortcuts.Shortcut.BLACK -> {
                if (blackForced) {
                    context.toast(KMR.strings.me_sc_black_forced)
                    return
                }
                uiPreferences.themeDarkAmoled().set(!amoled)
                (context as? Activity)?.let { ActivityCompat.recreate(it) }
            }
            EggikuMeShortcuts.Shortcut.LOOK -> navigator?.push(EggikuLookScreen())
            EggikuMeShortcuts.Shortcut.STUDIO -> navigator?.openThemeCustomizer()
            EggikuMeShortcuts.Shortcut.UPDATE -> {
                val started = LibraryUpdateJob.startNow(context)
                context.toast(if (started) MR.strings.updating_library else MR.strings.update_already_running)
            }
            EggikuMeShortcuts.Shortcut.OFFLINE -> basePreferences.downloadedOnly().set(!downloadedOnly)
            EggikuMeShortcuts.Shortcut.INCOGNITO -> basePreferences.incognitoMode().set(!incognito)
            EggikuMeShortcuts.Shortcut.DOWNLOADS -> navigator?.push(DownloadQueueScreen)
            EggikuMeShortcuts.Shortcut.CATEGORIES -> navigator?.push(CategoryScreen())
            EggikuMeShortcuts.Shortcut.STATS -> navigator?.push(StatsScreen())
            EggikuMeShortcuts.Shortcut.BACKUP -> navigator?.push(CreateBackupScreen())
            EggikuMeShortcuts.Shortcut.APP_UPDATE -> navigator?.push(EggikuUpdateScreen())
            EggikuMeShortcuts.Shortcut.SAVER -> EggikuSuperSaver.set(context as? Activity, !superSaver)
            EggikuMeShortcuts.Shortcut.CACHE -> scope.launch {
                val deleted = runCatching { withIOContext { Injekt.get<ChapterCache>().clear() } }.getOrNull()
                if (deleted != null) {
                    context.toast(context.stringResource(MR.strings.cache_deleted, deleted))
                } else {
                    context.toast(MR.strings.cache_delete_error)
                }
            }
            EggikuMeShortcuts.Shortcut.SETTINGS -> navigator?.push(SettingsScreen())
            EggikuMeShortcuts.Shortcut.TUTORIAL -> navigator?.push(EggikuTutorialScreen())
        }
    }

    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        slots.forEachIndexed { index, shortcut ->
            val shape = RoundedCornerShape(if (aurora) 20.dp else 18.dp)
            val colors = MaterialTheme.colorScheme
            val lit = shortcut != null && shortcut.kind == EggikuMeShortcuts.Kind.SWITCH && isOn(shortcut)
            val dashColor = if (aurora) Color.White.copy(alpha = 0.35f) else colors.outline.copy(alpha = 0.7f)
            val base = Modifier
                .weight(1f)
                .height(if (aurora) 62.dp else 64.dp)
            // Empty: a dashed outline. Filled: a glass button. Switched on: solid
            val styled = when {
                shortcut == null ->
                    base
                        .clip(shape)
                        .drawBehind {
                            val stroke = 1.5.dp.toPx()
                            val radius = (if (aurora) 20.dp else 18.dp).toPx()
                            drawRoundRect(
                                color = dashColor,
                                topLeft = Offset(stroke / 2, stroke / 2),
                                size = Size(size.width - stroke, size.height - stroke),
                                cornerRadius = CornerRadius(radius),
                                style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                            )
                        }
                lit ->
                    base
                        .clip(shape)
                        .background(if (aurora) Color.White else colors.primary)
                aurora -> base.auroraCard(shape, fill = 0.10f)
                else -> base.glassLite(shape)
            }
            val label = if (shortcut == null) stringResource(KMR.strings.me_add) else stringResource(shortcut.short)
            val description = if (shortcut == null) {
                stringResource(KMR.strings.me_add_shortcut)
            } else {
                stringResource(shortcut.long)
            }
            val tint = when {
                lit && aurora -> Color(0xFF14162B)
                lit -> colors.onPrimary
                shortcut == null -> colors.onSurfaceVariant
                aurora -> colors.onSurface
                else -> colors.primary
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = styled
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = description,
                        onClick = {
                            if (shortcut == null) picking = index else run(shortcut)
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            picking = index
                        },
                    )
                    .padding(4.dp),
            ) {
                Icon(
                    imageVector = shortcut?.icon ?: Icons.Outlined.Add,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(if (shortcut == null) 20.dp else 22.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (lit) FontWeight.Bold else FontWeight.SemiBold,
                    color = when {
                        lit -> tint
                        shortcut == null -> colors.onSurfaceVariant
                        else -> colors.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }

    picking?.let { slot ->
        EggikuMeShortcutPicker(
            current = slots.getOrNull(slot),
            used = slots.filterNotNull().toSet(),
            onPick = {
                EggikuMeShortcuts.set(slot, it)
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

/** The sheet for picking what a shortcut button does */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EggikuMeShortcutPicker(
    current: EggikuMeShortcuts.Shortcut?,
    used: Set<EggikuMeShortcuts.Shortcut>,
    onPick: (EggikuMeShortcuts.Shortcut?) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val names = EggikuMeShortcuts.Shortcut.entries.associateWith { stringResource(it.long) }
    val groups = EggikuMeShortcuts.Group.entries.associateWith { stringResource(it.label) }
    val kinds = EggikuMeShortcuts.Kind.entries.associateWith { stringResource(it.label) }
    val options = EggikuMeShortcuts.Shortcut.entries
        .filter { it == current || it !in used }
        .filter { query.isBlank() || names.getValue(it).contains(query.trim(), ignoreCase = true) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(KMR.strings.me_pick_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                text = stringResource(KMR.strings.me_pick_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            // A soft pill search box, as in the mockup
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 14.dp),
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(KMR.strings.me_pick_search),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                var lastGroup: EggikuMeShortcuts.Group? = null
                options.forEach { option ->
                    if (option.group != lastGroup) {
                        lastGroup = option.group
                        item(key = "group:" + option.group.name) {
                            Text(
                                text = groups.getValue(option.group).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 4.dp),
                            )
                        }
                    }
                    item(key = option.key) {
                        Surface(
                            onClick = { onPick(option) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (option == current) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    option.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = names.getValue(option),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = kinds.getValue(option.kind),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (current != null) {
                    TextButton(onClick = { onPick(null) }) {
                        Text(stringResource(KMR.strings.me_pick_remove))
                    }
                }
                Box(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            }
        }
    }
}
// KMK <--
