package eu.kanade.presentation.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.avatar.EggikuAvatarImage
import eu.kanade.presentation.avatar.EggikuAvatarViewer
import eu.kanade.presentation.avatar.EggikuRankProgress
import eu.kanade.presentation.avatar.eggikuBranchColor
import eu.kanade.presentation.avatar.eggikuRankTitle
import eu.kanade.presentation.components.EggikuGlyph
import eu.kanade.tachiyomi.data.avatar.EggikuAvatar
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarCatalog
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarProgress
import eu.kanade.tachiyomi.ui.stats.EggikuTitleSlot
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.eggikuTutorialTarget
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.EggikuHeroDecoration
import tachiyomi.presentation.core.components.material.LocalEggikuEffect
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

/** A small grey heading (YOU, READING, LOOK, APP) with its cards under it */
@Composable
internal fun EggikuMoreSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        content()
    }
}

/**
 * Everything about you in one card: avatar and rank, a big Achievements button, the rank tree
 * and avatar editor, and this week's reading
 */
@Composable
internal fun EggikuMoreYou(
    avatar: EggikuAvatar,
    progress: EggikuAvatarProgress,
    catalog: EggikuAvatarCatalog.Catalog,
    name: String,
    badges: Int,
    totalBadges: Int,
    week: String,
    streak: Int,
    onAchievements: () -> Unit,
    onRankTree: () -> Unit,
    onAvatar: () -> Unit,
    onStats: () -> Unit,
) {
    val accent = eggikuBranchColor(progress.standing.branch, MaterialTheme.colorScheme.primary)
    val inner = MaterialTheme.colorScheme.surfaceContainerHighest
    val achievements = stringResource(KMR.strings.ach_title)
    var viewing by rememberSaveable { mutableStateOf(false) }
    if (viewing) {
        EggikuAvatarViewer(
            avatar = avatar,
            progress = progress,
            catalog = catalog,
            name = name,
            onEdit = {
                viewing = false
                onAvatar()
            },
            onDismiss = { viewing = false },
        )
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .eggikuTutorialTarget(EggikuTutorial.MORE_HERO),
    ) {
        // Theme touches behind the card (lanterns, porcelain lines, lamp glow)
        Box {
            EggikuHeroDecoration(Modifier.matchParentSize())
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EggikuAvatarImage(
                        avatar = avatar,
                        size = 76.dp,
                        border = progress.border(catalog, avatar),
                        bounce = true,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClickLabel = stringResource(KMR.strings.avatar_view)) { viewing = true },
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // KMK -->
                        EggikuTitleSlot()
                        // KMK <--
                        Text(
                            text = eggikuRankTitle(progress, catalog) +
                                (progress.standing.branch?.let { " · " + stringResource(it.title) } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        EggikuRankProgress(progress)
                    }
                }

                Surface(
                    onClick = onAchievements,
                    shape = RoundedCornerShape(18.dp),
                    color = inner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .eggikuTutorialTarget(EggikuTutorial.moreTarget(achievements)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 14.dp),
                        ) {
                            Text(
                                text = achievements,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(KMR.strings.more_badges_of, badges, totalBadges),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EggikuMoreTile(
                        icon = Icons.Outlined.AccountTree,
                        title = stringResource(KMR.strings.tree_title),
                        subtitle = stringResource(KMR.strings.more_rank_tree_summary),
                        color = inner,
                        onClick = onRankTree,
                        modifier = Modifier.weight(1f),
                    )
                    EggikuMoreTile(
                        icon = Icons.Outlined.Face,
                        title = stringResource(KMR.strings.more_avatar),
                        subtitle = stringResource(KMR.strings.more_avatar_summary),
                        color = inner,
                        onClick = onAvatar,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.eggikuTutorialTarget(EggikuTutorial.MORE_STATS),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EggikuMorePill(
                        label = stringResource(KMR.strings.more_stat_week),
                        value = week,
                        onClick = onStats,
                        modifier = Modifier.weight(1f),
                    )
                    EggikuMorePill(
                        label = stringResource(KMR.strings.more_stat_streak),
                        value = "$streak",
                        glyph = "🔥",
                        onClick = onStats,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** A label on the left and a number on the right, in one rounded strip */
@Composable
private fun EggikuMorePill(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: String? = null,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (glyph != null) {
                EggikuGlyph(
                    emoji = glyph,
                    size = 16.dp,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                // Old Arcade shows high scores, Deep Space Station shows ship readouts
                fontFamily = when (LocalEggikuEffect.current) {
                    EggikuEffect.OLD_ARCADE,
                    EggikuEffect.DEEP_SPACE_STATION,
                    EggikuEffect.MATRIX,
                    -> FontFamily.Monospace
                    else -> null
                },
                maxLines = 1,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

/** An icon with a title and a short line under it */
@Composable
internal fun EggikuMoreTile(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    alert: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (alert) colors.error else colors.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = color,
        modifier = modifier.eggikuTutorialTarget(EggikuTutorial.moreTarget(title)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (alert) colors.error else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

data class EggikuMoreAction(
    val icon: ImageVector,
    val label: String,
    val subtitle: String? = null,
    val alert: Boolean = false,
    val onClick: () -> Unit,
)

/** The Reading tiles, two to a row */
@Composable
internal fun EggikuMoreActionGrid(actions: List<EggikuMoreAction>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { action ->
                    EggikuMoreTile(
                        icon = action.icon,
                        title = action.label,
                        subtitle = action.subtitle,
                        onClick = action.onClick,
                        alert = action.alert,
                        modifier = Modifier.weight(1f),
                    )
                }
                // Keep a lone last tile the same width as the others
                if (row.size == 1) Box(modifier = Modifier.weight(1f))
            }
        }
    }
}

data class EggikuMoreRow(
    val icon: ImageVector,
    val title: String,
    val summary: String? = null,
    val dot: Color? = null,
    /** On or off for a switch row (Super battery saver); null for a row that opens something */
    val checked: Boolean? = null,
    val onClick: () -> Unit,
)

/** The short list at the bottom: Settings, Backup, About and friends */
@Composable
internal fun EggikuMoreList(rows: List<EggikuMoreRow>) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            rows.forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 52.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
                Surface(
                    onClick = row.onClick,
                    color = Color.Transparent,
                    modifier = Modifier.eggikuTutorialTarget(EggikuTutorial.moreTarget(row.title)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(row.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 16.dp),
                        ) {
                            Text(row.title, style = MaterialTheme.typography.bodyLarge)
                            row.summary?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = if (row.checked != null) 2 else 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        row.dot?.let {
                            Surface(shape = CircleShape, color = it, modifier = Modifier.size(9.dp)) {}
                        }
                        if (row.checked != null) {
                            Switch(
                                checked = row.checked,
                                onCheckedChange = { row.onClick() },
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(start = 10.dp)
                                    .size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
// KMK <--
