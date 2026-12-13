package eu.kanade.presentation.more

import android.app.Activity
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.avatar.rememberEggikuAvatarCatalog
import eu.kanade.presentation.avatar.rememberMyEggikuAvatar
import eu.kanade.presentation.components.EggikuLeafEgg
import eu.kanade.presentation.more.settings.screen.appearance.EggikuLookScreen
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.data.achievements.EggikuAchievements
import eu.kanade.tachiyomi.data.achievements.EggikuTitles
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarProgress
import eu.kanade.tachiyomi.data.avatar.EggikuRankTree
import eu.kanade.tachiyomi.data.backup.EggikuBackupHealth
import eu.kanade.tachiyomi.data.eggikuupdate.EggikuUpdates
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog
import eu.kanade.tachiyomi.ui.avatar.EggikuAvatarEditorScreen
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import eu.kanade.tachiyomi.ui.more.EggikuUpdateScreen
import eu.kanade.tachiyomi.ui.stats.EggikuAchievementsScreen
import eu.kanade.tachiyomi.ui.stats.EggikuRankTreeScreen
import eu.kanade.tachiyomi.ui.stats.EggikuTitlesSheet
import eu.kanade.tachiyomi.util.system.EggikuSuperSaver
import eu.kanade.tachiyomi.util.system.openInBrowser
import eu.kanade.tachiyomi.util.system.rememberSuperSaver
import exh.pref.DelegateSourcePreferences
import exh.source.ExhPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.EggikuTutorialScreen
import tachiyomi.core.common.Constants
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.libraryUpdateError.interactor.GetLibraryUpdateErrors
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.TextButton
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.seconds

@Composable
fun MoreScreen(
    downloadQueueStateProvider: () -> DownloadQueueState,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    // SY -->
    showNavUpdates: Boolean,
    showNavHistory: Boolean,
    // SY <--
    onClickDownloadQueue: () -> Unit,
    onClickCategories: () -> Unit,
    onClickStats: () -> Unit,
    onClickDataAndStorage: () -> Unit,
    onClickSettings: () -> Unit,
    onClickAbout: () -> Unit,
    onClickBatchAdd: () -> Unit,
    onClickUpdates: () -> Unit,
    onClickHistory: () -> Unit,
    // KMK -->
    onClickLibraryUpdateErrors: () -> Unit,
    // KMK <--
) {
    // SY -->
    val exhPreferences = remember { Injekt.get<ExhPreferences>() }
    val delegateSourcePreferences = remember { Injekt.get<DelegateSourcePreferences>() }
    // SY <--

    // KMK -->
    // Eggiku More tab: four labeled sections (You, Reading, Look, App) so things are easy to find.
    // Downloaded only and Incognito moved to Settings (Library and Privacy).
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val catalog = rememberEggikuAvatarCatalog()
    val avatar = rememberMyEggikuAvatar()
    val earned by remember { EggikuAchievements.earnedPref() }.collectAsState()
    val readingChapters by remember { EggikuAchievements.readingChaptersPref() }.collectAsState()
    val progress = remember(earned, readingChapters) { EggikuAvatarProgress.mine() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val initialStats = remember { EggikuReadingLog.today() to EggikuReadingLog.all() }
    val (today, log) = produceState(initialStats, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            combine(EggikuReadingLog.changes, EggikuReadingLog.dayStartHour().changes()) { _, hour -> hour }
                .collectLatest { hour ->
                    while (true) {
                        val now = ZonedDateTime.now()
                        val readingDay = EggikuReadingLog.today(now.toLocalDateTime(), hour)
                        value = readingDay to EggikuReadingLog.all()

                        val nowInstant = now.toInstant()
                        val start = readingDay.plusDays(1).atStartOfDay().plusHours(hour.toLong()).atZone(now.zone)
                        val rollover = if (start.toInstant().isAfter(nowInstant)) {
                            start.toInstant()
                        } else {
                            start.withLaterOffsetAtOverlap().toInstant()
                        }
                        // A clock change can skip or repeat the reading-day boundary.
                        val transition = now.zone.rules.nextTransition(nowInstant)?.instant
                        val wakeAt = minOf(rollover, transition ?: rollover)
                        delay(Duration.between(Instant.now(), wakeAt).toMillis().coerceAtLeast(1L))
                    }
                }
        }
    }.value
    val weekSeconds = remember(log, today) {
        EggikuReadingLog.sum(log, EggikuReadingLog.weekStart(today), today).seconds
    }
    val streak = remember(log, today) { EggikuReadingLog.streak(log, today).current }
    val badges = remember(earned) { EggikuAchievements.earned().size.coerceAtMost(EggikuAchievements.totalCount) }
    val errors by remember { Injekt.get<GetLibraryUpdateErrors>().subscribe() }.collectAsState(initial = emptyList())
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val theme by uiPreferences.appTheme().collectAsState()
    val backupPreferences = remember { Injekt.get<BackupPreferences>() }
    val lastBackup by backupPreferences.lastBackupTime().collectAsState()
    val backupInterval by backupPreferences.backupInterval().collectAsState()
    val backupError by backupPreferences.lastBackupError().collectAsState()
    val cloudError by backupPreferences.cloudCopyLastError().collectAsState()
    val available by EggikuUpdates.availableTag().collectAsState()
    val seenTag by EggikuUpdates.lastSeenTag().collectAsState()
    val pending = when (val queue = downloadQueueStateProvider()) {
        DownloadQueueState.Stopped -> 0
        is DownloadQueueState.Paused -> queue.pending
        is DownloadQueueState.Downloading -> queue.pending
    }

    // Simpler More tab: everything sits under one of four headings (You, Reading, Look, App)
    val actions = buildList {
        add(
            EggikuMoreAction(
                Icons.Outlined.GetApp,
                stringResource(KMR.strings.more_downloads),
                subtitle = if (pending > 0) {
                    stringResource(KMR.strings.more_downloads_waiting, pending)
                } else {
                    stringResource(KMR.strings.more_downloads_none)
                },
                onClick = onClickDownloadQueue,
            ),
        )
        add(
            EggikuMoreAction(
                Icons.Outlined.QueryStats,
                stringResource(MR.strings.label_stats),
                subtitle = stringResource(KMR.strings.more_stats_summary),
                onClick = onClickStats,
            ),
        )
        add(
            EggikuMoreAction(
                Icons.AutoMirrored.Outlined.Label,
                stringResource(MR.strings.categories),
                subtitle = stringResource(KMR.strings.more_categories_summary),
                onClick = onClickCategories,
            ),
        )
        // Only there when something went wrong
        if (errors.isNotEmpty()) {
            add(
                EggikuMoreAction(
                    Icons.Outlined.NewReleases,
                    stringResource(KMR.strings.more_errors),
                    subtitle = stringResource(KMR.strings.more_errors_summary, errors.size),
                    alert = true,
                    onClick = onClickLibraryUpdateErrors,
                ),
            )
        }
        // SY -->
        if (!showNavUpdates) {
            add(EggikuMoreAction(Icons.Outlined.NewReleases, stringResource(MR.strings.label_recent_updates), onClick = onClickUpdates))
        }
        if (!showNavHistory) {
            add(EggikuMoreAction(Icons.Outlined.History, stringResource(MR.strings.label_recent_manga), onClick = onClickHistory))
        }
        if (exhPreferences.isHentaiEnabled().get() || delegateSourcePreferences.delegateSources().get()) {
            add(EggikuMoreAction(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(SYMR.strings.eh_batch_add), onClick = onClickBatchAdd))
        }
        // SY <--
    }
    val health = EggikuBackupHealth.level(lastBackup, backupInterval, backupError, cloudError)
    val superSaver = rememberSuperSaver()
    val rows = listOf(
        // For road trips: stops animations and background work until it's turned off again
        EggikuMoreRow(
            EggikuLeafEgg,
            stringResource(KMR.strings.super_saver),
            summary = stringResource(
                if (superSaver) KMR.strings.super_saver_on_summary else KMR.strings.super_saver_off_summary,
            ),
            checked = superSaver,
            onClick = { EggikuSuperSaver.set(context as? Activity, !superSaver) },
        ),
        EggikuMoreRow(
            Icons.Outlined.Settings,
            stringResource(MR.strings.label_settings),
            summary = theme.titleRes?.let { stringResource(it) },
            onClick = onClickSettings,
        ),
        EggikuMoreRow(
            Icons.Outlined.CloudUpload,
            stringResource(KMR.strings.more_backup),
            summary = if (lastBackup > 0) relativeTimeSpanString(lastBackup) else stringResource(KMR.strings.more_backup_never),
            dot = when (health) {
                EggikuBackupHealth.Level.GOOD -> Color(0xFF7FAF6E)
                EggikuBackupHealth.Level.WARNING -> Color(0xFFE0B040)
                EggikuBackupHealth.Level.PROBLEM -> Color(0xFFE05A4F)
            },
            onClick = onClickDataAndStorage,
        ),
        EggikuMoreRow(
            Icons.Outlined.SystemUpdate,
            stringResource(KMR.strings.eggiku_updates),
            summary = if (available.isNotEmpty() && available != seenTag) {
                stringResource(KMR.strings.eggiku_update_new_build)
            } else {
                stringResource(KMR.strings.eggiku_update_based_on, EggikuUpdates.baseVersion)
            },
            onClick = { navigator?.push(EggikuUpdateScreen()) },
        ),
        // Help used to open Komikku's website; the tutorial walks through Eggiku itself
        EggikuMoreRow(
            Icons.Outlined.School,
            stringResource(KMR.strings.tutorial_title),
            summary = stringResource(KMR.strings.tutorial_more_summary),
            onClick = { navigator?.push(EggikuTutorialScreen()) },
        ),
        EggikuMoreRow(Icons.Outlined.Info, stringResource(MR.strings.pref_category_about), onClick = onClickAbout),
    )
    val week = if (weekSeconds >= 60) weekSeconds.seconds.toDurationString(context, "0m") else "0m"

    // Me tab: you up top, then themes, your shortcuts, the four tiles and your Eggling
    val aurora = eggikuGui == EggikuGui.AURORA
    val seenBadges by remember { EggikuMeBadges.seenPref() }.collectAsState()
    LaunchedEffect(Unit) { EggikuMeBadges.unseen(badges) }
    val newBadges = if (seenBadges < 0) 0 else (badges - seenBadges).coerceAtLeast(0)
    val openAchievements = {
        EggikuMeBadges.markSeen(badges)
        navigator?.push(EggikuAchievementsScreen())
        Unit
    }
    var titlesVersion by remember { mutableIntStateOf(0) }
    val titles by produceState<EggikuTitles.Snapshot?>(null, titlesVersion, earned) {
        value = withIOContext { runCatching { EggikuTitles.snapshot(context) }.getOrNull() }
    }
    var showTitles by rememberSaveable { mutableStateOf(false) }
    titles?.takeIf { showTitles }?.let { snapshot ->
        EggikuTitlesSheet(
            snapshot = snapshot,
            onWear = { key ->
                EggikuTitles.wornPref().set(key)
                showTitles = false
                titlesVersion++
            },
            onDismiss = { showTitles = false },
        )
    }
    val treeState = progress.standing.state
    val branch = treeState.activeBranch ?: progress.standing.branch
    val branchSteps = branch?.let { treeState.steps(it) } ?: 0
    val achievementsLabel = stringResource(KMR.strings.ach_title)
    val tiles = listOf(
        EggikuMeTile(
            title = stringResource(KMR.strings.me_badges),
            summary = stringResource(KMR.strings.more_badges_of, badges, EggikuAchievements.totalCount),
            value = "$badges",
            label = stringResource(KMR.strings.me_badges),
            tutorialTarget = EggikuTutorial.moreTarget(achievementsLabel),
            onClick = openAchievements,
        ),
        EggikuMeTile(
            title = stringResource(KMR.strings.me_rank_path),
            summary = if (branch == null) {
                stringResource(KMR.strings.me_rank_path_pick)
            } else {
                stringResource(
                    KMR.strings.me_rank_path_summary,
                    stringResource(branch.title),
                    branchSteps,
                    EggikuRankTree.STEPS_PER_BRANCH,
                )
            },
            value = if (branch == null) "–" else "$branchSteps/${EggikuRankTree.STEPS_PER_BRANCH}",
            label = stringResource(KMR.strings.me_rank_path),
            onClick = { navigator?.push(EggikuRankTreeScreen()) },
        ),
        EggikuMeTile(
            title = stringResource(KMR.strings.me_titles),
            summary = stringResource(KMR.strings.me_titles_summary, titles?.earnedCount ?: 0),
            value = "${titles?.earnedCount ?: 0}",
            label = stringResource(KMR.strings.me_titles),
            onClick = {
                titlesVersion++
                showTitles = true
            },
        ),
        EggikuMeTile(
            title = stringResource(KMR.strings.me_stats),
            summary = stringResource(KMR.strings.me_stats_summary, week),
            value = week,
            label = stringResource(KMR.strings.me_this_week),
            tutorialTarget = EggikuTutorial.MORE_STATS,
            onClick = onClickStats,
        ),
    )

    // Everything that isn't about you lives behind the gear
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    if (menuOpen) {
        EggikuMeMenuSheet(actions = actions, rows = rows, onDismiss = { menuOpen = false })
    }
    // The tutorial's steps for these used to point at rows on More; now they point at the gear
    val menuTutorialIds = listOf(
        EggikuTutorial.moreTarget(stringResource(MR.strings.categories)),
        EggikuTutorial.moreTarget(stringResource(KMR.strings.more_backup)),
        EggikuTutorial.moreTarget(stringResource(KMR.strings.eggiku_updates)),
        EggikuTutorial.moreTarget(stringResource(MR.strings.label_settings)),
        EggikuTutorial.moreTarget(stringResource(KMR.strings.more_errors)),
    ).takeIf { !menuOpen }.orEmpty()
    val openEditor = { navigator?.push(EggikuAvatarEditorScreen()) }
    val openTitles = {
        titlesVersion++
        showTitles = true
    }

    val header: @Composable () -> Unit = {
        EggikuMeHeader(aurora = aurora, onMenu = { menuOpen = true }, tutorialIds = menuTutorialIds)
    }
    val profile: @Composable () -> Unit = {
        EggikuMeProfile(
            avatar = avatar,
            progress = progress,
            catalog = catalog,
            wornTitle = titles?.worn?.name,
            newBadges = if (aurora) newBadges else 0,
            aurora = aurora,
            onEditAvatar = { openEditor() },
            onTitles = openTitles,
            onNewBadges = openAchievements,
        )
    }
    val themes: @Composable () -> Unit = {
        EggikuMeThemes(aurora = aurora, onAll = { navigator?.push(EggikuLookScreen()) })
    }
    val shortcuts: @Composable () -> Unit = { EggikuMeShortcutRow(aurora = aurora) }
    val badgeNotice: @Composable () -> Unit = {
        if (!aurora && newBadges > 0) EggikuMeBadgeNotice(count = newBadges, onClick = openAchievements)
    }
    val tileGrid: @Composable () -> Unit = { EggikuMeTiles(tiles, aurora) }
    val eggling: @Composable () -> Unit = { EggikuMeEggling(aurora) }

    Scaffold { contentPadding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            val pad = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
            val gap = Arrangement.spacedBy(if (aurora) 14.dp else 12.dp)
            if (wide) {
                // Unfolded: you and your Eggling on the left, themes, shortcuts and tiles on the right
                Column(modifier = pad, verticalArrangement = gap) {
                    header()
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = gap) {
                            profile()
                            badgeNotice()
                            eggling()
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = gap) {
                            themes()
                            shortcuts()
                            tileGrid()
                        }
                    }
                }
            } else {
                // The mockup's order, top to bottom
                Column(modifier = pad, verticalArrangement = gap) {
                    header()
                    profile()
                    themes()
                    shortcuts()
                    badgeNotice()
                    tileGrid()
                    eggling()
                }
            }
        }
    }
    // KMK <--
}

// KMK -->
@Composable
fun Sponsor() {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = MaterialTheme.padding.medium),
        horizontalArrangement = Arrangement.Center,
    ) {
        TextButton(
            onClick = { context.openInBrowser(Constants.SPONSOR) },
            modifier = Modifier
                .border(
                    width = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.small,
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = stringResource(KMR.strings.sponsor_me),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(KMR.strings.sponsor_me),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SponsorPreview() {
    TachiyomiPreviewTheme {
        Surface(
            modifier = Modifier
                .fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 0.dp,
        ) {
            Sponsor()
        }
    }
}
// KMK <--
