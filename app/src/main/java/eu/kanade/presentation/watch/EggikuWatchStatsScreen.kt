package eu.kanade.presentation.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.watch.EggikuWatchStats
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

// KMK -->

/** What you've watched on EggFlix: total time, the last week and year, your shows and genres */
class EggikuWatchStatsScreen : Screen() {

    @Composable
    override fun Content() {
        EggflixTheme { Body() }
    }

    @Composable
    private fun Body() {
        val navigator = LocalNavigator.currentOrThrow
        val jellyfin = rememberJellyfin()
        var attempt by remember { mutableIntStateOf(0) }
        val result by produceState<Result<EggikuWatchStats>?>(null, attempt) {
            value = null
            value = try {
                val watched = jellyfin.watched()
                Result.success(withContext(Dispatchers.Default) { EggikuWatchStats.of(watched, LocalDate.now(), ZoneId.systemDefault()) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(title = stringResource(KMR.strings.watch_stats), navigateUp = navigator::pop, scrollBehavior = scrollBehavior)
            },
        ) { padding ->
            val loaded = result
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when {
                    loaded == null -> CircularProgressIndicator(color = EggflixColors.accent)
                    loaded.isFailure -> PagesFailed(onRetry = { attempt++ })
                    loaded.getOrThrow().isEmpty -> Text(
                        stringResource(KMR.strings.watch_stats_empty),
                        color = EggflixColors.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(32.dp),
                    )
                    else -> WatchStatsContent(loaded.getOrThrow(), padding)
                }
            }
        }
    }
}

@Composable
internal fun WatchStatsContent(stats: EggikuWatchStats, padding: PaddingValues) {
    // One column folded, two unfolded
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(320.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = padding.calculateTopPadding() + 8.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp,
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "total", span = StaggeredGridItemSpan.FullLine) { TotalCard(stats) }
        item(key = "week") {
            BarsCard(
                title = stringResource(KMR.strings.watch_stats_week),
                bars = stats.week.map { (day, ms) ->
                    Bar(
                        label = day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                        name = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                        ms = ms,
                    )
                },
            )
        }
        item(key = "year") {
            BarsCard(
                title = stringResource(KMR.strings.watch_stats_year),
                bars = stats.months.map { (month, ms) ->
                    Bar(
                        label = month.month.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()) + " " + month.year,
                        ms = ms,
                    )
                },
            )
        }
        stats.binge?.let { binge ->
            item(key = "binge") {
                StatsCard(stringResource(KMR.strings.watch_stats_binge)) {
                    Text(
                        stringResource(
                            KMR.strings.watch_stats_binge_text,
                            binge.episodes,
                            binge.show,
                            binge.day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                        ),
                        color = EggflixColors.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        if (stats.shows.isNotEmpty()) {
            item(key = "shows") {
                StatsCard(stringResource(KMR.strings.watch_stats_top_shows)) {
                    val jellyfin = rememberJellyfin()
                    val most = stats.shows.first().ms
                    stats.shows.take(8).forEach { show ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                            WatchImage(
                                jellyfin.posterUrl(show.sample, 160),
                                Modifier
                                    .width(38.dp)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(EggflixColors.raised),
                            )
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                RankedBar(show.name, formatWatched(show.ms), show.ms.toFloat() / most.coerceAtLeast(1))
                            }
                        }
                    }
                }
            }
        }
        if (stats.genres.isNotEmpty()) {
            item(key = "genres") {
                StatsCard(stringResource(KMR.strings.watch_stats_genres)) {
                    val most = stats.genres.first().second
                    stats.genres.take(6).forEach { (genre, ms) ->
                        Column(Modifier.padding(vertical = 6.dp)) {
                            RankedBar(genre, formatWatched(ms), ms.toFloat() / most.coerceAtLeast(1))
                        }
                    }
                }
            }
        }
        item(key = "note", span = StaggeredGridItemSpan.FullLine) {
            Text(
                stringResource(KMR.strings.watch_stats_note),
                color = EggflixColors.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun StatsCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(EggflixColors.surface)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            title,
            color = EggflixColors.muted,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        content()
    }
}

@Composable
private fun TotalCard(stats: EggikuWatchStats) {
    StatsCard(stringResource(KMR.strings.watch_stats_total)) {
        val hours = stats.totalMs / 3_600_000
        Text(
            if (hours >= 24) {
                stringResource(KMR.strings.watch_stats_days, (hours / 24).toInt(), (hours % 24).toInt())
            } else {
                stringResource(KMR.strings.watch_stats_hours, hours.toInt(), (stats.totalMs / 60_000 % 60).toInt())
            },
            color = EggflixColors.text,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
        )
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            listOf(
                stats.movies to KMR.strings.watch_stats_movies,
                stats.episodes to KMR.strings.watch_stats_episodes,
                stats.showCount to KMR.strings.watch_stats_shows,
            ).forEach { (count, label) ->
                Column {
                    Text(
                        "%,d".format(count),
                        color = EggflixColors.text,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(stringResource(label), color = EggflixColors.muted, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private data class Bar(val label: String, val name: String, val ms: Long)

/** One color, thin bars from a shared baseline. The line on top is the whole stretch, or the bar you tapped. */
@Composable
private fun BarsCard(title: String, bars: List<Bar>) {
    var picked by remember(bars) { mutableStateOf<Int?>(null) }
    StatsCard(title) {
        val total = bars.sumOf { it.ms }
        val shown = picked?.let(bars::get)
        Text(
            when {
                shown != null -> "${shown.name} · ${formatWatched(shown.ms)}"
                total == 0L -> stringResource(KMR.strings.watch_stats_nothing)
                else -> formatWatched(total)
            },
            color = EggflixColors.text,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val most = bars.maxOf { it.ms }.coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(132.dp)) {
            bars.forEachIndexed { index, bar ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    // The whole column takes the tap, not just the bar
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, indication = null) { picked = index.takeIf { it != picked } }
                        .semantics(mergeDescendants = true) { contentDescription = "${bar.name}, ${formatWatched(bar.ms)}" },
                ) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.6f)
                                .widthIn(max = 24.dp)
                                // Days with nothing keep a hair of a bar, so the row still reads as a row
                                .then(if (bar.ms > 0) Modifier.fillMaxHeight((bar.ms.toFloat() / most).coerceAtLeast(0.03f)) else Modifier.height(2.dp))
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(
                                    when {
                                        bar.ms == 0L -> EggflixColors.text.copy(alpha = 0.16f)
                                        picked == null || picked == index -> EggflixColors.accent
                                        else -> EggflixColors.accent.copy(alpha = 0.4f)
                                    },
                                ),
                        )
                    }
                    Text(
                        bar.label,
                        color = if (picked == index) EggflixColors.text else EggflixColors.muted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RankedBar(name: String, value: String, share: Float) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            name,
            color = EggflixColors.text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(value, color = EggflixColors.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 8.dp))
    }
    Box(
        Modifier
            .padding(top = 5.dp)
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(EggflixColors.text.copy(alpha = 0.1f)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(share.coerceIn(0.02f, 1f))
                .clip(RoundedCornerShape(3.dp))
                .background(EggflixColors.accent),
        )
    }
}

private fun formatWatched(ms: Long): String = formatRuntime(ms) ?: "0m"
// KMK <--
