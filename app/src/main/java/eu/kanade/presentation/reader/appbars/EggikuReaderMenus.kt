package eu.kanade.presentation.reader.appbars

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuHairline
import tachiyomi.presentation.core.components.material.Icon
import tachiyomi.presentation.core.components.material.IconButton
import tachiyomi.presentation.core.components.material.eggikuInkLabel
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

/** The reading tools that the Islands GUIs move from the bottom bar into a rail on the side */
class EggikuReaderTools(
    val eggTimerActive: Boolean,
    val onClickEggTimer: (() -> Unit)?,
    val autoScrollActive: Boolean,
    val onClickAutoScroll: (() -> Unit)?,
    val tiltActive: Boolean,
    val onClickTilt: (() -> Unit)?,
    val translateActive: Boolean,
    val onClickTranslate: (() -> Unit)?,
    val guidedActive: Boolean,
    val onClickGuided: (() -> Unit)?,
) {
    val isEmpty: Boolean
        get() = onClickEggTimer == null && onClickAutoScroll == null && onClickTilt == null &&
            onClickTranslate == null && onClickGuided == null
}

/** Islands GUIs: a glass rail down the side of the reader holding the reading tools */
@Composable
fun EggikuReaderSideRail(
    tools: EggikuReaderTools,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    if (tools.isEmpty) return
    Column(
        modifier = modifier
            .padding(horizontal = 10.dp)
            .glass(shape = RoundedCornerShape(28.dp), tint = tint)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        tools.onClickAutoScroll?.let {
            RailButton(
                icon = if (tools.autoScrollActive) Icons.Filled.PlayCircle else Icons.Outlined.PlayCircle,
                label = stringResource(KMR.strings.auto_scroll),
                active = tools.autoScrollActive,
                onClick = it,
            )
        }
        tools.onClickTilt?.let {
            RailButton(
                icon = if (tools.tiltActive) Icons.Filled.ScreenRotation else Icons.Outlined.ScreenRotation,
                label = stringResource(KMR.strings.tilt_scroll),
                active = tools.tiltActive,
                onClick = it,
            )
        }
        tools.onClickTranslate?.let {
            RailButton(
                icon = if (tools.translateActive) Icons.Filled.Translate else Icons.Outlined.Translate,
                label = stringResource(KMR.strings.translate_page),
                active = tools.translateActive,
                onClick = it,
            )
        }
        tools.onClickGuided?.let {
            RailButton(
                icon = if (tools.guidedActive) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                label = stringResource(KMR.strings.guided_view),
                active = tools.guidedActive,
                onClick = it,
            )
        }
        tools.onClickEggTimer?.let {
            RailButton(
                icon = if (tools.eggTimerActive) Icons.Filled.Timer else Icons.Outlined.Timer,
                label = stringResource(KMR.strings.egg_timer_title),
                active = true,
                onClick = it,
            )
        }
    }
}

@Composable
private fun RailButton(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    IconButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) color else color.copy(alpha = 0.6f),
        )
    }
}

/** A thin line across the menu that fills as you read the chapter */
@Composable
fun EggikuHairlineProgress(currentPage: Int, totalPages: Int, modifier: Modifier = Modifier) {
    val fraction = if (totalPages > 0) (currentPage.toFloat() / totalPages).coerceIn(0f, 1f) else 0f
    Box(modifier = modifier.fillMaxWidth()) {
        EggikuHairline()
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

/**
 * Midnight Ink and Ink Glass: words in place of icons, PREV · CHAPTERS · TRANSLATE · SETTINGS · NEXT.
 * MORE opens the page slider and every other reader button.
 */
@Composable
fun EggikuInkReaderBar(
    currentPage: Int,
    totalPages: Int,
    onPrevious: () -> Unit,
    enabledPrevious: Boolean,
    onNext: () -> Unit,
    enabledNext: Boolean,
    onChapters: () -> Unit,
    onTranslate: (() -> Unit)?,
    translateActive: Boolean,
    onSettings: () -> Unit,
    moreOpen: Boolean,
    onToggleMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        EggikuHairlineProgress(currentPage = currentPage, totalPages = totalPages)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            InkWord(stringResource(KMR.strings.gui_reader_prev), enabled = enabledPrevious, onClick = onPrevious)
            InkDot()
            InkWord(stringResource(MR.strings.chapters), onClick = onChapters)
            onTranslate?.let {
                InkDot()
                InkWord(stringResource(KMR.strings.gui_reader_translate), active = translateActive, onClick = it)
            }
            InkDot()
            InkWord(stringResource(MR.strings.action_settings), onClick = onSettings)
            InkDot()
            InkWord(
                stringResource(if (moreOpen) KMR.strings.gui_reader_less else KMR.strings.gui_reader_more),
                active = moreOpen,
                onClick = onToggleMore,
            )
            InkDot()
            InkWord(stringResource(KMR.strings.gui_reader_next), enabled = enabledNext, onClick = onNext)
        }
    }
}

@Composable
private fun RowScope.InkWord(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
) {
    val color = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
        active -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Text(
        text = text.uppercase(),
        style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
        color = color,
        maxLines = 1,
        modifier = Modifier
            .weight(1f, fill = false)
            .clip(RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
    )
}

@Composable
private fun InkDot() {
    Text(
        text = "·",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Aurora GUIs: a round glass chapter button either side of the menu capsule */
@Composable
fun EggikuRoundChapterButton(
    next: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(56.dp)
            .glass(shape = CircleShape, tint = tint),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(
                imageVector = if (next) Icons.Outlined.SkipNext else Icons.Outlined.SkipPrevious,
                contentDescription = stringResource(
                    if (next) MR.strings.action_next_chapter else MR.strings.action_previous_chapter,
                ),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.35f),
            )
        }
    }
}

/**
 * Gallery GUI: one small pill. A ring shows how far through the chapter you are, then four buttons.
 * Tapping the ring opens the page slider and every other reader button.
 */
@Composable
fun EggikuGalleryReaderPill(
    currentPage: Int,
    totalPages: Int,
    currentPageText: String,
    onPrevious: () -> Unit,
    enabledPrevious: Boolean,
    onNext: () -> Unit,
    enabledNext: Boolean,
    onChapters: () -> Unit,
    onSettings: () -> Unit,
    moreOpen: Boolean,
    onToggleMore: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val fraction = if (totalPages > 0) (currentPage.toFloat() / totalPages).coerceIn(0f, 1f) else 0f
    Row(
        modifier = modifier
            .glass(shape = CircleShape, tint = tint)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleMore),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                progress = { fraction },
                modifier = Modifier.size(38.dp),
                strokeWidth = 3.dp,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f),
            )
            Text(
                text = currentPageText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(4.dp))
        val color = MaterialTheme.colorScheme.primary
        IconButton(onClick = onPrevious, enabled = enabledPrevious) {
            Icon(
                imageVector = Icons.Outlined.SkipPrevious,
                contentDescription = stringResource(MR.strings.action_previous_chapter),
                tint = color.copy(alpha = if (enabledPrevious) 1f else 0.35f),
            )
        }
        IconButton(onClick = onChapters) {
            Icon(
                imageVector = Icons.Outlined.FormatListNumbered,
                contentDescription = stringResource(MR.strings.chapters),
                tint = color,
            )
        }
        IconButton(onClick = onSettings) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(MR.strings.action_settings),
                tint = color,
            )
        }
        IconButton(onClick = onNext, enabled = enabledNext) {
            Icon(
                imageVector = Icons.Outlined.SkipNext,
                contentDescription = stringResource(MR.strings.action_next_chapter),
                tint = color.copy(alpha = if (enabledNext) 1f else 0.35f),
            )
        }
        IconButton(onClick = onToggleMore) {
            Icon(
                imageVector = if (moreOpen) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                contentDescription = stringResource(
                    if (moreOpen) KMR.strings.gui_reader_less else KMR.strings.gui_reader_more,
                ),
                tint = color,
            )
        }
    }
}
// KMK <--
