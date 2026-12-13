package eu.kanade.presentation.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.avatar.EggikuAvatarImage
import eu.kanade.presentation.avatar.EggikuAvatarViewer
import eu.kanade.presentation.avatar.EggikuRankProgress
import eu.kanade.presentation.avatar.eggikuBranchColor
import eu.kanade.presentation.avatar.eggikuRankTitle
import eu.kanade.tachiyomi.data.avatar.EggikuAvatar
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarCatalog
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarProgress
import eu.kanade.tachiyomi.ui.stats.EggikuTitleSlot
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.eggikuTutorialTarget
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuHeroDecoration
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** Remembers how many badges you'd earned the last time you looked, so the Me tab can say what's new */
object EggikuMeBadges {
    private val store: PreferenceStore by lazy { Injekt.get() }

    fun seenPref() = store.getInt("eggiku_me_badges_seen", -1)

    /** New since you last looked. The first time, everything you have counts as seen */
    fun unseen(earned: Int): Int {
        val pref = seenPref()
        if (pref.get() < 0) pref.set(earned)
        return (earned - pref.get()).coerceAtLeast(0)
    }

    fun markSeen(earned: Int) = seenPref().set(earned)
}

/** "Me" in big letters with a round Settings button */
@Composable
internal fun EggikuMeHeader(onSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(KMR.strings.me_tab),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
        )
        IconButton(
            onClick = onSettings,
            modifier = Modifier
                .size(44.dp)
                .glassLite(CircleShape),
        ) {
            Icon(Icons.Outlined.Settings, contentDescription = stringResource(KMR.strings.me_settings))
        }
    }
}

/** Your avatar with the edit badge, your rank, the title you wear and the bar to the next rank */
@Composable
internal fun EggikuMeProfile(
    avatar: EggikuAvatar,
    progress: EggikuAvatarProgress,
    catalog: EggikuAvatarCatalog.Catalog,
    name: String,
    newBadges: Int,
    aurora: Boolean,
    onEditAvatar: () -> Unit,
    onNewBadges: () -> Unit,
) {
    var viewing by rememberSaveable { mutableStateOf(false) }
    if (viewing) {
        EggikuAvatarViewer(
            avatar = avatar,
            progress = progress,
            catalog = catalog,
            name = name,
            onEdit = {
                viewing = false
                onEditAvatar()
            },
            onDismiss = { viewing = false },
        )
    }
    val accent = eggikuBranchColor(progress.standing.branch, MaterialTheme.colorScheme.primary)
    val rank = eggikuRankTitle(progress, catalog)
    val shape = RoundedCornerShape(if (aurora) 30.dp else 26.dp)
    val avatarSize = if (aurora) 92.dp else 76.dp

    val avatarButton: @Composable () -> Unit = {
        Box {
            EggikuAvatarImage(
                avatar = avatar,
                size = avatarSize,
                border = progress.border(catalog, avatar),
                bounce = true,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClickLabel = stringResource(KMR.strings.avatar_view)) { viewing = true },
            )
            // The little pencil goes straight to the avatar editor
            Surface(
                onClick = onEditAvatar,
                shape = CircleShape,
                color = if (aurora) Color.White else accent,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(if (aurora) 30.dp else 28.dp),
            ) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = stringResource(KMR.strings.me_edit_avatar),
                    tint = if (aurora) Color(0xFF14162B) else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(6.dp),
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glass(shape)
            .eggikuTutorialTarget(EggikuTutorial.MORE_HERO),
    ) {
        EggikuHeroDecoration(Modifier.matchParentSize())
        if (aurora) {
            // Aurora: everything centered, avatar big on top
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                avatarButton()
                Text(
                    text = rank,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                EggikuTitleSlot()
                EggikuRankProgress(progress, modifier = Modifier.fillMaxWidth())
                if (newBadges > 0) {
                    Text(
                        text = stringResource(KMR.strings.me_new_badges_count, newBadges),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFD98A),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onNewBadges)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                avatarButton()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = rank,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    EggikuTitleSlot()
                    EggikuRankProgress(progress)
                }
            }
        }
    }
}

/** The yellow "new badges" strip on Floating Islands and Classic */
@Composable
internal fun EggikuMeBadgeNotice(count: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFFFF4D6),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = Color(0xFF6B4700),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(KMR.strings.me_new_badges),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4A3200),
                )
                Text(
                    text = stringResource(KMR.strings.me_new_badges_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4A3200),
                )
            }
        }
    }
}

/** One of Badges, Rank path, Titles and Stats */
data class EggikuMeTile(
    val title: String,
    /** Islands: the line under the title */
    val summary: String,
    /** Aurora: the big number */
    val value: String,
    /** Aurora: the small label under the number */
    val label: String,
    val tutorialTarget: String? = null,
    val onClick: () -> Unit,
)

/** Islands and Classic: a 2 by 2 grid. Aurora: four compact number tiles in a row */
@Composable
internal fun EggikuMeTiles(tiles: List<EggikuMeTile>, aurora: Boolean) {
    if (aurora) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            tiles.forEach { tile ->
                val shape = RoundedCornerShape(20.dp)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .glassLite(shape)
                        .clickable(onClick = tile.onClick)
                        .tutorial(tile.tutorialTarget)
                        .padding(horizontal = 6.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = tile.value,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = tile.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { tile ->
                        val shape = RoundedCornerShape(22.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .glassLite(shape)
                                .clickable(onClick = tile.onClick)
                                .tutorial(tile.tutorialTarget)
                                .padding(14.dp),
                        ) {
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = tile.summary,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Modifier.tutorial(id: String?): Modifier = if (id == null) this else eggikuTutorialTarget(id)

// KMK <--
