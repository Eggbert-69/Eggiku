package eu.kanade.presentation.reader.appbars

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.Slider
import tachiyomi.presentation.core.components.material.eggikuInkLabel
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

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
    val onClickChapterList: () -> Unit,
    val onClickSettings: () -> Unit,
    val translateActive: Boolean,
    val onClickTranslate: (() -> Unit)?,
    val eggTimerActive: Boolean,
    val onClickEggTimer: (() -> Unit)?,
    val autoScrollActive: Boolean,
    val onClickAutoScroll: (() -> Unit)?,
    val tiltActive: Boolean,
    val onClickTilt: (() -> Unit)?,
    val guidedActive: Boolean,
    val onClickGuided: (() -> Unit)?,
)

@Composable
private fun BookmarkButton(menu: EggikuReaderMenu) {
    IconButton(onClick = menu.onToggleBookmarked) {
        Icon(
            imageVector = if (menu.bookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            contentDescription = stringResource(
                if (menu.bookmarked) MR.strings.action_remove_bookmark else MR.strings.action_bookmark,
            ),
        )
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(MR.strings.action_bar_up_description))
    }
}

/**
 * The top of the reader menu: a floating glass capsule (Floating Islands), a black bar with a serif
 * title (Midnight Ink) or a small centered pill (Aurora).
 */
@Composable
fun EggikuGuiReaderTop(gui: EggikuGui, menu: EggikuReaderMenu) {
    val colors = MaterialTheme.colorScheme
    when (gui) {
        EggikuGui.MIDNIGHT_INK -> Column(modifier = Modifier.background(colors.background)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 6.dp),
            ) {
                BackButton(menu.navigateUp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = menu.onClickTitle),
                ) {
                    Text(
                        text = menu.mangaTitle.orEmpty(),
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = menu.chapterTitle.orEmpty().uppercase(),
                        style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BookmarkButton(menu)
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.onBackground.copy(alpha = 0.2f))
        }
        EggikuGui.AURORA -> Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .height(52.dp)
                    .glass(shape = CircleShape)
                    .padding(horizontal = 4.dp),
            ) {
                BackButton(menu.navigateUp)
                Text(
                    text = listOfNotNull(menu.mangaTitle, menu.chapterTitle).joinToString(" · "),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clickable(onClick = menu.onClickTitle),
                )
                BookmarkButton(menu)
            }
        }
        else -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxWidth()
                .height(62.dp)
                .glass(shape = RoundedCornerShape(31.dp))
                .padding(horizontal = 4.dp),
        ) {
            BackButton(menu.navigateUp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = menu.onClickTitle),
            ) {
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
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            menu.onClickTranslate?.let { onClick ->
                val on = menu.translateActive
                Text(
                    text = "文→A",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (on) colors.onPrimary else colors.onSurface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) colors.primary else colors.onSurface.copy(alpha = 0.1f))
                        .clickable(onClick = onClick)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }
            BookmarkButton(menu)
        }
    }
}

@Composable
private fun RailButton(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) colors.primary else colors.onSurface,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (active) colors.primary.copy(alpha = 0.16f) else Color.Transparent)
                .padding(6.dp),
        )
    }
}

/** Floating Islands: the reading tools in a glass rail down the side */
@Composable
fun IslandsReaderRail(menu: EggikuReaderMenu, modifier: Modifier = Modifier) {
    val tools = listOfNotNull(
        menu.onClickAutoScroll?.let { Triple(Icons.Outlined.UnfoldMore, KMR.strings.gui_tool_auto_scroll, menu.autoScrollActive to it) },
        menu.onClickTilt?.let { Triple(Icons.Outlined.ScreenRotation, KMR.strings.gui_tool_tilt, menu.tiltActive to it) },
        menu.onClickGuided?.let { Triple(Icons.Outlined.ViewDay, KMR.strings.gui_tool_panels, menu.guidedActive to it) },
        menu.onClickEggTimer?.let { Triple(Icons.Outlined.Timer, KMR.strings.gui_tool_egg_timer, menu.eggTimerActive to it) },
    )
    if (tools.isEmpty()) return
    Column(
        modifier = modifier
            .padding(end = 12.dp)
            .glass(shape = RoundedCornerShape(26.dp))
            .padding(vertical = 4.dp),
    ) {
        tools.forEach { (icon, label, state) ->
            RailButton(icon, stringResource(label), state.first, state.second)
        }
    }
}

/** A thin page bar you tap or drag along, for Midnight Ink */
@Composable
private fun HairlineSlider(menu: EggikuReaderMenu, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val total = menu.totalPages.coerceAtLeast(1)
    val track = colors.onBackground.copy(alpha = 0.2f)
    val fill = colors.primary
    fun pageAt(x: Float, width: Int): Int {
        val fraction = (x / width.coerceAtLeast(1)).coerceIn(0f, 1f)
        val f = if (menu.isRtl) 1f - fraction else fraction
        return (f * (total - 1)).toInt().coerceIn(0, total - 1)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(total, menu.isRtl) {
                detectTapGestures { menu.onPageIndexChange(pageAt(it.x, size.width)) }
            }
            .pointerInput(total, menu.isRtl) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    menu.onPageIndexChange(pageAt(change.position.x, size.width))
                }
            }
            .drawBehind {
                val y = size.height / 2
                val progress = if (total > 1) (menu.currentPage - 1f) / (total - 1) else 1f
                val start = if (menu.isRtl) size.width else 0f
                val end = if (menu.isRtl) size.width * (1f - progress) else size.width * progress
                drawLine(track, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                drawLine(fill, Offset(start, y), Offset(end, y), strokeWidth = 2.dp.toPx())
                drawCircle(colors.onBackground, radius = 6.dp.toPx(), center = Offset(end, y))
            },
    )
}

@Composable
private fun InkTextButton(text: String, enabled: Boolean = true, active: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = text.uppercase(),
        style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
        color = when {
            !enabled -> colors.onSurfaceVariant.copy(alpha = 0.4f)
            active -> colors.primary
            else -> colors.onBackground
        },
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 14.dp),
    )
}

/**
 * Midnight Ink: a black bar with the page count, a thin page line and words for buttons. More opens
 * every other reader button.
 */
@Composable
fun InkReaderBottom(
    menu: EggikuReaderMenu,
    moreOpen: Boolean,
    onToggleMore: () -> Unit,
    more: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.onBackground.copy(alpha = 0.2f))
        if (moreOpen) more()
        if (menu.totalPages > 1) {
            Row(modifier = Modifier.padding(top = 10.dp)) {
                Text(
                    text = stringResource(KMR.strings.gui_page_of, menu.currentPageText, menu.totalPages).uppercase(),
                    style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                    color = colors.onSurfaceVariant,
                )
            }
            HairlineSlider(menu)
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            InkTextButton(stringResource(KMR.strings.gui_prev), enabled = menu.enabledPrevious, onClick = menu.onPreviousChapter)
            InkTextButton(stringResource(MR.strings.chapters), onClick = menu.onClickChapterList)
            menu.onClickTranslate?.let {
                InkTextButton(stringResource(KMR.strings.gui_translate), active = menu.translateActive, onClick = it)
            }
            InkTextButton(stringResource(KMR.strings.gui_more), active = moreOpen, onClick = onToggleMore)
            InkTextButton(stringResource(KMR.strings.gui_next_short), enabled = menu.enabledNext, onClick = menu.onNextChapter)
        }
    }
}

@Composable
private fun PageSliderRow(menu: EggikuReaderMenu, modifier: Modifier = Modifier) {
    if (menu.totalPages <= 1) return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Text(text = menu.currentPageText, style = MaterialTheme.typography.labelMedium)
        Slider(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            value = menu.currentPage,
            valueRange = 1..menu.totalPages,
            onValueChange = f@{
                if (it == menu.currentPage) return@f
                menu.onPageIndexChange(it - 1)
            },
        )
        Text(text = menu.totalPages.toString(), style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * Floating Islands: one glass capsule with the chapter buttons either side of a big page slider,
 * and the reader's buttons under it.
 */
@Composable
fun IslandsReaderBottom(menu: EggikuReaderMenu, buttons: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(30.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChapterSkip(menu, next = false)
            PageSliderRow(menu, Modifier.weight(1f))
            if (menu.totalPages <= 1) Box(Modifier.weight(1f))
            ChapterSkip(menu, next = true)
        }
        buttons()
    }
}

@Composable
private fun ChapterSkip(menu: EggikuReaderMenu, next: Boolean, modifier: Modifier = Modifier) {
    // Right-to-left reading swaps which side goes forward
    val forward = next != menu.isRtl
    IconButton(
        onClick = if (forward) menu.onNextChapter else menu.onPreviousChapter,
        enabled = if (forward) menu.enabledNext else menu.enabledPrevious,
        modifier = modifier,
    ) {
        Icon(
            imageVector = if (next) Icons.Outlined.SkipNext else Icons.Outlined.SkipPrevious,
            contentDescription = stringResource(
                if (forward) MR.strings.action_next_chapter else MR.strings.action_previous_chapter,
            ),
        )
    }
}

/**
 * Aurora: the reader's buttons in a frosted capsule, and below it round chapter buttons either
 * side of the page slider.
 */
@Composable
fun AuroraReaderBottom(menu: EggikuReaderMenu, buttons: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .glass(shape = CircleShape)
                .padding(horizontal = 6.dp),
        ) {
            buttons()
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(58.dp)
                    .glass(shape = CircleShape),
                contentAlignment = Alignment.Center,
            ) { ChapterSkip(menu, next = false) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp)
                    .glass(shape = CircleShape)
                    .padding(horizontal = 14.dp),
            ) {
                PageSliderRow(menu)
            }
            Box(
                Modifier
                    .size(58.dp)
                    .glass(shape = CircleShape),
                contentAlignment = Alignment.Center,
            ) { ChapterSkip(menu, next = true) }
        }
        menu.onClickTranslate?.let { onClick ->
            val colors = MaterialTheme.colorScheme
            val on = menu.translateActive
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .background(if (on) colors.onBackground else colors.onSurface.copy(alpha = 0.12f))
                    .clickable(onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Icon(
                    Icons.Outlined.Translate,
                    contentDescription = null,
                    tint = if (on) colors.background else colors.onSurface,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(KMR.strings.gui_translate),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (on) colors.background else colors.onSurface,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}
// KMK <--
