package eu.kanade.tachiyomi.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.avatar.EggikuAvatarImage
import eu.kanade.presentation.avatar.eggikuColor
import eu.kanade.presentation.avatar.eggikuRankTitle
import eu.kanade.presentation.avatar.rememberEggikuAvatarCatalog
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.EggikuGlyph
import eu.kanade.presentation.components.EggikuGlyphText
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.achievements.EggikuAchievements
import eu.kanade.tachiyomi.data.achievements.EggikuCompare
import eu.kanade.tachiyomi.data.avatar.EggikuAvatar
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarProgress
import eu.kanade.tachiyomi.data.shelves.EggikuForYou
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

// KMK -->
/** Eggiku: your achievements next to a friend's, ladder by ladder */
class EggikuCompareScreen(private val friend: EggikuCompare.Profile) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val me by produceState<EggikuCompare.Profile?>(null) {
            value = withIOContext {
                // Their best-rated series feed your "More like this"
                EggikuForYou.rememberFriend(friend)
                EggikuForYou.refreshMyTopTitles()
                val facts = EggikuAchievements.facts()
                EggikuAchievements.checkNew(facts)
                EggikuCompare.mine(facts)
            }
        }
        val friendName = friend.name.ifBlank { stringResource(KMR.strings.compare_friend) }
        val myName = me?.name?.ifBlank { null } ?: stringResource(KMR.strings.compare_you)

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.compare_title, friendName),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            val mine = me ?: run {
                LoadingScreen(Modifier.padding(padding))
                return@Scaffold
            }
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Header(myName, mine, Modifier.weight(1f))
                        Header(friendName, friend, Modifier.weight(1f))
                    }
                }
                items(EggikuAchievements.ladders, key = { it.key }) { ladder ->
                    val a = mine.tiers[ladder.key] ?: 0
                    val b = friend.tiers[ladder.key] ?: 0
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            EggikuGlyphText(
                                emoji = ladder.emoji,
                                text = stringResource(ladder.title),
                                style = MaterialTheme.typography.titleSmall,
                                iconTint = MaterialTheme.colorScheme.primary,
                            )
                            Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Side(ladder, a, leading = a > b, Modifier.weight(1f))
                                Text("vs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Side(ladder, b, leading = b > a, Modifier.weight(1f))
                            }
                        }
                    }
                }
                item {
                    val shared = mine.badges.intersect(friend.badges.toSet()).size
                    Text(
                        text = stringResource(KMR.strings.compare_badges, mine.badges.size, friend.badges.size, shared),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
        }
    }

    @Composable
    private fun Header(name: String, profile: EggikuCompare.Profile, modifier: Modifier) {
        val catalog = rememberEggikuAvatarCatalog()
        val avatar = profile.avatar ?: EggikuAvatar()
        val progress = remember(profile) { EggikuAvatarProgress.from(profile) }
        val rank = progress.rank(catalog)
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            EggikuAvatarImage(avatar = avatar, size = 104.dp, border = progress.border(catalog, avatar))
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                // KMK -->
                text = eggikuRankTitle(progress, catalog) + " · " + stringResource(KMR.strings.avatar_xp, progress.xp),
                // KMK <--
                style = MaterialTheme.typography.labelMedium,
                color = eggikuColor(rank?.accent, MaterialTheme.colorScheme.onSurfaceVariant),
            )
            Text(stringResource(KMR.strings.ach_count, profile.earned, profile.total), style = MaterialTheme.typography.bodySmall)
        }
    }

    @Composable
    private fun Side(ladder: EggikuAchievements.Ladder, tiers: Int, leading: Boolean, modifier: Modifier) {
        Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (tiers > 0) stringResource(ladder.tierName(tiers - 1)) else "–",
                color = if (tiers > 0) ladder.metal(tiers - 1).color else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (leading) FontWeight.Bold else null,
                textAlign = TextAlign.Center,
                fontSize = 15.sp,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$tiers/${ladder.thresholds.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (leading) {
                    EggikuGlyph(
                        emoji = "👑",
                        size = 13.dp,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
}
// KMK <--
