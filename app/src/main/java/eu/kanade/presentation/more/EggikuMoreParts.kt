package eu.kanade.presentation.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material3.Badge
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.avatar.EggikuAvatarImage
import eu.kanade.presentation.avatar.EggikuRankProgress
import eu.kanade.presentation.avatar.eggikuBranchColor
import eu.kanade.presentation.avatar.eggikuRankTitle
import eu.kanade.tachiyomi.data.avatar.EggikuAvatar
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarCatalog
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarProgress
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.eggikuTutorialTarget
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.EggikuHeroDecoration
import tachiyomi.presentation.core.components.material.LocalEggikuEffect
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

/** Eggiku More tab: your avatar, rank and the two buttons that go with them */
@Composable
internal fun EggikuMoreHero(
    avatar: EggikuAvatar,
    progress: EggikuAvatarProgress,
    catalog: EggikuAvatarCatalog.Catalog,
    name: String,
    centered: Boolean,
    onCustomize: () -> Unit,
    onRankTree: () -> Unit,
    /** Unfolded: one wide banner with the stats and buttons on its right-hand side */
    banner: Boolean = false,
    stats: (@Composable (Modifier) -> Unit)? = null,
) {
    val accent = eggikuBranchColor(progress.standing.branch, MaterialTheme.colorScheme.primary)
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
            val buttons: @Composable () -> Unit = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onCustomize, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            stringResource(KMR.strings.more_customize),
                            modifier = Modifier.padding(start = 6.dp),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(onClick = onRankTree, modifier = Modifier.weight(1f)) {
                        Text(
                            "🌳 " + stringResource(KMR.strings.tree_title),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val details: @Composable () -> Unit = {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = eggikuRankTitle(progress, catalog) +
                            (progress.standing.branch?.let { " · " + stringResource(it.title) } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = accent,
                    )
                    EggikuRankProgress(progress)
                }
                if (banner) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EggikuAvatarImage(
                            avatar = avatar,
                            size = 104.dp,
                            border = progress.border(catalog, avatar),
                            bounce = true,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 18.dp, end = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) { details() }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            stats?.invoke(Modifier.fillMaxWidth())
                            buttons()
                        }
                    }
                } else if (centered) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        EggikuAvatarImage(
                            avatar = avatar,
                            size = 104.dp,
                            border = progress.border(catalog, avatar),
                            bounce = true,
                        )
                        details()
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EggikuAvatarImage(
                            avatar = avatar,
                            size = 84.dp,
                            border = progress.border(catalog, avatar),
                            bounce = true,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) { details() }
                    }
                }
                if (!banner) buttons()
            }
        }
    }
}

/** A small number with a label under it */
@Composable
internal fun EggikuMoreStat(value: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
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
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

data class EggikuMoreAction(
    val icon: ImageVector,
    val label: String,
    val count: Int = 0,
    val onClick: () -> Unit,
)

/** Shortcut tiles, three to a row */
@Composable
internal fun EggikuMoreActionGrid(actions: List<EggikuMoreAction>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { action ->
                    Surface(
                        onClick = action.onClick,
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .weight(1f)
                            .eggikuTutorialTarget(EggikuTutorial.moreTarget(action.label)),
                    ) {
                        Box {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .padding(0.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(13.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(action.icon, contentDescription = null)
                                        }
                                    }
                                }
                                Text(
                                    text = action.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (action.count > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp),
                                ) { Text(action.count.toString()) }
                            }
                        }
                    }
                }
                // Keep the last row's tiles the same width as the others
                repeat(3 - row.size) { Box(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

data class EggikuMoreRow(
    val icon: ImageVector,
    val title: String,
    val summary: String? = null,
    val dot: Color? = null,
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
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        row.dot?.let {
                            Surface(shape = CircleShape, color = it, modifier = Modifier.size(9.dp)) {}
                        }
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

/** Space between sections */
@Composable
internal fun EggikuMoreGap() {
    Box(modifier = Modifier.height(12.dp))
}
// KMK <--
