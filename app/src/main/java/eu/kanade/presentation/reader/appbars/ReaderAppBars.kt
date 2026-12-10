package eu.kanade.presentation.reader.appbars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.AvTimer
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.reader.components.ChapterNavigator
import eu.kanade.presentation.reader.music.EggikuReaderMusic
import eu.kanade.presentation.reader.music.EggikuReaderMusicPlayer
import eu.kanade.presentation.reader.music.playerOnScreen
import eu.kanade.presentation.reader.music.rememberEggikuReaderMusicState
import eu.kanade.tachiyomi.data.music.EggikuAudioOutput
import eu.kanade.tachiyomi.data.music.EggikuMusicPreferences
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.ImmutableSet
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.EggikuReaderMenuMotion
import tachiyomi.presentation.core.components.material.GlassDefaults
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.LocalGlassEnabled
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/** Which side of the screen a reader bar sits on */
private enum class BarEdge { TOP, BOTTOM, START, END }

/** The reader menu coming in, as picked under Motion > Reader menu */
@Composable
private fun readerBarEnter(edge: BarEdge): EnterTransition {
    val motion = LocalEggikuMotion.current
    val fade = fadeIn(motion.tween(150))
    if (motion.still) return EnterTransition.None
    if (motion.reduceMotion) return fade
    return when (motion.readerMenu) {
        EggikuReaderMenuMotion.FADE -> fade
        EggikuReaderMenuMotion.SLIDE -> slideIn(motion.tween(200)) { edge.offset(it, 1f) } + fade
        // Drifts in a little way with a soft settle
        EggikuReaderMenuMotion.FLOAT -> slideIn(motion.spring(Spring.StiffnessLow)) { edge.offset(it, 0.25f) } +
            scaleIn(motion.spring(Spring.StiffnessLow), initialScale = 0.94f) + fade
    }
}

/** The reader menu going away, as picked under Motion > Reader menu */
@Composable
private fun readerBarExit(edge: BarEdge): ExitTransition {
    val motion = LocalEggikuMotion.current
    val fade = fadeOut(motion.tween(150))
    if (motion.still) return ExitTransition.None
    if (motion.reduceMotion) return fade
    return when (motion.readerMenu) {
        EggikuReaderMenuMotion.FADE -> fade
        EggikuReaderMenuMotion.SLIDE -> slideOut(motion.tween(200)) { edge.offset(it, 1f) } + fade
        EggikuReaderMenuMotion.FLOAT -> slideOut(motion.tween(180)) { edge.offset(it, 0.25f) } +
            scaleOut(motion.tween(180), targetScale = 0.94f) + fade
    }
}

private fun BarEdge.offset(size: IntSize, part: Float): IntOffset = when (this) {
    BarEdge.TOP -> IntOffset(0, -(size.height * part).toInt())
    BarEdge.BOTTOM -> IntOffset(0, (size.height * part).toInt())
    BarEdge.START -> IntOffset(-(size.width * part).toInt(), 0)
    BarEdge.END -> IntOffset((size.width * part).toInt(), 0)
}
// KMK <--

// SY -->
enum class NavBarType {
    VerticalRight,
    VerticalLeft,
    Bottom,
}
// SY <--

@Composable
fun ReaderAppBars(
    visible: Boolean,

    mangaTitle: String?,
    chapterTitle: String?,
    navigateUp: () -> Unit,
    onClickTopAppBar: () -> Unit,
    bookmarked: Boolean,
    onToggleBookmarked: () -> Unit,
    onOpenInWebView: (() -> Unit)?,
    onOpenInBrowser: (() -> Unit)?,
    onShare: (() -> Unit)?,

    viewer: Viewer?,
    onNextChapter: () -> Unit,
    enabledNext: Boolean,
    onPreviousChapter: () -> Unit,
    enabledPrevious: Boolean,
    currentPage: Int,
    totalPages: Int,
    // KMK -->
    eggikuMinutesLeft: Int? = null,
    eggTimerActive: Boolean = false,
    onClickEggTimer: (() -> Unit)? = null,
    tiltActive: Boolean = false,
    onClickTilt: (() -> Unit)? = null,
    autoScrollActive: Boolean = false,
    onClickAutoScroll: (() -> Unit)? = null,
    guidedActive: Boolean = false,
    onClickGuided: (() -> Unit)? = null,
    translateActive: Boolean = false,
    onClickTranslate: (() -> Unit)? = null,
    // KMK <--
    onPageIndexChange: (Int) -> Unit,

    readingMode: ReadingMode,
    onClickReadingMode: () -> Unit,
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    cropEnabled: Boolean,
    onClickCropBorder: () -> Unit,
    onClickSettings: () -> Unit,
    // SY -->
    isExhToolsVisible: Boolean,
    onSetExhUtilsVisibility: (Boolean) -> Unit,
    isAutoScroll: Boolean,
    isAutoScrollEnabled: Boolean,
    onToggleAutoscroll: (Boolean) -> Unit,
    autoScrollFrequency: String,
    onSetAutoScrollFrequency: (String) -> Unit,
    onClickAutoScrollHelp: () -> Unit,
    onClickRetryAll: () -> Unit,
    onClickRetryAllHelp: () -> Unit,
    onClickBoostPage: () -> Unit,
    onClickBoostPageHelp: () -> Unit,
    navBarType: NavBarType,
    currentPageText: String,
    enabledButtons: ImmutableSet<String>,
    currentReadingMode: ReadingMode,
    dualPageSplitEnabled: Boolean,
    doublePages: Boolean,
    onClickChapterList: () -> Unit,
    onClickPageLayout: () -> Unit,
    onClickShiftPage: () -> Unit,
    // SY <--
    // KMK -->
    mangaId: Long? = null,
    chapterId: Long? = null,
    /** The current chapter's pages, for the Aurora and Floating Islands page grid */
    pages: () -> List<ReaderPage> = { emptyList() },
    // KMK <--
) {
    // KMK -->
    val musicState = rememberEggikuReaderMusicState()
    val musicContext = LocalContext.current
    val musicScope = rememberCoroutineScope()
    // The music button hides while the mini player is already on screen
    val musicPlayerOnScreen = musicState.playerOnScreen()
    val audioOutputButton by remember { Injekt.get<EggikuMusicPreferences>().audioOutputButton() }.collectAsState()
    // KMK <--
    val isRtl = viewer is R2LPagerViewer
    // KMK -->
    val glass = LocalGlassEnabled.current
    // KMK <--
    val backgroundColor = MaterialTheme.colorScheme
        .surfaceColorAtElevation(3.dp)
        .copy(alpha = if (isSystemInDarkTheme()) 0.9f else 0.95f)

    // KMK -->
    val oneHandMode by remember { Injekt.get<ReaderPreferences>().eggikuOneHandMode() }.collectAsState()
    // One-hand mode moves the title bar and the chapter slider down to the bottom, in thumb reach
    val effectiveNavBarType = if (oneHandMode) NavBarType.Bottom else navBarType
    // A GUI's own reader menus (Floating Islands, Aurora); one-hand mode keeps the usual ones
    val gui = eggikuGui
    val guiMenus = gui != EggikuGui.CUSTOM && !oneHandMode
    val readerPreferences = remember { Injekt.get<ReaderPreferences>() }
    val slotsRaw by remember { readerPreferences.eggikuReaderSlots() }.collectAsState()
    val onAudioOutput: () -> Unit = {
        if (!EggikuAudioOutput.show(musicContext)) {
            musicContext.toast(KMR.strings.audio_output_unavailable)
        }
    }
    val pagerMode = ReadingMode.isPagerType(currentReadingMode.flagValue)
    // Every tool that works here, for the four swappable buttons, More and the Display tray
    val tools = if (gui == EggikuGui.CUSTOM) {
        emptyList()
    } else {
        listOfNotNull(
            EggikuToolEntry(EggikuReaderTool.CHAPTERS, Icons.Outlined.FormatListNumbered, stringResource(MR.strings.chapters), onClick = onClickChapterList),
            onClickAutoScroll?.let {
                EggikuToolEntry(
                    EggikuReaderTool.AUTO_SCROLL,
                    if (autoScrollActive) Icons.Filled.PlayCircle else Icons.Outlined.PlayCircle,
                    stringResource(KMR.strings.reader_tool_auto_scroll),
                    active = autoScrollActive,
                    onClick = it,
                )
            },
            onClickTranslate?.let {
                EggikuToolEntry(EggikuReaderTool.TRANSLATE, Icons.Outlined.Translate, stringResource(KMR.strings.reader_tool_translate), active = translateActive, onClick = it)
            },
            EggikuToolEntry(EggikuReaderTool.DISPLAY, Icons.Outlined.Contrast, stringResource(KMR.strings.reader_tool_display), onClick = {}),
            onClickTilt?.let {
                EggikuToolEntry(EggikuReaderTool.TILT, Icons.Outlined.ScreenRotation, stringResource(KMR.strings.reader_tool_tilt), active = tiltActive, onClick = it)
            },
            onClickGuided?.let {
                EggikuToolEntry(EggikuReaderTool.GUIDED, Icons.Outlined.Dashboard, stringResource(KMR.strings.reader_tool_guided), active = guidedActive, onClick = it)
            },
            onClickEggTimer?.let {
                EggikuToolEntry(EggikuReaderTool.EGG_TIMER, Icons.Outlined.Timer, stringResource(KMR.strings.reader_tool_egg_timer), active = eggTimerActive, onClick = it)
            },
            EggikuToolEntry(EggikuReaderTool.MUSIC, Icons.Outlined.MusicNote, stringResource(KMR.strings.reader_tool_music)) {
                musicState.onMusicButton(musicContext, musicScope)
            },
            EggikuToolEntry(EggikuReaderTool.AUDIO_OUTPUT, Icons.Outlined.Headphones, stringResource(KMR.strings.reader_tool_audio_output), onClick = onAudioOutput)
                .takeIf { audioOutputButton },
            EggikuToolEntry(EggikuReaderTool.SETTINGS, Icons.Outlined.Settings, stringResource(MR.strings.action_settings), onClick = onClickSettings),
            onOpenInWebView?.let { EggikuToolEntry(EggikuReaderTool.WEB_VIEW, Icons.Outlined.Public, stringResource(KMR.strings.reader_tool_web_view), onClick = it) },
            onOpenInBrowser?.let { EggikuToolEntry(EggikuReaderTool.BROWSER, Icons.Outlined.Explore, stringResource(KMR.strings.reader_tool_browser), onClick = it) },
            onShare?.let { EggikuToolEntry(EggikuReaderTool.SHARE, Icons.Outlined.Share, stringResource(KMR.strings.reader_tool_share), onClick = it) },
            EggikuToolEntry(EggikuReaderTool.READING_MODE, Icons.Outlined.AutoStories, stringResource(KMR.strings.reader_tool_reading_mode), onClick = onClickReadingMode),
            EggikuToolEntry(EggikuReaderTool.ROTATION, orientation.icon, stringResource(KMR.strings.reader_tool_rotation), onClick = onClickOrientation),
            EggikuToolEntry(EggikuReaderTool.CROP, Icons.Outlined.Crop, stringResource(KMR.strings.reader_tool_crop), active = cropEnabled, onClick = onClickCropBorder),
            EggikuToolEntry(EggikuReaderTool.PAGE_LAYOUT, Icons.Outlined.Book, stringResource(KMR.strings.reader_tool_page_layout), onClick = onClickPageLayout)
                .takeIf { pagerMode && !dualPageSplitEnabled },
            EggikuToolEntry(EggikuReaderTool.SHIFT_PAGE, Icons.Outlined.SwapHoriz, stringResource(KMR.strings.reader_tool_shift_page), onClick = onClickShiftPage)
                .takeIf { doublePages },
            EggikuToolEntry(
                EggikuReaderTool.PAGE_TIMER,
                Icons.Outlined.AvTimer,
                stringResource(KMR.strings.reader_tool_page_timer),
                active = isAutoScroll,
                onHelp = onClickAutoScrollHelp,
                onClick = { onToggleAutoscroll(!isAutoScroll) },
            ).takeIf { isAutoScrollEnabled },
            EggikuToolEntry(
                EggikuReaderTool.BOOST_PAGE,
                Icons.Outlined.Bolt,
                stringResource(KMR.strings.reader_tool_boost_page),
                onHelp = onClickBoostPageHelp,
                onClick = onClickBoostPage,
            ),
            EggikuToolEntry(
                EggikuReaderTool.RETRY_ALL,
                Icons.Outlined.Refresh,
                stringResource(KMR.strings.reader_tool_retry_all),
                onHelp = onClickRetryAllHelp,
                onClick = onClickRetryAll,
            ),
        )
    }
    val guiMenu = EggikuReaderMenu(
        mangaTitle = mangaTitle,
        chapterTitle = chapterTitle,
        navigateUp = navigateUp,
        onClickTitle = onClickTopAppBar,
        bookmarked = bookmarked,
        onToggleBookmarked = onToggleBookmarked,
        currentPage = currentPage,
        totalPages = totalPages,
        currentPageText = currentPageText,
        onPageIndexChange = onPageIndexChange,
        isRtl = isRtl,
        onPreviousChapter = onPreviousChapter,
        enabledPrevious = enabledPrevious,
        onNextChapter = onNextChapter,
        enabledNext = enabledNext,
        minutesLeft = eggikuMinutesLeft,
        tools = tools,
        slots = EggikuReaderTool.parseSlots(slotsRaw),
        onSetSlots = { list -> readerPreferences.eggikuReaderSlots().set(list.joinToString(",") { it.name }) },
        pages = pages,
        onMusic = { musicState.onMusicButton(musicContext, musicScope) },
        onAudioOutput = onAudioOutput.takeIf { audioOutputButton },
        overflow = tools.filter {
            it.tool in setOf(EggikuReaderTool.WEB_VIEW, EggikuReaderTool.BROWSER, EggikuReaderTool.SHARE, EggikuReaderTool.SETTINGS)
        },
    )
    val topBars: @Composable (Modifier) -> Unit = { topBarsModifier ->
        // SY -->
        Column(modifier = topBarsModifier) {
            // SY <--
            // KMK -->
            if (guiMenus) {
                EggikuGuiReaderTop(gui, guiMenu)
            } else {
                // KMK <--
                ReaderTopBar(
                    modifier = Modifier
                        // KMK -->
                        // Glass look: a frosted sheet with rounded bottom corners
                        .then(
                            if (glass) {
                                Modifier.glass(
                                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                                    outlined = false,
                                    tint = backgroundColor,
                                )
                            } else {
                                Modifier.background(backgroundColor)
                            },
                        )
                        // KMK <--
                        .clickable(onClick = onClickTopAppBar),
                    mangaTitle = mangaTitle,
                    chapterTitle = chapterTitle,
                    navigateUp = navigateUp,
                    bookmarked = bookmarked,
                    onToggleBookmarked = onToggleBookmarked,
                    // SY -->
                    onOpenInWebView = null, // onOpenInWebView,
                    onOpenInBrowser = null, // onOpenInBrowser,
                    onShare = null, // onShare,
                    // SY <--
                )
                // KMK -->
            }
            // KMK <--
            // SY -->
            // KMK: Aurora and Floating Islands keep these tools in More instead
            if (!guiMenus) {
                ExhUtils(
                    isVisible = isExhToolsVisible,
                    onSetExhUtilsVisibility = onSetExhUtilsVisibility,
                    backgroundColor = backgroundColor,
                    isAutoScroll = isAutoScroll,
                    isAutoScrollEnabled = isAutoScrollEnabled,
                    onToggleAutoscroll = onToggleAutoscroll,
                    autoScrollFrequency = autoScrollFrequency,
                    onSetAutoScrollFrequency = onSetAutoScrollFrequency,
                    onClickAutoScrollHelp = onClickAutoScrollHelp,
                    onClickRetryAll = onClickRetryAll,
                    onClickRetryAllHelp = onClickRetryAllHelp,
                    onClickBoostPage = onClickBoostPage,
                    onClickBoostPageHelp = onClickBoostPageHelp,
                )
            }
        }
        // SY <--
    }
    // KMK <--

    Column(modifier = Modifier.fillMaxHeight()) {
        // KMK -->
        if (!oneHandMode) {
            // KMK <--
            AnimatedVisibility(
                visible = visible,
                // KMK -->
                enter = readerBarEnter(BarEdge.TOP),
                exit = readerBarExit(BarEdge.TOP),
                // KMK <--
            ) {
                // KMK -->
                topBars(Modifier)
                // KMK <--
            }
            // KMK -->
        }
        // KMK <--

        // KMK -->
        // The box always takes the middle space. Before, a hidden side navigator took no space and
        // the music player below it jumped up under the top bar.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            // KMK -->
            // The music player, when it's been moved to the top
            // (Aurora and Floating Islands show the song inside their menus instead)
            if (!guiMenus) {
                EggikuReaderMusicPlayer(state = musicState, atTop = true, modifier = Modifier.align(Alignment.TopCenter))
            }
            // Aurora: chapter buttons halfway down each side
            if (guiMenus && gui == EggikuGui.AURORA) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    AuroraChapterArrows(guiMenu)
                }
            }
            // KMK <--
            when (/* KMK --> */if (guiMenus) NavBarType.Bottom else /* KMK <-- */ effectiveNavBarType) {
                NavBarType.VerticalLeft -> {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = visible,
                        // KMK -->
                        enter = readerBarEnter(BarEdge.START),
                        exit = readerBarExit(BarEdge.START),
                        // KMK <--
                        modifier = Modifier
                            .fillMaxHeight()
                            .align(Alignment.CenterStart),
                    ) {
                        ChapterNavigator(
                            isRtl = isRtl,
                            onNextChapter = onNextChapter,
                            enabledNext = enabledNext,
                            onPreviousChapter = onPreviousChapter,
                            enabledPrevious = enabledPrevious,
                            currentPage = currentPage,
                            totalPages = totalPages,
                            onPageIndexChange = onPageIndexChange,
                            // SY -->
                            isVerticalSlider = true,
                            currentPageText = currentPageText,
                            // SY <--
                        )
                    }
                }

                NavBarType.VerticalRight -> {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = visible,
                        // KMK -->
                        enter = readerBarEnter(BarEdge.END),
                        exit = readerBarExit(BarEdge.END),
                        // KMK <--
                        modifier = Modifier
                            .fillMaxHeight()
                            .align(Alignment.CenterEnd),
                    ) {
                        ChapterNavigator(
                            isRtl = isRtl,
                            onNextChapter = onNextChapter,
                            enabledNext = enabledNext,
                            onPreviousChapter = onPreviousChapter,
                            enabledPrevious = enabledPrevious,
                            currentPage = currentPage,
                            totalPages = totalPages,
                            onPageIndexChange = onPageIndexChange,
                            // SY -->
                            isVerticalSlider = true,
                            currentPageText = currentPageText,
                            // SY <--
                        )
                    }
                }
                // KMK <--
                else -> Unit
            }
        }

        // KMK -->
        EggikuReaderMusic(
            state = musicState,
            menuVisible = visible,
            mangaId = mangaId,
            chapterId = chapterId,
            // The song lives inside the Aurora and Floating Islands menus, so no separate player pops up
            showPlayer = !guiMenus,
            modifier = if (visible) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars),
        )
        // KMK <--

        AnimatedVisibility(
            visible = visible,
            // KMK -->
            enter = readerBarEnter(BarEdge.BOTTOM),
            exit = readerBarExit(BarEdge.BOTTOM),
            // KMK <--
        ) {
            // KMK -->
            if (guiMenus) {
                when (gui) {
                    EggikuGui.AURORA -> AuroraReaderBottom(guiMenu)
                    else -> IslandsReaderBottom(guiMenu)
                }
                return@AnimatedVisibility
            }
            // KMK <--
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                // KMK -->
                if (oneHandMode) topBars(Modifier.consumeWindowInsets(WindowInsets.statusBars))
                if (eggikuMinutesLeft != null) {
                    Text(
                        text = pluralStringResource(KMR.plurals.eggiku_minutes_left, eggikuMinutesLeft, eggikuMinutesLeft),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.9f))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
                // KMK <--
                // SY -->
                if (effectiveNavBarType == NavBarType.Bottom) {
                    // SY <--
                    ChapterNavigator(
                        isRtl = isRtl,
                        onNextChapter = onNextChapter,
                        enabledNext = enabledNext,
                        onPreviousChapter = onPreviousChapter,
                        enabledPrevious = enabledPrevious,
                        currentPage = currentPage,
                        totalPages = totalPages,
                        onPageIndexChange = onPageIndexChange,
                        // SY -->
                        isVerticalSlider = false,
                        currentPageText = currentPageText,
                        // SY <--
                    )
                }
                ReaderBottomBar(
                    // KMK -->
                    // Glass look: a floating capsule above the navigation bar
                    modifier = if (glass) {
                        Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .fillMaxWidth()
                            .glass(shape = GlassDefaults.BarShape, tint = backgroundColor)
                            .padding(horizontal = MaterialTheme.padding.small)
                    } else {
                        // KMK <--
                        Modifier
                            .fillMaxWidth()
                            .background(backgroundColor)
                            .padding(horizontal = MaterialTheme.padding.small)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                        // KMK -->
                    },
                    // KMK <--
                    readingMode = readingMode,
                    onClickReadingMode = onClickReadingMode,
                    orientation = orientation,
                    onClickOrientation = onClickOrientation,
                    cropEnabled = cropEnabled,
                    onClickCropBorder = onClickCropBorder,
                    onClickSettings = onClickSettings,
                    // SY -->
                    enabledButtons = enabledButtons,
                    currentReadingMode = currentReadingMode,
                    dualPageSplitEnabled = dualPageSplitEnabled,
                    doublePages = doublePages,
                    onClickChapterList = onClickChapterList,
                    onClickWebView = onOpenInWebView,
                    onClickBrowser = onOpenInBrowser,
                    onClickShare = onShare,
                    onClickPageLayout = onClickPageLayout,
                    onClickShiftPage = onClickShiftPage,
                    // SY <--
                    // KMK -->
                    onClickMusic = { musicState.onMusicButton(musicContext, musicScope) }.takeUnless { musicPlayerOnScreen },
                    onClickAudioOutput = {
                        if (!EggikuAudioOutput.show(musicContext)) {
                            musicContext.toast(KMR.strings.audio_output_unavailable)
                        }
                    }.takeIf { audioOutputButton },
                    eggTimerActive = eggTimerActive,
                    onClickEggTimer = onClickEggTimer,
                    tiltActive = tiltActive,
                    onClickTilt = onClickTilt,
                    autoScrollActive = autoScrollActive,
                    onClickAutoScroll = onClickAutoScroll,
                    guidedActive = guidedActive,
                    onClickGuided = onClickGuided,
                    translateActive = translateActive,
                    onClickTranslate = onClickTranslate,
                    // KMK <--
                )
            }
        }
    }
}
