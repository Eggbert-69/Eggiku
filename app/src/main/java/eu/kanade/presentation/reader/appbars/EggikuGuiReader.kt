package eu.kanade.presentation.reader.appbars

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import eu.kanade.presentation.music.EggikuMusicUi
import eu.kanade.tachiyomi.data.music.EggikuMusic
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.Slider
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.roundToInt

// KMK -->

/**
 * Everything the reader menu can do, for the Aurora and Floating Islands menus. Four of them sit
 * in the menu's swappable buttons, the rest in More. Display opens its own tray.
 */
enum class EggikuReaderTool {
    CHAPTERS,
    AUTO_SCROLL,
    TRANSLATE,
    DISPLAY,
    TILT,
    GUIDED,
    EGG_TIMER,
    MUSIC,
    AUDIO_OUTPUT,
    SETTINGS,
    WEB_VIEW,
    BROWSER,
    SHARE,
    READING_MODE,
    ROTATION,
    CROP,
    PAGE_LAYOUT,
    SHIFT_PAGE,
    PAGE_TIMER,
    BOOST_PAGE,
    RETRY_ALL,
    ;

    companion object {
        val DefaultSlots = listOf(CHAPTERS, AUTO_SCROLL, TRANSLATE, DISPLAY)

        /** What the Display tray holds */
        val DisplayTools = listOf(READING_MODE, ROTATION, CROP, PAGE_LAYOUT, SHIFT_PAGE, SETTINGS)

        fun parseSlots(raw: String): List<EggikuReaderTool> =
            raw.split(',').mapNotNull { name -> entries.firstOrNull { it.name == name.trim() } }.distinct()
    }
}

/** One tool, ready to show: its icon, short label, whether it's on, and what it does */
class EggikuToolEntry(
    val tool: EggikuReaderTool,
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
    /** Held in the More grid: explains the tool (Boost page, Retry all) */
    val onHelp: (() -> Unit)? = null,
    val onClick: () -> Unit,
)

/** What a GUI's reader menus need to show and do */
class EggikuReaderMenu(
    val mangaTitle: String?,
    val chapterTitle: String?,
    val navigateUp: () -> Unit,
    val onClickTitle: () -> Unit,
    val bookmarked: Boolean,
    val onToggleBookmarked: () -> Unit,
    val currentPage: Int,
    val totalPages: Int,
    val currentPageText: String,
    val onPageIndexChange: (Int) -> Unit,
    val isRtl: Boolean,
    val onPreviousChapter: () -> Unit,
    val enabledPrevious: Boolean,
    val onNextChapter: () -> Unit,
    val enabledNext: Boolean,
    val minutesLeft: Int?,
    /** Every tool that works here right now */
    val tools: List<EggikuToolEntry>,
    /** The four swappable buttons, as picked (missing ones are filled in) */
    val slots: List<EggikuReaderTool>,
    val onSetSlots: (List<EggikuReaderTool>) -> Unit,
    /** The current chapter's pages, for the page grid */
    val pages: () -> List<ReaderPage>,
    /** The music button: starts the series' playlist or says why it can't */
    val onMusic: () -> Unit,
    val onAudioOutput: (() -> Unit)?,
    /** Web view, browser, share and settings, for the ⋯ menu */
    val overflow: List<EggikuToolEntry>,
)

/** The four buttons actually shown: the picked ones that work here, topped up with others */
private fun EggikuReaderMenu.shownSlots(): List<EggikuToolEntry> {
    val byTool = tools.associateBy { it.tool }
    val shown = mutableListOf<EggikuToolEntry>()
    slots.forEach { tool -> byTool[tool]?.let { if (it !in shown) shown += it } }
    (EggikuReaderTool.DefaultSlots + EggikuReaderTool.entries).forEach { tool ->
        if (shown.size < SLOT_COUNT) byTool[tool]?.let { if (it !in shown) shown += it }
    }
    return shown.take(SLOT_COUNT)
}

private const val SLOT_COUNT = 4

/** What's open above the buttons */
private sealed interface ReaderSheet {
    data object None : ReaderSheet
    data object More : ReaderSheet
    data object Display : ReaderSheet
    data class Swap(val index: Int) : ReaderSheet
}

private val Accent: Color @Composable get() = MaterialTheme.colorScheme.primary

// ---------------------------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------------------------

@Composable
private fun BookmarkButton(menu: EggikuReaderMenu, modifier: Modifier = Modifier) {
    IconButton(onClick = menu.onToggleBookmarked, modifier = modifier) {
        Icon(
            imageVector = if (menu.bookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = stringResource(
                if (menu.bookmarked) MR.strings.action_remove_bookmark else MR.strings.action_bookmark,
            ),
            tint = if (menu.bookmarked) Accent else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(MR.strings.action_bar_up_description))
    }
}

/** The ⋯ button: web view, browser, share and reader settings */
@Composable
private fun OverflowButton(menu: EggikuReaderMenu, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreHoriz, contentDescription = stringResource(KMR.strings.reader_more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            menu.overflow.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(entry.label) },
                    leadingIcon = { Icon(entry.icon, contentDescription = null) },
                    onClick = {
                        open = false
                        entry.onClick()
                    },
                )
            }
        }
    }
}

@Composable
private fun TitleBlock(menu: EggikuReaderMenu, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clickable(onClick = menu.onClickTitle)) {
        Text(
            text = menu.mangaTitle.orEmpty(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = menu.chapterTitle.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Opens the chapter that comes next in reading direction (right-to-left swaps the sides) */
private fun EggikuReaderMenu.goSide(right: Boolean) {
    val forward = right != isRtl
    if (forward) onNextChapter() else onPreviousChapter()
}

private fun EggikuReaderMenu.sideEnabled(right: Boolean): Boolean {
    val forward = right != isRtl
    return if (forward) enabledNext else enabledPrevious
}

private val EggikuReaderMenu.percent: Int
    get() = if (totalPages <= 0) 0 else (currentPage * 100f / totalPages).roundToInt()

@Composable
private fun PageSlider(menu: EggikuReaderMenu, modifier: Modifier = Modifier) {
    if (menu.totalPages <= 1) {
        Spacer(modifier)
        return
    }
    Slider(
        modifier = modifier,
        value = menu.currentPage,
        valueRange = 1..menu.totalPages,
        onValueChange = f@{
            if (it == menu.currentPage) return@f
            menu.onPageIndexChange(it - 1)
        },
    )
}

@Composable
private fun minutesLeftText(minutes: Int): String = pluralStringResource(KMR.plurals.eggiku_minutes_left, minutes, minutes)

/** Live song position, ticking once a second while it plays */
@Composable
private fun songProgress(playing: EggikuMusic.NowPlaying): Float {
    val progress by produceState(0f, playing) {
        while (true) {
            val elapsed = if (playing.isPlaying) {
                ((SystemClock.elapsedRealtime() - playing.positionUpdatedAt) * playing.speed).toLong()
            } else {
                0L
            }
            value = if (playing.durationMs > 0) {
                ((playing.positionMs + elapsed).toFloat() / playing.durationMs).coerceIn(0f, 1f)
            } else {
                0f
            }
            if (!playing.isPlaying) break
            delay(1000)
        }
    }
    return progress
}

// ---------------------------------------------------------------------------------------------
// Tops
// ---------------------------------------------------------------------------------------------

/**
 * The top of the reader menu. Aurora: one wide frosted capsule with the title, bookmark and ⋯.
 * Floating Islands: a title island with the bookmark and ⋯ as their own bubbles beside it.
 */
@Composable
fun EggikuGuiReaderTop(gui: EggikuGui, menu: EggikuReaderMenu) {
    when (gui) {
        EggikuGui.AURORA -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth()
                .height(62.dp)
                .glass(shape = CircleShape)
                .padding(horizontal = 6.dp),
        ) {
            BackButton(menu.navigateUp)
            TitleBlock(
                menu,
                Modifier
                    .weight(1f)
                    .padding(start = 2.dp),
            )
            BookmarkButton(menu)
            OverflowButton(menu)
        }
        else -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .glass(shape = CircleShape)
                    .padding(start = 4.dp, end = 16.dp),
            ) {
                BackButton(menu.navigateUp)
                TitleBlock(menu)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .glass(shape = CircleShape),
            ) { BookmarkButton(menu) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .glass(shape = CircleShape),
            ) { OverflowButton(menu) }
        }
    }
}

/** Aurora: rounded chapter buttons halfway down each side of the page */
@Composable
fun AuroraChapterArrows(menu: EggikuReaderMenu, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
    ) {
        listOf(false, true).forEach { right ->
            val enabled = menu.sideEnabled(right)
            val forward = right != menu.isRtl
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(46.dp)
                    .height(96.dp)
                    .glass(shape = RoundedCornerShape(23.dp))
                    .clip(RoundedCornerShape(23.dp))
                    .clickable(enabled = enabled) { menu.goSide(right) },
            ) {
                Icon(
                    imageVector = if (right) {
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight
                    } else {
                        Icons.AutoMirrored.Outlined.KeyboardArrowLeft
                    },
                    contentDescription = stringResource(
                        if (forward) MR.strings.action_next_chapter else MR.strings.action_previous_chapter,
                    ),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.35f),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Aurora bottom: the time pill, the slider capsule, then one frosted panel with the song and buttons
// ---------------------------------------------------------------------------------------------

@Composable
fun AuroraReaderBottom(menu: EggikuReaderMenu) {
    var sheet by remember { mutableStateOf<ReaderSheet>(ReaderSheet.None) }
    var showGrid by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        if (menu.minutesLeft != null && sheet == ReaderSheet.None) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .glass(shape = CircleShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(
                    text = minutesLeftText(menu.minutesLeft),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        // Page count, slider, percent and the page grid
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .glass(shape = CircleShape)
                .padding(start = 18.dp, end = 6.dp),
        ) {
            Text(
                text = "${menu.currentPage} / ${menu.totalPages}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            PageSlider(
                menu,
                Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
            )
            Text(text = "${menu.percent}%", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            VerticalDivider(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .height(26.dp),
            )
            IconButton(onClick = { showGrid = true }) {
                Icon(Icons.Outlined.Apps, contentDescription = stringResource(KMR.strings.reader_all_pages))
            }
        }
        // The panel: the song, whatever's open, and the buttons
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .glass(shape = RoundedCornerShape(30.dp))
                .padding(10.dp),
        ) {
            AuroraSongCard(menu)
            AnimatedReaderSheet(menu, sheet, onSheet = { sheet = it }, islands = false)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // More on the left: it's the least used, and thumbs reach the right side
                AuroraToolButton(
                    icon = Icons.Outlined.GridView,
                    label = stringResource(KMR.strings.reader_tool_more),
                    active = sheet == ReaderSheet.More,
                    filled = sheet == ReaderSheet.More,
                    onClick = { sheet = if (sheet == ReaderSheet.More) ReaderSheet.None else ReaderSheet.More },
                    onLongClick = null,
                    modifier = Modifier.width(60.dp),
                )
                val haptic = LocalHapticFeedback.current
                menu.shownSlots().forEachIndexed { index, entry ->
                    AuroraToolButton(
                        icon = entry.icon,
                        label = entry.label,
                        active = entry.active || (entry.tool == EggikuReaderTool.DISPLAY && sheet == ReaderSheet.Display),
                        filled = false,
                        held = sheet == ReaderSheet.Swap(index),
                        onClick = { sheet = runTool(entry, sheet) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            sheet = ReaderSheet.Swap(index)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    if (showGrid) {
        EggikuPageGridDialog(menu, onDismiss = { showGrid = false })
    }
}

/** Runs a tool from a button, returning what should be open afterwards */
private fun runTool(entry: EggikuToolEntry, sheet: ReaderSheet): ReaderSheet {
    if (entry.tool == EggikuReaderTool.DISPLAY) {
        return if (sheet == ReaderSheet.Display) ReaderSheet.None else ReaderSheet.Display
    }
    entry.onClick()
    return ReaderSheet.None
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AuroraToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    filled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    held: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val content = when {
        filled -> colors.onPrimary
        active || held -> Accent
        else -> colors.onSurface
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(66.dp)
            .clip(shape)
            .background(
                when {
                    filled -> Accent
                    active || held -> Accent.copy(alpha = 0.14f)
                    else -> colors.onSurface.copy(alpha = 0.06f)
                },
            )
            .border(
                width = if (active || held) 2.dp else 1.dp,
                color = if (active || held) Accent else colors.onSurface.copy(alpha = 0.10f),
                shape = shape,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
        Text(
            text = label,
            color = content,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp),
        )
    }
}

/** Aurora: the song on top of the panel, or a small "Play music" chip when nothing's playing */
@Composable
private fun AuroraSongCard(menu: EggikuReaderMenu) {
    val playing by EggikuMusic.nowPlaying.collectAsState()
    val colors = MaterialTheme.colorScheme
    val song = playing
    if (song == null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.onSurface.copy(alpha = 0.06f))
                .clickable(onClick = menu.onMusic)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                text = stringResource(KMR.strings.reader_play_music),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .songSwipe()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.onSurface.copy(alpha = 0.05f))
            .clickable { EggikuMusicUi.bigPlayerOpen.value = true }
            .padding(6.dp),
    ) {
        AlbumArt(song.art, 46.dp, RoundedCornerShape(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (song.artist.isBlank()) song.title else "${song.artist} - ${song.title}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(song.appName, song.queueTitle?.takeIf { it.isNotBlank() }).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val progress = songProgress(song)
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(colors.onSurface.copy(alpha = 0.18f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .background(colors.tertiary),
                )
            }
        }
        menu.onAudioOutput?.let { output ->
            SmallRound(Icons.Outlined.Headphones, stringResource(KMR.strings.audio_output), onClick = output)
        }
        SmallRound(Icons.Filled.SkipPrevious, stringResource(KMR.strings.reader_previous_song)) { EggikuMusic.previous() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .border(2.dp, Accent, CircleShape)
                .clickable { EggikuMusic.togglePlayPause() },
        ) {
            Icon(
                imageVector = if (song.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(if (song.isPlaying) KMR.strings.reader_pause else KMR.strings.reader_play),
                tint = Accent,
                modifier = Modifier.size(20.dp),
            )
        }
        SmallRound(Icons.Filled.SkipNext, stringResource(KMR.strings.reader_next_song)) { EggikuMusic.next() }
    }
}

@Composable
private fun SmallRound(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun AlbumArt(art: Bitmap?, size: Dp, shape: androidx.compose.ui.graphics.Shape) {
    if (art != null) {
        Image(
            bitmap = art.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(shape),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(MaterialTheme.colorScheme.tertiaryContainer),
        ) {
            Icon(
                Icons.Outlined.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(size / 2),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// What opens above the buttons: More, the Display tray, or the swap picker
// ---------------------------------------------------------------------------------------------

/** The tray above the buttons: slides up and fades in with a small settle, and fades away when closed */
@Composable
private fun AnimatedReaderSheet(
    menu: EggikuReaderMenu,
    sheet: ReaderSheet,
    onSheet: (ReaderSheet) -> Unit,
    islands: Boolean,
) {
    // Keep drawing the last tray while it animates away
    val last = remember { arrayOf(sheet) }
    if (sheet != ReaderSheet.None) last[0] = sheet
    AnimatedVisibility(
        visible = sheet != ReaderSheet.None,
        enter = fadeIn(tween(160)) +
            expandVertically(spring(stiffness = Spring.StiffnessMediumLow), expandFrom = Alignment.Bottom) +
            slideInVertically(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) { it / 3 },
        exit = fadeOut(tween(120)) + shrinkVertically(tween(160), shrinkTowards = Alignment.Bottom),
    ) {
        ReaderSheetContent(menu, last[0], onSheet, islands)
    }
}

/** Swipe the song left for the next one, right for the previous; it follows your finger and springs back */
@Composable
private fun Modifier.songSwipe(): Modifier {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    return this
        .graphicsLayer {
            translationX = offset.value
            alpha = 1f - (kotlin.math.abs(offset.value) / (threshold * 3)).coerceIn(0f, 0.5f)
        }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    val dx = offset.value
                    when {
                        dx <= -threshold -> EggikuMusic.next()
                        dx >= threshold -> EggikuMusic.previous()
                    }
                    if (kotlin.math.abs(dx) >= threshold) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launch { offset.animateTo(0f, spring(dampingRatio = 0.6f)) }
                },
                onDragCancel = { scope.launch { offset.animateTo(0f, spring(dampingRatio = 0.6f)) } },
            ) { change, amount ->
                change.consume()
                scope.launch { offset.snapTo(offset.value + amount * 0.6f) }
            }
        }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReaderSheetContent(
    menu: EggikuReaderMenu,
    sheet: ReaderSheet,
    onSheet: (ReaderSheet) -> Unit,
    islands: Boolean,
) {
    if (sheet == ReaderSheet.None) return
    val shown = menu.shownSlots()
    val title: String
    val hint: String?
    val entries: List<EggikuToolEntry>
    when (sheet) {
        ReaderSheet.More -> {
            title = stringResource(KMR.strings.reader_more_tools)
            hint = stringResource(KMR.strings.reader_more_hint)
            entries = menu.tools.filter { it !in shown }
        }
        ReaderSheet.Display -> {
            title = stringResource(KMR.strings.reader_tool_display)
            hint = null
            entries = EggikuReaderTool.DisplayTools.mapNotNull { tool -> menu.tools.firstOrNull { it.tool == tool } }
        }
        is ReaderSheet.Swap -> {
            title = stringResource(KMR.strings.reader_swap_title, shown.getOrNull(sheet.index)?.label.orEmpty())
            hint = stringResource(KMR.strings.reader_swap_hint)
            entries = menu.tools.filter { it !in shown }
        }
        ReaderSheet.None -> return
    }
    val modifier = if (islands) {
        Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(28.dp))
            .padding(14.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                hint?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SmallRound(Icons.Outlined.Close, stringResource(MR.strings.action_close)) { onSheet(ReaderSheet.None) }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.heightIn(max = 260.dp),
        ) {
            items(entries, key = { it.tool.name }) { entry ->
                val shape = RoundedCornerShape(18.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .height(72.dp)
                        .clip(shape)
                        .background(
                            if (entry.active) Accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                        )
                        .then(if (entry.active) Modifier.border(2.dp, Accent, shape) else Modifier)
                        .combinedClickable(
                            onClick = {
                                if (sheet is ReaderSheet.Swap) {
                                    val newSlots = shown.map { it.tool }.toMutableList()
                                    if (sheet.index in newSlots.indices) newSlots[sheet.index] = entry.tool
                                    menu.onSetSlots(newSlots)
                                    onSheet(ReaderSheet.None)
                                } else {
                                    onSheet(runTool(entry, sheet))
                                }
                            },
                            onLongClick = entry.onHelp,
                        )
                        .padding(4.dp),
                ) {
                    Icon(
                        entry.icon,
                        contentDescription = null,
                        tint = if (entry.active) Accent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = entry.label,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        lineHeight = 13.sp,
                        overflow = TextOverflow.Ellipsis,
                        color = if (entry.active) Accent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        if (!islands) HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    }
}

// ---------------------------------------------------------------------------------------------
// Floating Islands bottom: every piece its own bubble
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IslandsReaderBottom(menu: EggikuReaderMenu) {
    var sheet by remember { mutableStateOf<ReaderSheet>(ReaderSheet.None) }
    var showGrid by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (sheet == ReaderSheet.None) {
            // The song as a round bubble in the corner
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IslandsSongBubble(menu)
            }
            // Small tags: time left and where you are
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (menu.minutesLeft != null) {
                    IslandTag(icon = Icons.Outlined.Schedule, text = minutesLeftText(menu.minutesLeft))
                }
                Spacer(Modifier.weight(1f))
                if (menu.totalPages > 0) {
                    IslandTag(
                        icon = null,
                        text = stringResource(KMR.strings.reader_page_of, menu.currentPage, menu.totalPages, menu.percent),
                    )
                }
            }
        }
        // The slider island, with the chapter skips built into its ends
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .glass(shape = CircleShape)
                .padding(horizontal = 6.dp),
        ) {
            IslandsChapterSkip(menu, right = false)
            PageSlider(
                menu,
                Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
            )
            IconButton(onClick = { showGrid = true }) {
                Icon(Icons.Outlined.Apps, contentDescription = stringResource(KMR.strings.reader_all_pages))
            }
            IslandsChapterSkip(menu, right = true)
        }
        AnimatedReaderSheet(menu, sheet, onSheet = { sheet = it }, islands = true)
        // The buttons, each its own bubble; labels show while one is held
        val showLabels = sheet is ReaderSheet.Swap
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth(),
        ) {
            IslandsBubble(
                icon = Icons.Outlined.GridView,
                label = stringResource(KMR.strings.reader_tool_more),
                showLabel = showLabels,
                active = sheet == ReaderSheet.More,
                held = false,
                onClick = { sheet = if (sheet == ReaderSheet.More) ReaderSheet.None else ReaderSheet.More },
                onLongClick = null,
            )
            menu.shownSlots().forEachIndexed { index, entry ->
                IslandsBubble(
                    icon = entry.icon,
                    label = entry.label,
                    showLabel = showLabels,
                    active = entry.active || (entry.tool == EggikuReaderTool.DISPLAY && sheet == ReaderSheet.Display),
                    held = sheet == ReaderSheet.Swap(index),
                    onClick = { sheet = runTool(entry, sheet) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        sheet = ReaderSheet.Swap(index)
                    },
                )
            }
        }
    }
    if (showGrid) {
        EggikuPageGridDialog(menu, onDismiss = { showGrid = false })
    }
}

@Composable
private fun IslandTag(icon: ImageVector?, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .glass(shape = CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        icon?.let { Icon(it, contentDescription = null, modifier = Modifier.size(14.dp)) }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = if (icon != null) 6.dp else 0.dp),
        )
    }
}

@Composable
private fun IslandsChapterSkip(menu: EggikuReaderMenu, right: Boolean) {
    val enabled = menu.sideEnabled(right)
    val forward = right != menu.isRtl
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .clickable(enabled = enabled) { menu.goSide(right) },
    ) {
        Icon(
            imageVector = if (right) Icons.Outlined.SkipNext else Icons.Outlined.SkipPrevious,
            contentDescription = stringResource(
                if (forward) MR.strings.action_next_chapter else MR.strings.action_previous_chapter,
            ),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.35f),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun IslandsBubble(
    icon: ImageVector,
    label: String,
    showLabel: Boolean,
    active: Boolean,
    held: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp)) {
        // Same size held or not, so nothing in the row moves while swapping
        val base = Modifier.size(58.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = when {
                active ->
                    base
                        .clip(CircleShape)
                        .background(Accent)
                held ->
                    base
                        .clip(CircleShape)
                        .background(colors.inverseSurface)
                        .border(3.dp, Accent, CircleShape)
                else -> base.glass(shape = CircleShape)
            }
                .clip(CircleShape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = when {
                    active -> colors.onPrimary
                    held -> colors.inverseOnSurface
                    else -> colors.onSurface
                },
                modifier = Modifier.size(22.dp),
            )
        }
        // The label has its own fixed slot and only fades, so showing it never pushes the row
        val labelAlpha by animateFloatAsState(if (showLabel) 1f else 0f, tween(180), label = "bubbleLabel")
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (held) Accent else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Visible,
            softWrap = false,
            modifier = Modifier
                .padding(top = 4.dp)
                .height(16.dp)
                .graphicsLayer { alpha = labelAlpha },
        )
    }
}

/** Floating Islands: the song as album art in a progress ring; tap opens the big player */
@Composable
private fun IslandsSongBubble(menu: EggikuReaderMenu) {
    val playing by EggikuMusic.nowPlaying.collectAsState()
    val song = playing
    val ring = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
    if (song == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .glass(shape = CircleShape)
                .clip(CircleShape)
                .clickable(onClick = menu.onMusic),
        ) {
            Icon(Icons.Outlined.MusicNote, contentDescription = stringResource(KMR.strings.reader_play_music))
        }
        return
    }
    val progress = songProgress(song)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .songSwipe()
            .size(66.dp)
            .drawBehind {
                val stroke = 4.dp.toPx()
                val inset = stroke / 2
                drawArc(track, 0f, 360f, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
                drawArc(
                    ring,
                    -90f,
                    360f * progress,
                    false,
                    Offset(inset, inset),
                    Size(size.width - stroke, size.height - stroke),
                    style = Stroke(stroke),
                )
            }
            .clip(CircleShape)
            .clickable { EggikuMusicUi.bigPlayerOpen.value = true },
    ) {
        AlbumArt(song.art, 54.dp, CircleShape)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(24.dp)
                .clip(CircleShape)
                .background(Accent)
                .clickable { EggikuMusic.togglePlayPause() },
        ) {
            Icon(
                imageVector = if (song.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(if (song.isPlaying) KMR.strings.reader_pause else KMR.strings.reader_play),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// The page grid: every page of the chapter; tap one to jump there
// ---------------------------------------------------------------------------------------------

@Composable
private fun EggikuPageGridDialog(menu: EggikuReaderMenu, onDismiss: () -> Unit) {
    val pages = remember { menu.pages() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 640.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(KMR.strings.reader_all_pages),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    SmallRound(Icons.Outlined.Close, stringResource(MR.strings.action_close), onDismiss)
                }
                if (pages.isEmpty()) {
                    Text(
                        text = stringResource(KMR.strings.reader_pages_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                    return@Column
                }
                val gridState = rememberLazyGridState()
                LaunchedEffect(Unit) { gridState.scrollToItem((menu.currentPage - 1).coerceAtLeast(0)) }
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(96.dp),
                    contentPadding = PaddingValues(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(pages, key = { it.index }) { page ->
                        val current = page.index == menu.currentPage - 1
                        PageThumb(
                            page = page,
                            current = current,
                            onClick = {
                                menu.onPageIndexChange(page.index)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PageThumb(page: ReaderPage, current: Boolean, onClick: () -> Unit) {
    val status by page.statusFlow.collectAsState()
    // Only pages that have loaded can show a picture; the rest show their number
    val bitmap by produceState<Bitmap?>(null, status) {
        if (status != Page.State.Ready) return@produceState
        value = withIOContext { decodeThumb(page) }
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.7f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (current) Modifier.border(3.dp, Accent, shape) else Modifier)
            .clickable(onClick = onClick),
    ) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = (page.index + 1).toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (current) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
                .clip(CircleShape)
                .background(if (current) Accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** A small copy of a loaded page, decoded at a fraction of its size */
private fun decodeThumb(page: ReaderPage): Bitmap? = try {
    val open = page.stream ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= THUMB_WIDTH) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    open().use { BitmapFactory.decodeStream(it, null, options) }
} catch (_: Throwable) {
    null
}

private const val THUMB_WIDTH = 240
// KMK <--
