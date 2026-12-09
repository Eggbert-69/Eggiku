package eu.kanade.presentation.manga.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.data.rating.EggikuRatings
import eu.kanade.tachiyomi.source.model.SManga
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.history.interactor.GetHistory
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.eggikuInkLabel
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration.Companion.milliseconds
import tachiyomi.domain.manga.model.MangaCover as MangaCoverModel

// KMK -->

/** What the title page's top shows about where you are in a series */
data class EggikuTitleProgress(val read: Int, val total: Int, val started: Boolean)

@Composable
private fun statusText(status: Long): String? = when (status) {
    SManga.ONGOING.toLong() -> stringResource(MR.strings.ongoing)
    SManga.COMPLETED.toLong() -> stringResource(MR.strings.completed)
    SManga.LICENSED.toLong() -> stringResource(MR.strings.licensed)
    SManga.PUBLISHING_FINISHED.toLong() -> stringResource(MR.strings.publishing_finished)
    SManga.CANCELLED.toLong() -> stringResource(MR.strings.cancelled)
    SManga.ON_HIATUS.toLong() -> stringResource(MR.strings.on_hiatus)
    else -> null
}

/**
 * The top of a title page for each GUI, in place of the usual cover-and-title box:
 * Floating Islands has a header in the cover's color with a glass stats row, Midnight Ink a huge serif
 * title over thin lines, Aurora a frosted sheet over the cover. Each has a big Continue button.
 * Everything else on the page (rating, buttons, description, Eggiku cards, chapters) stays below.
 */
@Composable
fun EggikuGuiTitleHero(
    gui: EggikuGui,
    manga: Manga,
    sourceName: String,
    progress: EggikuTitleProgress,
    appBarPadding: Dp,
    onContinue: () -> Unit,
    onCoverClick: () -> Unit,
    onSourceClick: () -> Unit,
) {
    val context = LocalContext.current
    val cover = remember(manga.id, manga.thumbnailUrl, manga.coverLastModified) {
        MangaCoverModel(
            mangaId = manga.id,
            sourceId = manga.source,
            isMangaFavorite = manga.favorite,
            ogUrl = manga.thumbnailUrl,
            lastModified = manga.coverLastModified,
        )
    }
    val readMs by produceState(0L, manga.id) {
        value = withIOContext {
            runCatching { Injekt.get<GetHistory>().await(manga.id).sumOf { it.readDuration } }.getOrDefault(0L)
        }
    }
    val ratings by EggikuRatings.pref().collectAsState()
    val stars = remember(ratings, manga.id) { EggikuRatings.parse(ratings)[manga.id] ?: 0 }
    val stats = listOf(
        (if (readMs >= 1_000) readMs.milliseconds.toDurationString(context, "") else "—") to
            stringResource(KMR.strings.gui_stat_read_time),
        "${progress.read}/${progress.total}" to stringResource(KMR.strings.gui_stat_chapters),
        (if (stars > 0) "★ $stars" else "—") to stringResource(KMR.strings.gui_stat_rating),
    )
    val kicker = listOfNotNull(statusText(manga.status), sourceName).joinToString(" · ")
    val continueText = stringResource(if (progress.started) MR.strings.action_resume else MR.strings.action_start)
    val glowTarget = cover.vibrantCoverColor?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    val glow by animateColorAsState(glowTarget, label = "titleGlow")
    when (gui) {
        EggikuGui.MIDNIGHT_INK -> InkHero(
            manga, cover, kicker, stats, continueText, appBarPadding, onContinue, onCoverClick, onSourceClick,
        )
        EggikuGui.AURORA -> AuroraHero(
            manga, cover, glow, kicker, stats, continueText, appBarPadding, onContinue, onCoverClick, onSourceClick,
        )
        else -> IslandsHero(
            manga, cover, glow, kicker, stats, continueText, appBarPadding, onContinue, onCoverClick, onSourceClick,
        )
    }
}

@Composable
private fun ContinueButton(
    text: String,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(onClick = onClick),
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
        Text(
            text = text,
            color = content,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun GenreChips(manga: Manga, modifier: Modifier = Modifier) {
    val genres = manga.genre.orEmpty().take(3)
    if (genres.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.horizontalScroll(rememberScrollState())) {
        genres.forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .glass(shape = RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
    }
}

/** Floating Islands: header in the cover's color, cover beside the title, a glass stats row */
@Composable
private fun IslandsHero(
    manga: Manga,
    cover: MangaCoverModel,
    glow: Color,
    kicker: String,
    stats: List<Pair<String, String>>,
    continueText: String,
    appBarPadding: Dp,
    onContinue: () -> Unit,
    onCoverClick: () -> Unit,
    onSourceClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(appBarPadding + 260.dp)
                .background(Brush.verticalGradient(listOf(glow.copy(alpha = 0.85f), glow.copy(alpha = 0.35f), Color.Transparent))),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = appBarPadding + 12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
                MangaCover.Book(
                    data = cover,
                    contentDescription = manga.title,
                    modifier = Modifier
                        .width(120.dp)
                        .shadow(20.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onCoverClick),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = kicker.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        maxLines = 2,
                        modifier = Modifier.clickable(onClick = onSourceClick),
                    )
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    manga.author?.takeIf { it.isNotBlank() }?.let {
                        Text(text = it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1)
                    }
                    GenreChips(manga)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .glass(shape = RoundedCornerShape(22.dp))
                    .padding(vertical = 12.dp),
            ) {
                stats.forEachIndexed { index, (value, label) ->
                    if (index > 0) VerticalDivider(color = colors.onSurface.copy(alpha = 0.12f))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            ContinueButton(continueText, onContinue, colors.primary, colors.onPrimary)
        }
    }
}

/** Midnight Ink: a huge serif title beside a small cover, stats between thin lines, a cream bar */
@Composable
private fun InkHero(
    manga: Manga,
    cover: MangaCoverModel,
    kicker: String,
    stats: List<Pair<String, String>>,
    continueText: String,
    appBarPadding: Dp,
    onContinue: () -> Unit,
    onCoverClick: () -> Unit,
    onSourceClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = appBarPadding + 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = kicker.uppercase(),
                    style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                    color = colors.primary,
                    modifier = Modifier.clickable(onClick = onSourceClick),
                )
                Text(
                    text = manga.title,
                    fontFamily = FontFamily.Serif,
                    fontSize = 44.sp,
                    lineHeight = 46.sp,
                    letterSpacing = (-1.5).sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                manga.author?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = stringResource(KMR.strings.gui_by_author, it),
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            MangaCover.Book(
                data = cover,
                contentDescription = manga.title,
                modifier = Modifier
                    .width(96.dp)
                    .clickable(onClick = onCoverClick),
            )
        }
        HorizontalDivider(thickness = 1.dp, color = colors.onBackground, modifier = Modifier.padding(top = 20.dp))
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            stats.forEachIndexed { index, (value, label) ->
                if (index > 0) VerticalDivider(thickness = 0.5.dp, color = colors.onBackground.copy(alpha = 0.2f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (index > 0) 12.dp else 0.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    Text(text = value, fontFamily = FontFamily.Serif, fontSize = 22.sp, maxLines = 1)
                    Text(
                        text = label.uppercase(),
                        style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.onBackground.copy(alpha = 0.2f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(top = 18.dp, bottom = 8.dp)
                .fillMaxWidth()
                .height(58.dp)
                .background(colors.onBackground)
                .clickable(onClick = onContinue)
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = continueText,
                color = colors.background,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text("→", color = colors.background, fontSize = 20.sp)
        }
    }
}

/** Aurora: the cover's color fills the top and a frosted sheet with everything slides over it */
@Composable
private fun AuroraHero(
    manga: Manga,
    cover: MangaCoverModel,
    glow: Color,
    kicker: String,
    stats: List<Pair<String, String>>,
    continueText: String,
    appBarPadding: Dp,
    onContinue: () -> Unit,
    onCoverClick: () -> Unit,
    onSourceClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val onGlow = if (glow.luminance() > 0.55f) Color.Black else Color.White
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(appBarPadding + 300.dp)
                .background(Brush.verticalGradient(listOf(glow, glow.copy(alpha = 0.6f), Color.Transparent))),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(appBarPadding + 8.dp))
            MangaCover.Book(
                data = cover,
                contentDescription = manga.title,
                modifier = Modifier
                    .width(150.dp)
                    .shadow(24.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, onGlow.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
                    .clickable(onClick = onCoverClick),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(start = 12.dp, end = 12.dp, top = 18.dp)
                    .fillMaxWidth()
                    .glass(shape = RoundedCornerShape(34.dp))
                    .padding(18.dp),
            ) {
                Box(
                    Modifier
                        .size(40.dp, 5.dp)
                        .clip(CircleShape)
                        .background(colors.onSurface.copy(alpha = 0.25f)),
                )
                Text(
                    text = kicker.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onSourceClick),
                )
                Text(
                    text = manga.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    stats.forEach { (value, label) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.onSurface.copy(alpha = 0.07f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                            Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
                ContinueButton(continueText, onContinue, colors.onBackground, colors.background)
            }
        }
    }
}
// KMK <--
