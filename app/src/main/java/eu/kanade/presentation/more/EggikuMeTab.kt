package eu.kanade.presentation.more

import android.app.Activity
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.exclusiveGui
import eu.kanade.presentation.avatar.EggikuAvatarImage
import eu.kanade.presentation.avatar.eggikuBranchColor
import eu.kanade.presentation.avatar.eggikuRankTitle
import eu.kanade.presentation.eggling.EgglingScreen
import eu.kanade.presentation.eggling.EgglingView
import eu.kanade.presentation.eggling.look
import eu.kanade.presentation.eggling.moodText
import eu.kanade.presentation.eggling.titleText
import eu.kanade.presentation.theme.EggikuCustomTheme
import eu.kanade.presentation.theme.EggikuCustomThemes
import eu.kanade.presentation.theme.EggikuThemePacks
import eu.kanade.presentation.theme.EggikuThemeShuffle
import eu.kanade.presentation.theme.eggikuCustomScheme
import eu.kanade.presentation.theme.eggikuThemeScheme
import eu.kanade.tachiyomi.data.avatar.EggikuAvatar
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarCatalog
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarProgress
import eu.kanade.tachiyomi.data.avatar.EggikuRankTree
import eu.kanade.tachiyomi.data.eggling.Eggling
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.eggikuTutorialTarget
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.runtime.collectAsState as collectAsStateFlow

// KMK -->

/*
 * The Me tab, built to the two mockups: Floating Islands (and Classic) get soft glass cards and a 2x2
 * grid; Aurora gets a centred hero, big theme tiles and a row of number tiles on true black.
 * Everything that used to be on More (Downloads, Settings, Backup...) lives behind the gear.
 */

/** Gold used for "new" things in Aurora, as in the mockup */
private val AuroraGold = Color(0xFFFFD98A)

/** Aurora's frosted card: a faint white fill with a thin white edge */
internal fun Modifier.auroraCard(shape: Shape, fill: Float = 0.08f, edge: Float = 0.16f): Modifier = this
    .clip(shape)
    .background(Color.White.copy(alpha = fill))
    .border(1.dp, Color.White.copy(alpha = edge), shape)

/** The card style for the current GUI */
@Composable
internal fun Modifier.meCard(shape: Shape, aurora: Boolean): Modifier =
    if (aurora) auroraCard(shape) else glass(shape)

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

// ---- Header ----

/** "Me" in big letters and the gear, which opens everything else (Downloads, Settings, Backup...) */
@Composable
internal fun EggikuMeHeader(aurora: Boolean, onMenu: () -> Unit, tutorialIds: List<String>) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(KMR.strings.me_tab),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .weight(1f)
                .padding(start = 2.dp),
        )
        val shape = CircleShape
        // The tutorial's steps for Settings, Backup, Categories... point here now
        var target: Modifier = Modifier
        tutorialIds.forEach { target = target.eggikuTutorialTarget(it) }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .then(target)
                .then(if (aurora) Modifier.auroraCard(shape, fill = 0.10f, edge = 0.18f) else Modifier.glassLite(shape))
                .clickable(onClickLabel = stringResource(KMR.strings.me_menu_title), onClick = onMenu),
        ) {
            Icon(
                Icons.Outlined.Settings,
                contentDescription = stringResource(KMR.strings.me_menu_title),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

// ---- Profile ----

/** Your avatar (tap to edit), your rank, the title you wear and the bar to the next rank */
@Composable
internal fun EggikuMeProfile(
    avatar: EggikuAvatar,
    progress: EggikuAvatarProgress,
    catalog: EggikuAvatarCatalog.Catalog,
    wornTitle: String?,
    newBadges: Int,
    aurora: Boolean,
    onEditAvatar: () -> Unit,
    onTitles: () -> Unit,
    onNewBadges: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val rank = eggikuRankTitle(progress, catalog)
    val standing = progress.standing
    val active = standing.state.activeBranch
    val fraction = standing.xpIntoPoint.toFloat() / EggikuRankTree.XP_PER_POINT
    val animated by animateFloatAsState(
        if (active == null) 0f else fraction,
        LocalEggikuMotion.current.spring(Spring.StiffnessMediumLow),
        label = "me-rank",
    )
    val hint = when {
        active == null -> stringResource(KMR.strings.tree_hint_pick)
        standing.state.isFinished(active) -> stringResource(KMR.strings.tree_hint_finished)
        else -> stringResource(KMR.strings.me_xp_to_next, EggikuRankTree.XP_PER_POINT - standing.xpIntoPoint)
    }
    val wearing = if (wornTitle.isNullOrBlank()) {
        stringResource(KMR.strings.me_wear_a_title)
    } else {
        stringResource(KMR.strings.me_wearing, wornTitle)
    }
    val accent = eggikuBranchColor(active ?: standing.branch, scheme.primary)
    val muted = scheme.onSurfaceVariant

    val avatarButton: @Composable (Dp) -> Unit = { size ->
        // Tapping the avatar goes straight to the editor; the pencil just says so
        // Not clipped, so the pencil can sit on the edge of the circle
        Box(
            modifier = Modifier
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = stringResource(KMR.strings.me_edit_avatar),
                    onClick = onEditAvatar,
                ),
        ) {
            EggikuAvatarImage(
                avatar = avatar,
                size = size,
                border = progress.border(catalog, avatar),
                bounce = true,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(if (aurora) 30.dp else 28.dp)
                    .clip(CircleShape)
                    .background(if (aurora) Color.White else accent)
                    .border(if (aurora) 0.dp else 3.dp, scheme.surface, CircleShape),
            ) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = if (aurora) Color(0xFF14162B) else scheme.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }

    val bar: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(if (aurora) Color.White.copy(alpha = 0.16f) else scheme.onSurface.copy(alpha = 0.10f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animated.coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(
                        if (aurora) {
                            Brush.horizontalGradient(listOf(scheme.primary, scheme.tertiary))
                        } else {
                            Brush.horizontalGradient(listOf(accent, accent))
                        },
                    ),
            )
        }
    }

    val shape = RoundedCornerShape(if (aurora) 30.dp else 26.dp)
    if (aurora) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .auroraCard(shape)
                .eggikuTutorialTarget(EggikuTutorial.MORE_HERO)
                .padding(18.dp),
        ) {
            avatarButton(92.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = rank,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = wearing,
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onTitles)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                bar()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.labelMedium,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (newBadges > 0) {
                        Text(
                            text = " · " + stringResource(KMR.strings.me_new_badges_count, newBadges),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AuroraGold,
                            maxLines = 1,
                            modifier = Modifier.clickable(onClick = onNewBadges),
                        )
                    }
                }
            }
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .glass(shape)
                .eggikuTutorialTarget(EggikuTutorial.MORE_HERO)
                .padding(16.dp),
        ) {
            avatarButton(76.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = rank,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = wearing,
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onTitles)
                        .padding(vertical = 2.dp),
                )
                Spacer(Modifier.height(8.dp))
                bar()
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

// ---- Themes ----

private sealed interface MeTheme {
    val key: String

    data class Built(val theme: AppTheme) : MeTheme {
        override val key = "app:" + theme.name
    }

    data class Custom(val theme: EggikuCustomTheme) : MeTheme {
        override val key = "custom:" + theme.id
    }
}

/** How many themes the bar shows when you haven't hearted many yet */
private const val THEME_BAR_FILL = 8

/**
 * Themes one swipe away: the one you're on first, then your hearted ones, then this GUI's own
 * themes, topped up with a few others so the bar is never empty. "All" opens the full list.
 */
@Composable
internal fun EggikuMeThemes(aurora: Boolean, onAll: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Injekt.get<UiPreferences>() }
    val hearted by remember { prefs.favoriteThemes() }.collectAsState()
    val isDark = isSystemInDarkTheme()
    val darkSwatches = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val gui = eggikuGui
    val current = prefs.effectiveTheme(isDark)
    val activeCustom = prefs.customThemeActiveId().get().takeIf { current == AppTheme.CUSTOM }

    val themes = remember(hearted, current, activeCustom, gui) {
        val customs = EggikuCustomThemes.favorites(prefs)
        val activeCustomTheme = activeCustom?.let { id -> EggikuCustomThemes.all(prefs).firstOrNull { it.id == id } }
        val built = buildList {
            if (current != AppTheme.CUSTOM) add(current)
            addAll(EggikuThemeShuffle.favorites(prefs))
            addAll(AppTheme.entries.filter { it.exclusiveGui == gui })
        }.distinct()
        val list = buildList<MeTheme> {
            activeCustomTheme?.let { add(MeTheme.Custom(it)) }
            customs.filter { it.id != activeCustom }.forEach { add(MeTheme.Custom(it)) }
            built.forEach { add(MeTheme.Built(it)) }
        }.toMutableList()
        if (list.size < THEME_BAR_FILL) {
            AppTheme.entries
                .filter { it.titleRes != null && it.exclusiveGui == null && it != AppTheme.CUSTOM && it !in built }
                .take(THEME_BAR_FILL - list.size)
                .forEach { list += MeTheme.Built(it) }
        }
        list.toList()
    }

    fun isCurrent(item: MeTheme) = when (item) {
        is MeTheme.Built -> activeCustom == null && item.theme == current
        is MeTheme.Custom -> item.theme.id == activeCustom
    }

    fun use(item: MeTheme) {
        if (isCurrent(item)) return
        when (item) {
            is MeTheme.Built -> {
                prefs.setMoreTheme(item.theme, isDark)
                EggikuThemePacks.apply(context, item.theme)
            }
            is MeTheme.Custom -> {
                EggikuCustomThemes.apply(prefs, item.theme)
                prefs.setMoreTheme(AppTheme.CUSTOM, isDark)
            }
        }
        (context as? Activity)?.let { ActivityCompat.recreate(it) }
    }

    @Composable
    fun nameOf(item: MeTheme): String = when (item) {
        is MeTheme.Built -> item.theme.titleRes?.let { stringResource(it) } ?: item.theme.name
        is MeTheme.Custom -> item.theme.name
    }

    @Composable
    fun colorsOf(item: MeTheme): List<Color> {
        val scheme = when (item) {
            is MeTheme.Built -> remember(item, darkSwatches) { eggikuThemeScheme(context, item.theme, darkSwatches) }
            is MeTheme.Custom -> remember(item, darkSwatches) { eggikuCustomScheme(item.theme, darkSwatches) }
        }
        return listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.background)
    }

    val currentName = themes.firstOrNull { isCurrent(it) }?.let { nameOf(it) }
        ?: current.titleRes?.let { stringResource(it) }
        ?: stringResource(KMR.strings.me_themes)

    if (aurora) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAll),
            ) {
                Text(
                    text = stringResource(KMR.strings.me_themes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(KMR.strings.me_themes_current_all, currentName),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(themes, key = { it.key }) { item ->
                    val on = isCurrent(item)
                    val (primary, secondary, tertiary, background) = colorsOf(item)
                    val shape = RoundedCornerShape(22.dp)
                    Box(
                        contentAlignment = Alignment.BottomStart,
                        modifier = Modifier
                            .size(width = 92.dp, height = 76.dp)
                            .alpha(if (on) 1f else 0.88f)
                            .clip(shape)
                            .background(Brush.linearGradient(listOf(background, primary, tertiary.takeIf { it != primary } ?: secondary)))
                            .border(if (on) 2.dp else 1.dp, Color.White.copy(alpha = if (on) 1f else 0.2f), shape)
                            .clickable(onClickLabel = nameOf(item)) { use(item) }
                            .padding(8.dp),
                    ) {
                        Text(
                            text = nameOf(item),
                            style = MaterialTheme.typography.labelMedium.copy(
                                shadow = Shadow(Color.Black.copy(alpha = 0.7f), blurRadius = 8f),
                            ),
                            fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    } else {
        val scheme = MaterialTheme.colorScheme
        val shape = RoundedCornerShape(22.dp)
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(scheme.primaryContainer.copy(alpha = 0.75f), scheme.tertiaryContainer.copy(alpha = 0.75f)),
                    ),
                )
                .padding(vertical = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAll)
                    .padding(horizontal = 16.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(KMR.strings.me_themes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(KMR.strings.me_themes_current, currentName),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onPrimaryContainer.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(KMR.strings.me_themes_all),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                )
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = scheme.primary)
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(themes, key = { it.key }) { item ->
                    val on = isCurrent(item)
                    val (primary, secondary, tertiary, _) = colorsOf(item)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(scheme.surface.copy(alpha = if (on) 1f else 0.7f))
                            .border(2.dp, if (on) scheme.primary else Color.Transparent, CircleShape)
                            .clickable(onClickLabel = nameOf(item)) { use(item) }
                            .padding(start = 6.dp, end = 12.dp),
                    ) {
                        // A three-colour wheel, like a paint swatch
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(
                                        0f to primary,
                                        0.33f to primary,
                                        0.33f to secondary,
                                        0.66f to secondary,
                                        0.66f to tertiary,
                                        1f to tertiary,
                                    ),
                                ),
                        )
                        Text(
                            text = nameOf(item),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

// ---- New badges (Floating Islands) ----

/** The yellow "new badges" strip; Aurora puts this in gold under the bar instead */
@Composable
internal fun EggikuMeBadgeNotice(count: Int, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFFFFF4D6))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = Color(0xFF6B4700),
        )
        Text(
            text = stringResource(KMR.strings.me_new_badges) + " " + stringResource(KMR.strings.me_new_badges_summary),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF4A3200),
            modifier = Modifier.weight(1f),
        )
    }
}

// ---- Tiles ----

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

/** Islands and Classic: a 2 by 2 grid of cards. Aurora: four number tiles in a row */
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
                        .auroraCard(shape, edge = 0.14f)
                        .clickable(onClickLabel = tile.title, onClick = tile.onClick)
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
                                .glass(shape)
                                .clickable(onClickLabel = tile.title, onClick = tile.onClick)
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

// ---- Eggling ----

/** Your Eggling: tap the card for its page, or give it a pat */
@Composable
internal fun EggikuMeEggling(aurora: Boolean) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val state by Eggling.state.collectAsStateFlow()
    LaunchedEffect(Unit) { Eggling.refresh() }
    val current = state ?: return
    val look = remember(current) { current.look() }
    val pet: () -> Unit = { Eggling.update { it.copy(pets = it.pets + 1) } }
    val open = { navigator?.push(EgglingScreen()) }
    val title = current.titleText(context)
    val mood = current.moodText(context)

    if (aurora) {
        val shape = RoundedCornerShape(28.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .clip(shape)
                .background(Brush.linearGradient(listOf(AuroraGold.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f))))
                .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
                .clickable(onClickLabel = title) { open() },
        ) {
            EgglingView(
                look = look,
                onPet = pet,
                hopOnShow = true,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 14.dp)
                    .size(132.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .padding(start = 18.dp, top = 16.dp, end = 130.dp),
            ) {
                Text(
                    text = stringResource(KMR.strings.me_your_eggling).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = AuroraGold,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = mood,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                MePill(text = stringResource(KMR.strings.me_eggling_pet), onClick = pet, color = Color.White, content = Color(0xFF14162B))
            }
        }
    } else {
        val shape = RoundedCornerShape(22.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .glass(shape)
                .clickable(onClickLabel = title) { open() }
                .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)),
            ) {
                EgglingView(look = look, onPet = pet, hopOnShow = true, modifier = Modifier.size(64.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = mood,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MePill(
                text = stringResource(KMR.strings.me_eggling_pet),
                onClick = pet,
                color = MaterialTheme.colorScheme.primary,
                content = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun MePill(text: String, onClick: () -> Unit, color: Color, content: Color) {
    Surface(onClick = onClick, shape = CircleShape, color = color, contentColor = content) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

// ---- Everything else ----

/** Behind the gear: everything that used to sit on the More tab */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EggikuMeMenuSheet(
    actions: List<EggikuMoreAction>,
    rows: List<EggikuMoreRow>,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = stringResource(KMR.strings.me_menu_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            // Picking something closes the sheet, so it isn't still open when you come back
            EggikuMoreSection(stringResource(KMR.strings.more_section_reading)) {
                EggikuMoreActionGrid(
                    actions.map { action ->
                        action.copy(
                            onClick = {
                                onDismiss()
                                action.onClick()
                            },
                        )
                    },
                )
            }
            EggikuMoreSection(stringResource(KMR.strings.more_section_app)) {
                // Switches (Super battery saver) flip in place and keep the sheet open
                EggikuMoreList(
                    rows.map { row ->
                        if (row.checked != null) {
                            row
                        } else {
                            row.copy(
                                onClick = {
                                    onDismiss()
                                    row.onClick()
                                },
                            )
                        }
                    },
                )
            }
        }
    }
}
// KMK <--
