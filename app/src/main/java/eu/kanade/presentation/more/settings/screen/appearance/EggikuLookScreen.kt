package eu.kanade.presentation.more.settings.screen.appearance

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.ComicAppThemes
import eu.kanade.domain.ui.model.HiddenAppThemes
import eu.kanade.domain.ui.model.MangaAppThemes
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.isMatte
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.settings.screen.appearance.studio.openThemeCustomizer
import eu.kanade.presentation.theme.EggikuGuiApply
import eu.kanade.presentation.theme.EggikuThemePacks
import eu.kanade.presentation.theme.eggikuPreviewColorScheme
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.library.EggikuCategoryLock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.category.interactor.GetCategories
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.EggikuGuiMix
import tachiyomi.presentation.core.components.material.EggikuGuiPart
import tachiyomi.presentation.core.components.material.EggikuMotionLevel
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** Light, dark or pure black, as previewed and applied by the Look screen */
private enum class LookMode { LIGHT, DARK, AMOLED }

/** One series from your library, for the preview */
private data class LookEntry(val manga: Manga, val read: Long, val total: Long)

/** What the preview is drawn from: series you can see in your library, and the sources they come from */
private data class LookSample(val entries: List<LookEntry>, val sources: List<String>) {
    companion object {
        val Empty = LookSample(emptyList(), emptyList())
    }
}

/** Your library minus anything in a hidden or locked category, newest read first */
private suspend fun loadLookSample(): LookSample = withIOContext {
    try {
        val categories = Injekt.get<GetCategories>().await()
        val privateIds = categories.filter { it.hidden || EggikuCategoryLock.isLocked(it.id) }.map { it.id }.toSet()
        val visible = Injekt.get<GetLibraryManga>().await()
            .filter { item -> item.categories.none { it in privateIds } }
            .sortedByDescending { it.lastRead }
        val sourceManager = Injekt.get<SourceManager>()
        LookSample(
            entries = visible.take(SAMPLE_SIZE).map { LookEntry(it.manga, it.readCount, it.totalChapters) },
            sources = visible.asSequence()
                .map { it.manga.source }
                .distinct()
                .mapNotNull { sourceManager.get(it)?.name }
                .take(SAMPLE_SOURCES)
                .toList(),
        )
    } catch (_: Exception) {
        LookSample.Empty
    }
}

private const val SAMPLE_SIZE = 12
private const val SAMPLE_SOURCES = 6

/** The four screens the preview swipes through */
private enum class LookPage(val part: EggikuGuiPart) {
    LIBRARY(EggikuGuiPart.LIBRARY),
    READER(EggikuGuiPart.READER),
    HISTORY(EggikuGuiPart.HISTORY),
    BROWSE(EggikuGuiPart.BROWSE),
}

/** A theme family row on the Look screen */
private data class LookFamily(val title: String, val themes: List<AppTheme>)

/**
 * Eggiku Look screen: GUI and theme picked in one place. A big preview of your real library sits on
 * top (swipe it for the Reader, History and Browse; the arrows change the GUI). Theme rows sit under
 * it, one per family. Tapping a theme only shows it in the preview; "Use" applies the lot.
 */
class EggikuLookScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val prefs = remember { Injekt.get<UiPreferences>() }
        val systemDark = isSystemInDarkTheme()

        val currentGui = remember { prefs.eggikuGui().get() }
        val currentTheme = remember { prefs.appTheme().get() }
        val startMode = remember {
            val amoled = prefs.themeDarkAmoled().get()
            when (prefs.themeMode().get()) {
                ThemeMode.LIGHT -> LookMode.LIGHT
                ThemeMode.DARK -> if (amoled) LookMode.AMOLED else LookMode.DARK
                else -> when {
                    !systemDark -> LookMode.LIGHT
                    amoled -> LookMode.AMOLED
                    else -> LookMode.DARK
                }
            }
        }
        val styles = EggikuGui.styles
        var guiIndex by rememberSaveable { mutableIntStateOf(styles.indexOf(currentGui).coerceAtLeast(0)) }
        // Mix: a GUI per part of the app, off until you turn it on
        val startMixOn = remember { prefs.eggikuGuiMixOn().get() }
        val startMix = remember { EggikuGuiMix.decode(prefs.eggikuGuiMixRaw().get(), currentGui) }
        var mixOn by rememberSaveable { mutableStateOf(startMixOn) }
        var mixRaw by rememberSaveable { mutableStateOf(startMix.encode()) }
        val mix = EggikuGuiMix.decode(mixRaw, currentGui)
        var themeName by rememberSaveable { mutableStateOf(currentTheme.name) }
        var mode by rememberSaveable { mutableStateOf(startMode) }
        var matteOnly by rememberSaveable { mutableStateOf(false) }
        var animatedOnly by rememberSaveable { mutableStateOf(false) }
        val favorites by remember { prefs.favoriteThemes() }.collectAsState()
        val recents by remember { prefs.recentThemes() }.collectAsState()
        val level by remember { prefs.eggikuMotionLevel() }.collectAsState()
        val sample by produceState(LookSample.Empty) { value = loadLookSample() }

        val gui = styles[guiIndex]
        val theme = AppTheme.entries.firstOrNull { it.name == themeName } ?: currentTheme
        val mixChanged = mixOn != startMixOn || (mixOn && mix != startMix)
        val changed = gui != currentGui || theme != currentTheme || mode != startMode || mixChanged
        fun guiFor(page: LookPage): EggikuGui = if (!mixOn) {
            gui
        } else {
            mix[page.part]
        }
        fun cycle(page: LookPage, step: Int) {
            if (mixOn) {
                val now = styles.indexOf(mix[page.part]).coerceAtLeast(0)
                mixRaw = mix.with(page.part, styles[(now + step + styles.size) % styles.size]).encode()
            } else {
                guiIndex = (guiIndex + step + styles.size) % styles.size
            }
        }

        // Opening the Look screen counts as having been asked, for updates and new users alike
        LaunchedEffect(Unit) {
            prefs.eggikuLookShown().set(true)
            prefs.eggikuGuiAsked().set(true)
        }

        var query by rememberSaveable { mutableStateOf("") }
        val titles = AppTheme.entries.associateWith { t -> t.titleRes?.let { stringResource(it) } ?: t.name }
        val families = run {
            val all = AppTheme.entries
                .filter { it.titleRes != null && prefs.isThemeAvailable(it) }
                .filter { !matteOnly || it.isMatte }
                .filter { !animatedOnly || it.isAnimated() }
                // Search: by name, or by colour words like "red" or "matte"
                .filter { lookMatches(context, it, titles[it].orEmpty(), query) }
            val recentList = recents.split(',').mapNotNull { name -> all.firstOrNull { it.name == name } }
            val starred = all.filter { it.name in favorites }
            listOf(
                LookFamily(stringResource(KMR.strings.theme_mood_favorites), (starred + recentList).distinct()),
                LookFamily(
                    stringResource(KMR.strings.look_family_core),
                    all.filter {
                        !it.isMatte && it !in ComicAppThemes && it !in MangaAppThemes && it !in HiddenAppThemes
                    },
                ),
                LookFamily(stringResource(KMR.strings.theme_mood_matte), all.filter { it.isMatte }),
                LookFamily(stringResource(KMR.strings.look_family_comic), all.filter { it in ComicAppThemes }),
                LookFamily(stringResource(KMR.strings.look_family_manga), all.filter { it in MangaAppThemes }),
                LookFamily(stringResource(KMR.strings.look_family_hidden), all.filter { it in HiddenAppThemes }),
            ).filter { it.themes.isNotEmpty() }
        }

        fun use() {
            prefs.rememberRecentTheme(theme)
            if (mode != startMode) {
                prefs.themeMode().set(if (mode == LookMode.LIGHT) ThemeMode.LIGHT else ThemeMode.DARK)
                prefs.themeDarkAmoled().set(mode == LookMode.AMOLED)
            }
            if (theme != currentTheme) {
                prefs.appTheme().set(theme)
                EggikuThemePacks.apply(context, theme)
            }
            if (mixChanged) {
                EggikuGuiApply.pickMix(mixOn, mix, gui)
            } else if (gui != currentGui) {
                EggikuGuiApply.pick(gui)
            }
            EggikuGuiApply.restart(context as? Activity)
        }

        fun toggleStar(target: AppTheme) {
            val now = prefs.favoriteThemes().get()
            prefs.favoriteThemes().set(if (target.name in now) now - target.name else now + target.name)
        }

        val preview: @Composable (Modifier, Boolean) -> Unit = { modifier, wide ->
            LookPreviewPane(
                guiFor = ::guiFor,
                mixOn = mixOn,
                theme = theme,
                mode = mode,
                sample = sample,
                changed = changed,
                onPrevious = { cycle(it, -1) },
                onNext = { cycle(it, 1) },
                onUse = ::use,
                wide = wide,
                modifier = modifier,
            )
        }
        val controls: @Composable () -> Unit = {
            LookControls(
                query = query,
                onQuery = { query = it },
                mode = mode,
                onMode = { mode = it },
                matteOnly = matteOnly,
                onMatte = { matteOnly = it },
                animatedOnly = animatedOnly,
                onAnimated = { animatedOnly = it },
            )
        }
        val familyRow: @Composable (LookFamily) -> Unit = { family ->
            LookFamilyRow(
                family = family,
                selected = theme,
                current = currentTheme,
                starred = favorites,
                dark = mode != LookMode.LIGHT,
                amoled = mode == LookMode.AMOLED,
                onPick = { themeName = it.name },
                onStar = ::toggleStar,
            )
        }
        val motion: @Composable () -> Unit = {
            LookMotionRow(level = level, onLevel = { prefs.eggikuMotionLevel().set(it) })
        }
        val mixRows: @Composable () -> Unit = {
            LookMixRows(
                mixOn = mixOn,
                onMixOn = { on ->
                    // The first time, every part starts on the GUI you're looking at
                    if (on && !startMixOn && mixRaw == startMix.encode()) mixRaw = EggikuGuiMix.all(gui).encode()
                    mixOn = on
                },
                mix = mix,
                styles = styles,
                onPick = { part, picked -> mixRaw = mix.with(part, picked).encode() },
            )
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.look_title),
                    navigateUp = navigator::pop,
                    actions = {
                        AppBarActions(
                            persistentListOf(
                                AppBar.Action(
                                    title = stringResource(KMR.strings.theme_studio_make_your_own),
                                    icon = Icons.Outlined.Palette,
                                    onClick = { navigator.openThemeCustomizer() },
                                ),
                            ),
                        )
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
            ) {
                if (maxWidth >= 600.dp) {
                    // Unfolded: the preview on the left, theme rows on the right
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(0.5f)
                                .fillMaxHeight()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            preview(Modifier.fillMaxHeight(), true)
                        }
                        LazyColumn(
                            modifier = Modifier
                                .weight(0.5f)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            item { mixRows() }
                            item { controls() }
                            items(families, key = { it.title }) { familyRow(it) }
                            item { motion() }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item { preview(Modifier.fillMaxWidth().padding(top = 8.dp), false) }
                        item { mixRows() }
                        item { controls() }
                        items(families, key = { it.title }) { familyRow(it) }
                        item { motion() }
                    }
                }
            }
        }
    }
}

/** Themes with a moving effect or a painted wallpaper */
private fun AppTheme.isAnimated(): Boolean = EggikuEffect.entries.any { it.name == name } || this in ComicAppThemes

@Composable
private fun guiTitle(gui: EggikuGui): String = gui.title()

/** The big preview: arrows for the GUI, a swipeable phone, dots, names and Use */
@Composable
private fun LookPreviewPane(
    guiFor: (LookPage) -> EggikuGui,
    mixOn: Boolean,
    theme: AppTheme,
    mode: LookMode,
    sample: LookSample,
    changed: Boolean,
    onPrevious: (LookPage) -> Unit,
    onNext: (LookPage) -> Unit,
    onUse: () -> Unit,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = remember(theme, mode) {
        eggikuPreviewColorScheme(context, theme, mode != LookMode.LIGHT, mode == LookMode.AMOLED)
    }
    val pager = rememberPagerState { LookPage.entries.size }
    val scope = rememberCoroutineScope()
    val currentPage = LookPage.entries[pager.currentPage]
    val gui = guiFor(currentPage)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = if (wide) Modifier.weight(1f, fill = false) else Modifier,
        ) {
            FilledTonalIconButton(onClick = { onPrevious(currentPage) }) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(KMR.strings.gui_previous))
            }
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 280.dp)
                    .aspectRatio(PHONE_W / PHONE_H, matchHeightConstraintsFirst = wide),
            ) {
                val k = maxWidth.value / PHONE_W
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .requiredSize(PHONE_W.dp, PHONE_H.dp)
                                .graphicsLayer {
                                    scaleX = k
                                    scaleY = k
                                },
                        ) {
                            MaterialTheme(colorScheme = scheme) {
                                // KMK -->
                                LookFinish(theme = theme, animate = true) {
                                    LookPhone(
                                        gui = guiFor(LookPage.entries[page]),
                                        page = LookPage.entries[page],
                                        sample = sample,
                                        scheme = scheme,
                                        backdrop = { LookThemeLayers(theme, scheme) },
                                    )
                                }
                                // KMK <--
                            }
                        }
                    }
                }
            }
            FilledTonalIconButton(onClick = { onNext(currentPage) }) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(KMR.strings.gui_next))
            }
        }
        // Which screen you're on; tap a dot to jump there
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
            LookPage.entries.forEachIndexed { i, _ ->
                val width by animateDpAsState(if (pager.currentPage == i) 18.dp else 6.dp, label = "lookDot")
                Box(
                    Modifier
                        .size(width, 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (pager.currentPage == i) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                            },
                        )
                        .clickable { scope.launch { pager.animateScrollToPage(i) } },
                )
            }
        }
        Text(
            text = stringResource(
                when (LookPage.entries[pager.currentPage]) {
                    LookPage.LIBRARY -> MR.strings.label_library
                    LookPage.READER -> KMR.strings.look_page_reader
                    LookPage.HISTORY -> MR.strings.label_recent_manga
                    LookPage.BROWSE -> MR.strings.browse
                },
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = stringResource(
                KMR.strings.look_pick_summary,
                if (mixOn) stringResource(KMR.strings.look_mix_name) + " · " + guiTitle(gui) else guiTitle(gui),
                theme.titleRes?.let { stringResource(it) } ?: theme.name,
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp, start = 16.dp, end = 16.dp),
        )
        Text(
            text = if (mixOn) stringResource(KMR.strings.look_mix_arrows_hint) else gui.description(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
        )
        if (changed) {
            Button(onClick = onUse, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(KMR.strings.theme_picker_use), fontWeight = FontWeight.Bold)
            }
        } else {
            OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(KMR.strings.look_in_use))
            }
        }
    }
}

private const val PHONE_W = 300f
private const val PHONE_H = 560f

/** Mode chips (preview and apply) and the two filters */
@Composable
private fun LookControls(
    query: String,
    onQuery: (String) -> Unit,
    mode: LookMode,
    onMode: (LookMode) -> Unit,
    matteOnly: Boolean,
    onMatte: (Boolean) -> Unit,
    animatedOnly: Boolean,
    onAnimated: (Boolean) -> Unit,
) = Column {
    // Search themes by name or colour
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        placeholder = { Text(stringResource(KMR.strings.look_search_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(MR.strings.action_reset))
                }
            }
        },
        shape = CircleShape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
    )
    Text(
        text = stringResource(KMR.strings.look_star_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(LookMode.entries) { option ->
            FilterChip(
                selected = mode == option,
                onClick = { onMode(option) },
                label = {
                    Text(
                        stringResource(
                            when (option) {
                                LookMode.LIGHT -> KMR.strings.look_mode_light
                                LookMode.DARK -> KMR.strings.look_mode_dark
                                LookMode.AMOLED -> KMR.strings.look_mode_amoled
                            },
                        ),
                    )
                },
            )
        }
        item {
            FilterChip(
                selected = matteOnly,
                onClick = { onMatte(!matteOnly) },
                label = { Text(stringResource(KMR.strings.theme_mood_matte)) },
            )
        }
        item {
            FilterChip(
                selected = animatedOnly,
                onClick = { onAnimated(!animatedOnly) },
                label = { Text(stringResource(KMR.strings.look_filter_animated)) },
            )
        }
    }
}

/** One family of themes, swiped sideways. Tap shows it in the preview; hold stars it */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LookFamilyRow(
    family: LookFamily,
    selected: AppTheme,
    current: AppTheme,
    starred: Set<String>,
    dark: Boolean,
    amoled: Boolean,
    onPick: (AppTheme) -> Unit,
    onStar: (AppTheme) -> Unit,
) {
    val context = LocalContext.current
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Text(
                text = family.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = family.themes.size.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(family.themes, key = { it.name }) { theme ->
                val scheme = remember(theme, dark, amoled) { eggikuPreviewColorScheme(context, theme, dark, amoled) }
                val isSelected = theme == selected
                val ring = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    theme == current -> MaterialTheme.colorScheme.outline
                    else -> Color.Transparent
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(74.dp)
                        .combinedClickable(onClick = { onPick(theme) }, onLongClick = { onStar(theme) }),
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .border(if (isSelected) 3.dp else 1.5.dp, ring, RoundedCornerShape(18.dp))
                            .padding(4.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    ) {
                        // KMK -->
                        // A tiny Library in the theme's real finish; only the picked one moves
                        LookMiniScreen(theme = theme, scheme = scheme, animate = isSelected)
                        // KMK <--
                        if (theme.name in starred) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = stringResource(KMR.strings.theme_favorite),
                                tint = Color(0xFFFFC94A),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(14.dp),
                            )
                        }
                    }
                    Text(
                        text = theme.titleRes?.let { stringResource(it) } ?: theme.name,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

/** Mix: one switch, and when it's on a GUI for each part of the app */
@Composable
private fun LookMixRows(
    mixOn: Boolean,
    onMixOn: (Boolean) -> Unit,
    mix: EggikuGuiMix,
    styles: List<EggikuGui>,
    onPick: (EggikuGuiPart, EggikuGui) -> Unit,
) = Column(modifier = Modifier.padding(horizontal = 16.dp)) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onMixOn(!mixOn) }
            .padding(vertical = 4.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(KMR.strings.look_mix),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(KMR.strings.look_mix_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = mixOn, onCheckedChange = onMixOn)
    }
    AnimatedVisibility(visible = mixOn) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
            EggikuGuiPart.entries.forEach { part ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(
                            when (part) {
                                EggikuGuiPart.LIBRARY -> MR.strings.label_library
                                EggikuGuiPart.BROWSE -> MR.strings.browse
                                EggikuGuiPart.HISTORY -> MR.strings.label_recent_manga
                                EggikuGuiPart.TITLE -> KMR.strings.look_part_title
                                EggikuGuiPart.READER -> KMR.strings.look_page_reader
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.width(84.dp),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(styles) { option ->
                            FilterChip(
                                selected = mix[part] == option,
                                onClick = { onPick(part, option) },
                                label = { Text(guiTitle(option), maxLines = 1) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Motion: Full, Calm or Off */
@Composable
private fun LookMotionRow(level: EggikuMotionLevel, onLevel: (EggikuMotionLevel) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            text = stringResource(KMR.strings.look_motion),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            EggikuMotionLevel.entries.forEach { option ->
                FilterChip(
                    selected = level == option,
                    onClick = { onLevel(option) },
                    label = {
                        Text(
                            stringResource(
                                when (option) {
                                    EggikuMotionLevel.FULL -> KMR.strings.look_motion_full
                                    EggikuMotionLevel.CALM -> KMR.strings.look_motion_calm
                                    EggikuMotionLevel.OFF -> KMR.strings.look_motion_off
                                },
                            ),
                        )
                    },
                )
            }
        }
        Text(
            text = stringResource(KMR.strings.look_motion_summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// The phone: each GUI's Library, Reader, History and Browse, drawn at 300 x 560 and scaled to fit
// ---------------------------------------------------------------------------------------------

/** How a GUI draws its pieces in the preview */
private data class LookStyle(
    val radius: Dp,
    val floatingBar: Boolean,
    val clouds: Boolean,
)

private fun EggikuGui.lookStyle(): LookStyle = when (this) {
    EggikuGui.FLOATING_ISLANDS -> LookStyle(radius = 18.dp, floatingBar = true, clouds = false)
    EggikuGui.AURORA -> LookStyle(radius = 16.dp, floatingBar = true, clouds = true)
    EggikuGui.CUSTOM -> LookStyle(radius = 8.dp, floatingBar = false, clouds = false)
}

@Composable
private fun LookPhone(
    gui: EggikuGui,
    page: LookPage,
    sample: LookSample,
    scheme: ColorScheme,
    backdrop: @Composable () -> Unit,
) {
    val style = gui.lookStyle()
    Box(modifier = Modifier.fillMaxSize()) {
        // KMK -->
        backdrop()
        // KMK <--
        if (style.clouds) AuroraClouds(scheme)
        when (page) {
            LookPage.LIBRARY -> when (gui) {
                EggikuGui.AURORA -> AuroraLibrary(sample, scheme)
                EggikuGui.FLOATING_ISLANDS -> IslandsLibrary(sample, scheme, style)
                EggikuGui.CUSTOM -> ClassicLibrary(sample, scheme, style)
            }
            LookPage.READER -> LookReader(gui, sample, scheme, style)
            LookPage.HISTORY -> LookHistory(gui, sample, scheme, style)
            LookPage.BROWSE -> LookBrowse(gui, sample, scheme, style)
        }
        if (page != LookPage.READER) LookTabBar(page, scheme, style, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun AuroraClouds(scheme: ColorScheme) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(scheme.primary.copy(alpha = 0.35f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(60f, 80f),
                    radius = 520f,
                ),
            )
            .background(
                Brush.radialGradient(
                    listOf(scheme.tertiary.copy(alpha = 0.3f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(820f, 900f),
                    radius = 640f,
                ),
            ),
    )
}

/** A series' cover, or a tinted block when the library is empty */
@Composable
private fun LookCover(entry: LookEntry?, index: Int, scheme: ColorScheme, modifier: Modifier, radius: Dp) {
    if (entry != null) {
        MangaCover.Book(
            data = entry.manga.asMangaCover(),
            modifier = modifier,
            shape = RoundedCornerShape(radius),
        )
    } else {
        val tint = listOf(scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer)[index % 3]
        Box(
            modifier
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(radius))
                .background(tint),
        )
    }
}

private fun LookSample.entry(i: Int): LookEntry? = entries.getOrNull(i)

@Composable
private fun LookTitle(text: String, scheme: ColorScheme, size: Int = 20) {
    Text(
        text = text,
        color = scheme.onBackground,
        fontSize = size.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

@Composable
private fun entryTitle(sample: LookSample, i: Int): String =
    sample.entry(i)?.manga?.title ?: stringResource(KMR.strings.look_sample_series, i + 1)

@Composable
private fun ClassicLibrary(sample: LookSample, scheme: ColorScheme, style: LookStyle) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.surfaceContainer)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(Modifier.weight(1f)) { LookTitle(stringResource(MR.strings.label_library), scheme) }
            Icon(Icons.Outlined.Search, contentDescription = null, tint = scheme.onSurface)
        }
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in 0 until 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (col in 0 until 3) {
                        val i = row * 3 + col
                        Column(modifier = Modifier.weight(1f)) {
                            LookCover(sample.entry(i), i, scheme, Modifier.fillMaxWidth(), style.radius)
                            Text(
                                text = entryTitle(sample, i),
                                color = scheme.onBackground,
                                fontSize = 10.sp,
                                maxLines = 2,
                                lineHeight = 12.sp,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandsLibrary(sample: LookSample, scheme: ColorScheme, style: LookStyle) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { LookTitle(stringResource(MR.strings.label_library), scheme, 24) }
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Search, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(18.dp)) }
        }
        // Category pills
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(scheme.primary, scheme.surfaceContainerHigh, scheme.surfaceContainerHigh).forEachIndexed { i, c ->
                Box(
                    Modifier
                        .size(if (i == 0) 64.dp else 52.dp, 22.dp)
                        .clip(CircleShape)
                        .background(c),
                )
            }
        }
        for (row in 0 until 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0 until 2) {
                    val i = row * 2 + col
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(style.radius))
                            .background(scheme.surfaceContainerHigh.copy(alpha = 0.85f))
                            .padding(6.dp),
                    ) {
                        LookCover(sample.entry(i), i, scheme, Modifier.fillMaxWidth(), style.radius - 6.dp)
                        Text(
                            text = entryTitle(sample, i),
                            color = scheme.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                        )
                        sample.entry(i)?.let { e ->
                            Text(
                                text = stringResource(KMR.strings.look_sample_progress, e.read, e.total),
                                color = scheme.onSurfaceVariant,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(start = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuroraLibrary(sample: LookSample, scheme: ColorScheme) {
    Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(horizontal = 14.dp)) { LookTitle(stringResource(MR.strings.label_library), scheme, 24) }
        // The series you're reading, big
        Box(
            modifier = Modifier
                .padding(horizontal = 14.dp)
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(20.dp)),
        ) {
            val first = sample.entry(0)
            if (first != null) {
                MangaCover.Book(
                    data = first.manga.asMangaCover(),
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(20.dp),
                )
            } else {
                Box(Modifier.fillMaxSize().background(scheme.primaryContainer))
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)))),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
            ) {
                Text(
                    text = stringResource(KMR.strings.look_continue),
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                )
                Text(
                    text = entryTitle(sample, 0),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Shelves of covers
        for (shelf in 0 until 2) {
            Text(
                text = stringResource(if (shelf == 0) KMR.strings.look_shelf_reading else KMR.strings.look_shelf_more),
                color = scheme.onBackground,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.offset(x = 14.dp),
            ) {
                for (col in 0 until 4) {
                    val i = 1 + shelf * 4 + col
                    LookCover(sample.entry(i), i, scheme, Modifier.width(72.dp), 12.dp)
                }
            }
        }
    }
}

@Composable
private fun LookReader(gui: EggikuGui, sample: LookSample, scheme: ColorScheme, style: LookStyle) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // A page: the series you're reading, or plain panels
        val first = sample.entry(0)
        if (first != null) {
            MangaCover.Book(
                data = first.manga.asMangaCover(),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 40.dp),
                shape = RoundedCornerShape(0.dp),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 48.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.fillMaxWidth().weight(2f).background(Color(0xFF2B2B2B)))
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF3A3A3A)))
                    Box(Modifier.weight(1f).fillMaxHeight().background(Color(0xFF2B2B2B)))
                }
                Box(Modifier.fillMaxWidth().weight(2f).background(Color(0xFF333333)))
            }
        }
        val title = entryTitle(sample, 0)
        when (gui) {
            EggikuGui.CUSTOM -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(scheme.surfaceContainer)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(title, color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(scheme.surfaceContainer)
                        .padding(12.dp),
                ) {
                    ReaderSlider(scheme)
                    ReaderButtons(scheme, Modifier.padding(top = 10.dp))
                }
            }
            EggikuGui.FLOATING_ISLANDS -> {
                Box(
                    modifier = Modifier
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHigh.copy(alpha = 0.9f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(title, color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(style.radius + 6.dp))
                        .background(scheme.surfaceContainerHigh.copy(alpha = 0.9f))
                        .padding(12.dp),
                ) {
                    ReaderSlider(scheme)
                    ReaderButtons(scheme, Modifier.padding(top = 10.dp))
                }
            }
            EggikuGui.AURORA -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, scheme.background.copy(alpha = 0.92f), scheme.background),
                            ),
                        )
                        .padding(start = 14.dp, end = 14.dp, top = 40.dp, bottom = 14.dp),
                ) {
                    Text(title, color = scheme.onBackground, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        text = stringResource(KMR.strings.look_sample_chapter, (first?.read ?: 11L) + 1),
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.sp,
                    )
                    ReaderSlider(scheme, Modifier.padding(top = 10.dp))
                    ReaderButtons(scheme, Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun ReaderSlider(scheme: ColorScheme, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(scheme.onSurface.copy(alpha = 0.2f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(0.4f)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(scheme.primary),
        )
    }
}

@Composable
private fun ReaderButtons(scheme: ColorScheme, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        repeat(5) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurface.copy(alpha = if (it == 2) 0.45f else 0.2f)),
            )
        }
    }
}

@Composable
private fun LookHistory(gui: EggikuGui, sample: LookSample, scheme: ColorScheme, style: LookStyle) {
    Column(
        modifier = Modifier.padding(top = if (gui == EggikuGui.CUSTOM) 0.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (gui == EggikuGui.CUSTOM) 0.dp else 8.dp),
    ) {
        if (gui == EggikuGui.CUSTOM) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainer)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) { LookTitle(stringResource(MR.strings.label_recent_manga), scheme) }
        } else {
            Box(Modifier.padding(horizontal = 14.dp)) {
                LookTitle(stringResource(MR.strings.label_recent_manga), scheme, 24)
            }
        }
        for (i in 0 until 6) {
            val rowModifier = when (gui) {
                EggikuGui.CUSTOM -> Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                else ->
                    Modifier
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(style.radius))
                        .background(scheme.surfaceContainerHigh.copy(alpha = if (style.clouds) 0.7f else 0.9f))
                        .padding(8.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = rowModifier.fillMaxWidth()) {
                LookCover(sample.entry(i), i, scheme, Modifier.width(38.dp), (style.radius / 2))
                Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(
                        text = entryTitle(sample, i),
                        color = scheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(KMR.strings.look_sample_chapter, sample.entry(i)?.read ?: (i + 3L)),
                        color = scheme.onSurfaceVariant,
                        fontSize = 10.sp,
                    )
                }
            }
            if (gui == EggikuGui.CUSTOM) HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun LookBrowse(gui: EggikuGui, sample: LookSample, scheme: ColorScheme, style: LookStyle) {
    val sources = sample.sources.ifEmpty {
        List(5) { stringResource(KMR.strings.look_sample_source, it + 1) }
    }
    Column(
        modifier = Modifier.padding(top = if (gui == EggikuGui.CUSTOM) 0.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (gui == EggikuGui.CUSTOM) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainer)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) { LookTitle(stringResource(MR.strings.browse), scheme) }
        } else {
            Box(Modifier.padding(horizontal = 14.dp)) { LookTitle(stringResource(MR.strings.browse), scheme, 24) }
            // Search across everything
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.9f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(90.dp, 8.dp).clip(CircleShape).background(scheme.onSurfaceVariant.copy(alpha = 0.3f)))
            }
        }
        if (gui == EggikuGui.AURORA) {
            // Sources as round tiles over the clouds, then a shelf of what's popular
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 14.dp),
            ) {
                sources.take(4).forEachIndexed { i, name ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp)) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(listOf(scheme.primary, scheme.secondary, scheme.tertiary)[i % 3]),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(name.take(1), color = scheme.onPrimary, fontWeight = FontWeight.Bold)
                        }
                        Text(name, color = scheme.onBackground, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Text(
                text = stringResource(KMR.strings.look_shelf_popular),
                color = scheme.onBackground,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.offset(x = 14.dp)) {
                for (i in 4 until 8) LookCover(sample.entry(i), i, scheme, Modifier.width(72.dp), 12.dp)
            }
        } else {
            sources.forEachIndexed { i, name ->
                val rowModifier = if (gui == EggikuGui.CUSTOM) {
                    Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                } else {
                    Modifier
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(style.radius))
                        .background(scheme.surfaceContainerHigh.copy(alpha = 0.9f))
                        .padding(10.dp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = rowModifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(style.radius / 2))
                            .background(listOf(scheme.primary, scheme.secondary, scheme.tertiary)[i % 3]),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(name.take(1), color = scheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Text(
                        text = name,
                        color = scheme.onSurface,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LookTabBar(page: LookPage, scheme: ColorScheme, style: LookStyle, modifier: Modifier) {
    val tabs: List<Pair<ImageVector, LookPage?>> = listOf(
        Icons.Outlined.CollectionsBookmark to LookPage.LIBRARY,
        Icons.Outlined.NewReleases to null,
        Icons.Outlined.History to LookPage.HISTORY,
        Icons.Outlined.Explore to LookPage.BROWSE,
        Icons.Outlined.MoreHoriz to null,
    )
    val barModifier = if (style.floatingBar) {
        modifier
            .padding(12.dp)
            .fillMaxWidth()
            // KMK -->
            .glass(CircleShape, tint = scheme.surfaceContainerHighest)
            // KMK <--
            .padding(vertical = 10.dp)
    } else {
        modifier
            .fillMaxWidth()
            // KMK -->
            .glass(RectangleShape, outlined = false, tint = scheme.surfaceContainer)
            // KMK <--
            .padding(vertical = 12.dp)
    }
    Row(modifier = barModifier, horizontalArrangement = Arrangement.SpaceEvenly) {
        tabs.forEach { (icon, target) ->
            val on = target == page
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(if (on) scheme.secondaryContainer else Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Colour words the theme search understands, as hue ranges (degrees) of the theme's main colour */
private val LookColorWords: Map<String, List<ClosedFloatingPointRange<Float>>> = mapOf(
    "red" to listOf(0f..15f, 340f..360f),
    "orange" to listOf(15f..45f),
    "brown" to listOf(15f..45f),
    "yellow" to listOf(45f..70f),
    "gold" to listOf(40f..60f),
    "green" to listOf(70f..160f),
    "teal" to listOf(160f..200f),
    "cyan" to listOf(170f..200f),
    "blue" to listOf(200f..255f),
    "navy" to listOf(200f..255f),
    "purple" to listOf(255f..290f),
    "violet" to listOf(255f..290f),
    "pink" to listOf(290f..340f),
)

/** True when [theme] matches the search: its name, its kind (matte, comic, hidden, animated) or its colour */
private fun lookMatches(context: android.content.Context, theme: AppTheme, title: String, query: String): Boolean {
    val words = query.trim().lowercase().split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return true
    val name = title.lowercase()
    return words.all { word ->
        when {
            word in name -> true
            word == "matte" -> theme.isMatte
            word == "comic" || word == "hero" -> theme in ComicAppThemes
            word == "manga" || word == "manhwa" -> theme in MangaAppThemes
            word == "hidden" -> theme in HiddenAppThemes
            word == "animated" -> theme.isAnimated()
            word == "black" || word == "white" || word == "grey" || word == "gray" || word == "mono" ->
                lookHsv(context, theme)[1] < 0.18f
            else -> LookColorWords.entries.any { (key, ranges) ->
                key.startsWith(word) && word.length >= 3 && run {
                    val hsv = lookHsv(context, theme)
                    hsv[1] >= 0.18f && ranges.any { hsv[0] in it }
                }
            }
        }
    }
}

private fun lookHsv(context: android.content.Context, theme: AppTheme): FloatArray {
    val primary = eggikuPreviewColorScheme(context, theme, isDark = true, isAmoled = false).primary
    return FloatArray(3).also { android.graphics.Color.colorToHSV(primary.toArgb(), it) }
}
// KMK <--
