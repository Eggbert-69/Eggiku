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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.reader.components.ChapterNavigator
import eu.kanade.presentation.reader.music.EggikuReaderMusic
import eu.kanade.presentation.reader.music.EggikuReaderMusicPlayer
import eu.kanade.presentation.reader.music.rememberEggikuReaderMusicState
import eu.kanade.tachiyomi.data.music.EggikuAudioOutput
import eu.kanade.tachiyomi.data.music.EggikuMusicPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.ui.reader.viewer.pager.R2LPagerViewer
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.ImmutableSet
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuHairline
import tachiyomi.presentation.core.components.material.EggikuLayout
import tachiyomi.presentation.core.components.material.EggikuReaderMenuMotion
import tachiyomi.presentation.core.components.material.GlassDefaults
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.LocalGlassEnabled
import tachiyomi.presentation.core.components.material.eggikuLayout
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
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
    // KMK <--
) {
    // KMK -->
    val musicState = rememberEggikuReaderMusicState()
    val musicContext = LocalContext.current
    val musicScope = rememberCoroutineScope()
    val audioOutputButton by remember { Injekt.get<EggikuMusicPreferences>().audioOutputButton() }.collectAsState()
    // KMK <--
    val isRtl = viewer is R2LPagerViewer
    // KMK -->
    val glass = LocalGlassEnabled.current
    // Each GUI lays the reader menu out its own way
    val layout = eggikuLayout
    // Ink, Ink Glass and Gallery keep the page slider and the full row of buttons behind More
    val compactMenu = layout.isInk || layout == EggikuLayout.GALLERY
    var moreOpen by remember { mutableStateOf(false) }
    // Islands GUIs move the reading tools into a rail on the side
    val toolsInRail = layout == EggikuLayout.ISLANDS
    // KMK <--
    val backgroundColor = MaterialTheme.colorScheme
        .surfaceColorAtElevation(3.dp)
        .copy(alpha = if (isSystemInDarkTheme()) 0.9f else 0.95f)

    // KMK -->
    val oneHandMode by remember { Injekt.get<ReaderPreferences>().eggikuOneHandMode() }.collectAsState()
    // One-hand mode moves the title bar and the chapter slider down to the bottom, in thumb reach
    val effectiveNavBarType = if (oneHandMode) NavBarType.Bottom else navBarType
    val topBars: @Composable (Modifier) -> Unit = { topBarsModifier ->
        // SY -->
        Column(modifier = topBarsModifier) {
            // SY <--
            ReaderTopBar(
                modifier = Modifier
                    // KMK -->
                    // Glass look: a frosted sheet with rounded bottom corners
                    .then(
                        when {
                            // Midnight Ink: a plain black bar
                            layout == EggikuLayout.INK -> Modifier.background(MaterialTheme.colorScheme.background)
                            // Ink Glass: the Ink bar in dark glass
                            layout == EggikuLayout.INK_GLASS -> Modifier.glass(
                                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                                outlined = false,
                                tint = Color.Black.copy(alpha = 0.72f),
                            )
                            // Aurora: the title floats in a centred pill
                            layout == EggikuLayout.AURORA ->
                                Modifier
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .padding(horizontal = 24.dp, vertical = 6.dp)
                                    .glass(shape = CircleShape, tint = backgroundColor)
                            glass -> Modifier.glass(
                                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                                outlined = false,
                                tint = backgroundColor,
                            )
                            else -> Modifier.background(backgroundColor)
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
            if (layout == EggikuLayout.INK) EggikuHairline()
            // KMK <--
            // SY -->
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
            EggikuReaderMusicPlayer(state = musicState, atTop = true, modifier = Modifier.align(Alignment.TopCenter))
            // KMK <--
            // KMK -->
            // Islands GUIs: the reading tools sit in a glass rail on the side
            if (toolsInRail) {
                val railOnStart = effectiveNavBarType == NavBarType.VerticalRight
                androidx.compose.animation.AnimatedVisibility(
                    visible = visible,
                    enter = readerBarEnter(if (railOnStart) BarEdge.START else BarEdge.END),
                    exit = readerBarExit(if (railOnStart) BarEdge.START else BarEdge.END),
                    modifier = Modifier.align(if (railOnStart) Alignment.CenterStart else Alignment.CenterEnd),
                ) {
                    EggikuReaderSideRail(
                        tools = EggikuReaderTools(
                            eggTimerActive = eggTimerActive,
                            onClickEggTimer = onClickEggTimer,
                            autoScrollActive = autoScrollActive,
                            onClickAutoScroll = onClickAutoScroll,
                            tiltActive = tiltActive,
                            onClickTilt = onClickTilt,
                            translateActive = translateActive,
                            onClickTranslate = onClickTranslate,
                            guidedActive = guidedActive,
                            onClickGuided = onClickGuided,
                        ),
                        tint = backgroundColor,
                    )
                }
            }
            // KMK <--
            when (effectiveNavBarType) {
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
                // KMK -->
                if (!compactMenu || moreOpen) {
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
                            // KMK -->
                            showChapterButtons = layout != EggikuLayout.AURORA,
                            // KMK <--
                        )
                    }
                    // KMK -->
                    val bottomBar: @Composable (Modifier) -> Unit = { barModifier ->
                        // KMK <--
                        ReaderBottomBar(
                            // KMK -->
                            modifier = barModifier,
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
                            onClickMusic = { musicState.onMusicButton(musicContext, musicScope) },
                            onClickAudioOutput = {
                                if (!EggikuAudioOutput.show(musicContext)) {
                                    musicContext.toast(KMR.strings.audio_output_unavailable)
                                }
                            }.takeIf { audioOutputButton },
                            // The Islands rail already holds these
                            eggTimerActive = eggTimerActive,
                            onClickEggTimer = onClickEggTimer?.takeUnless { toolsInRail },
                            tiltActive = tiltActive,
                            onClickTilt = onClickTilt?.takeUnless { toolsInRail },
                            autoScrollActive = autoScrollActive,
                            onClickAutoScroll = onClickAutoScroll?.takeUnless { toolsInRail },
                            guidedActive = guidedActive,
                            onClickGuided = onClickGuided?.takeUnless { toolsInRail },
                            translateActive = translateActive,
                            onClickTranslate = onClickTranslate?.takeUnless { toolsInRail },
                            // KMK <--
                        )
                    }
                    // KMK -->
                    // The compact bars below handle the navigation bar space themselves
                    val navInsets = if (compactMenu) {
                        Modifier
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    }
                    when {
                        // Aurora GUIs: round chapter buttons either side of the menu capsule
                        layout == EggikuLayout.AURORA -> Row(
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EggikuRoundChapterButton(
                                next = false,
                                enabled = if (isRtl) enabledNext else enabledPrevious,
                                onClick = if (isRtl) onNextChapter else onPreviousChapter,
                                tint = backgroundColor,
                            )
                            Spacer(Modifier.width(8.dp))
                            bottomBar(
                                Modifier
                                    .weight(1f)
                                    .glass(shape = CircleShape, tint = backgroundColor)
                                    .padding(horizontal = MaterialTheme.padding.extraSmall),
                            )
                            Spacer(Modifier.width(8.dp))
                            EggikuRoundChapterButton(
                                next = true,
                                enabled = if (isRtl) enabledPrevious else enabledNext,
                                onClick = if (isRtl) onPreviousChapter else onNextChapter,
                                tint = backgroundColor,
                            )
                        }
                        // Glass look: a floating capsule above the navigation bar
                        glass || layout == EggikuLayout.INK_GLASS -> bottomBar(
                            navInsets
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .fillMaxWidth()
                                .glass(
                                    shape = GlassDefaults.BarShape,
                                    tint = if (layout == EggikuLayout.INK_GLASS) {
                                        Color.Black.copy(alpha = 0.72f)
                                    } else {
                                        backgroundColor
                                    },
                                )
                                .padding(horizontal = MaterialTheme.padding.small),
                        )
                        else -> bottomBar(
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    if (layout == EggikuLayout.INK) MaterialTheme.colorScheme.background else backgroundColor,
                                )
                                .padding(horizontal = MaterialTheme.padding.small)
                                .then(navInsets),
                        )
                    }
                }
                when (layout) {
                    // Midnight Ink: words on a black bar, with a hairline that fills as you read
                    EggikuLayout.INK, EggikuLayout.INK_GLASS -> EggikuInkReaderBar(
                        currentPage = currentPage,
                        totalPages = totalPages,
                        onPrevious = if (isRtl) onNextChapter else onPreviousChapter,
                        enabledPrevious = if (isRtl) enabledNext else enabledPrevious,
                        onNext = if (isRtl) onPreviousChapter else onNextChapter,
                        enabledNext = if (isRtl) enabledPrevious else enabledNext,
                        onChapters = onClickChapterList,
                        onTranslate = onClickTranslate,
                        translateActive = translateActive,
                        onSettings = onClickSettings,
                        moreOpen = moreOpen,
                        onToggleMore = { moreOpen = !moreOpen },
                        modifier = if (layout == EggikuLayout.INK) {
                            Modifier
                                .background(MaterialTheme.colorScheme.background)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        } else {
                            // Ink Glass: the same words in a dark glass capsule
                            Modifier
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .glass(shape = GlassDefaults.BarShape, tint = Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 8.dp)
                        },
                    )
                    // Gallery: one small pill with a progress ring
                    EggikuLayout.GALLERY -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EggikuGalleryReaderPill(
                            currentPage = currentPage,
                            totalPages = totalPages,
                            currentPageText = currentPageText,
                            onPrevious = if (isRtl) onNextChapter else onPreviousChapter,
                            enabledPrevious = if (isRtl) enabledNext else enabledPrevious,
                            onNext = if (isRtl) onPreviousChapter else onNextChapter,
                            enabledNext = if (isRtl) enabledPrevious else enabledNext,
                            onChapters = onClickChapterList,
                            onSettings = onClickSettings,
                            moreOpen = moreOpen,
                            onToggleMore = { moreOpen = !moreOpen },
                            tint = backgroundColor,
                        )
                    }
                    else -> Unit
                }
                // KMK <--
            }
        }
    }
}
