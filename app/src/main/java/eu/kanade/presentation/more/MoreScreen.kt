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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import eu.kanade.presentation.eggling.EgglingCard
import eu.kanade.presentation.more.settings.screen.appearance.EggikuLookScreen
import eu.kanade.presentation.more.settings.screen.appearance.studio.openThemeCustomizer
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.data.achievements.EggikuAchievements
import eu.kanade.tachiyomi.data.achievements.EggikuCompare
import eu.kanade.tachiyomi.data.avatar.EggikuAvatarProgress
import eu.kanade.tachiyomi.data.backup.EggikuBackupHealth
import eu.kanade.tachiyomi.data.eggikuupdate.EggikuUpdates
import eu.kanade.tachiyomi.data.stats.EggikuReadingLog
import eu.kanade.tachiyomi.ui.avatar.EggikuAvatarEditorScreen
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import eu.kanade.tachiyomi.ui.more.EggikuUpdateScreen
import eu.kanade.tachiyomi.ui.stats.EggikuAchievementsScreen
import eu.kanade.tachiyomi.ui.stats.EggikuRankTreeScreen
import eu.kanade.tachiyomi.util.system.EggikuSuperSaver
import eu.kanade.tachiyomi.util.system.openInBrowser
import eu.kanade.tachiyomi.util.system.rememberSuperSaver
import exh.pref.DelegateSourcePreferences
import exh.source.ExhPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import mihon.feature.tutorial.EggikuTutorialScreen
import tachiyomi.core.common.Constants
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.libraryUpdateError.interactor.GetLibraryUpdateErrors
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.TextButton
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
    val nickname by remember { EggikuCompare.nickname() }.collectAsState()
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
    val name = nickname.ifBlank { stringResource(KMR.strings.avatar_title) }
    val week = if (weekSeconds >= 60) weekSeconds.seconds.toDurationString(context, "0m") else "0m"

    val you: @Composable () -> Unit = {
        EggikuMoreSection(stringResource(KMR.strings.more_section_you)) {
            EggikuMoreYou(
                avatar = avatar,
                progress = progress,
                catalog = catalog,
                name = name,
                badges = badges,
                totalBadges = EggikuAchievements.totalCount,
                week = week,
                streak = streak,
                onAchievements = { navigator?.push(EggikuAchievementsScreen()) },
                onRankTree = { navigator?.push(EggikuRankTreeScreen()) },
                onAvatar = { navigator?.push(EggikuAvatarEditorScreen()) },
                onStats = onClickStats,
            )
        }
    }
    val eggling: @Composable () -> Unit = {
        EggikuMoreSection(stringResource(KMR.strings.more_section_eggling)) {
            EgglingCard()
        }
    }
    val reading: @Composable () -> Unit = {
        EggikuMoreSection(stringResource(KMR.strings.more_section_reading)) {
            EggikuMoreActionGrid(actions)
        }
    }
    val look: @Composable () -> Unit = {
        EggikuMoreSection(stringResource(KMR.strings.more_section_look)) {
            EggikuMoreLook(
                onAllThemes = { navigator?.push(EggikuLookScreen()) },
                onMakeYourOwn = { navigator?.openThemeCustomizer() },
            )
        }
    }
    val app: @Composable () -> Unit = {
        EggikuMoreSection(stringResource(KMR.strings.more_section_app)) {
            EggikuMoreList(rows)
        }
    }

    Scaffold { contentPadding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            val pad = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp)
            if (wide) {
                // Unfolded: you and your Eggling on the left, everything else on the right
                Row(modifier = pad, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        you()
                        eggling()
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        reading()
                        look()
                        app()
                    }
                }
            } else {
                Column(modifier = pad, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    you()
                    eggling()
                    reading()
                    look()
                    app()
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
