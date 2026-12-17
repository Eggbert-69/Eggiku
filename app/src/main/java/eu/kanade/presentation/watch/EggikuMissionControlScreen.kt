package eu.kanade.presentation.watch

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.watch.EggikuMissionControl
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.widget.eggiku.EggikuMissionControlWidget
import tachiyomi.presentation.widget.eggiku.EggikuMissionControlWidgetReceiver
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

// KMK -->

/** EggFlix → Settings → Server: Mission Control from the media PC, for the Eggflix admin only */
class EggikuMissionControlScreen : Screen() {

    @Composable
    override fun Content() {
        EggflixTheme { Body() }
    }

    private sealed interface Pair {
        data object Idle : Pair
        data object Starting : Pair
        data class Waiting(val id: String, val code: String, val minutes: Int) : Pair
        data class Failed(val message: String) : Pair
    }

    @Composable
    private fun Body() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var paired by remember { mutableStateOf(EggikuMissionControl.isPaired) }
        val admin by produceState(EggikuMissionControl.admin().get()) { value = EggikuMissionControl.refreshAdmin() }
        var pair by remember { mutableStateOf<Pair>(Pair.Idle) }
        var summary by remember { mutableStateOf<EggikuMissionControl.Summary?>(null) }
        var updated by remember { mutableStateOf(0L) }
        var error by remember { mutableStateOf<String?>(null) }
        val denied = stringResource(KMR.strings.mc_pair_denied)
        val expired = stringResource(KMR.strings.mc_pair_expired)

        // Live while this page is on screen, every 5 seconds
        LifecycleResumeEffect(paired) {
            val job = scope.launch {
                while (paired) {
                    try {
                        summary = EggikuMissionControl.summary()
                        updated = System.currentTimeMillis()
                        error = null
                    } catch (_: EggikuMissionControl.NotPairedException) {
                        paired = false
                    } catch (e: Exception) {
                        error = e.message
                    }
                    delay(5_000)
                }
            }
            onPauseOrDispose { job.cancel() }
        }

        // Waiting for Allow on the PC
        LaunchedEffect(pair) {
            val waiting = pair as? Pair.Waiting ?: return@LaunchedEffect
            while (true) {
                delay(2_000)
                val state = runCatching { EggikuMissionControl.pairingState(context, waiting.id) }.getOrNull()
                when (state) {
                    "allowed" -> {
                        pair = Pair.Idle
                        paired = true
                        return@LaunchedEffect
                    }
                    "denied" -> {
                        pair = Pair.Failed(denied)
                        return@LaunchedEffect
                    }
                    "expired" -> {
                        pair = Pair.Failed(expired)
                        return@LaunchedEffect
                    }
                }
            }
        }

        Box(Modifier.fillMaxSize().background(EggflixColors.background)) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(KMR.strings.eggflix_back),
                                tint = EggflixColors.text,
                            )
                        }
                        Column {
                            Text(
                                stringResource(KMR.strings.mc_server),
                                fontFamily = EggflixFont,
                                fontSize = 28.sp,
                                color = EggflixColors.text,
                            )
                            if (paired && updated > 0) {
                                Text(
                                    stringResource(
                                        KMR.strings.mc_live,
                                        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(updated)),
                                    ),
                                    fontSize = 12.sp,
                                    color = EggflixColors.muted,
                                )
                            }
                        }
                    }
                }
                when {
                    !admin && !paired -> item { Note(stringResource(KMR.strings.mc_admin_only)) }
                    !paired -> item {
                        PairCard(
                            pair = pair,
                            onStart = {
                                pair = Pair.Starting
                                scope.launch {
                                    pair = try {
                                        val p = EggikuMissionControl.startPairing(context)
                                        Pair.Waiting(p.id, p.code, (p.expires / 60).coerceAtLeast(1))
                                    } catch (e: Exception) {
                                        Pair.Failed(e.message ?: "")
                                    }
                                }
                            },
                            onCancel = { pair = Pair.Idle },
                        )
                    }
                    else -> {
                        val s = summary
                        if (s == null) {
                            item {
                                if (error != null) {
                                    Note(error!!)
                                } else {
                                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = EggflixColors.accent)
                                    }
                                }
                            }
                        } else {
                            dashboard(s)
                        }
                        item {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            ) {
                                AddWidget()
                                TextButton(
                                    onClick = {
                                        EggikuMissionControl.unpair(context)
                                        paired = false
                                        summary = null
                                    },
                                ) { Text(stringResource(KMR.strings.mc_unpair), color = Color(0xFFFF9C9C)) }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun androidx.compose.foundation.lazy.LazyListScope.dashboard(s: EggikuMissionControl.Summary) {
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                s.health.forEach { h ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Box(
                            Modifier.size(8.dp).clip(CircleShape)
                                .background(if (h.ok) Color(0xFF6BE39B) else Color(0xFFFF6B5A)),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(h.name, fontSize = 12.sp, color = EggflixColors.text)
                    }
                }
            }
        }
        item {
            Section(
                stringResource(KMR.strings.mc_downloading_now) + " · " +
                    EggikuMissionControlWidget.speed(s.downloading.speed),
            ) {
                if (s.downloading.items.isEmpty()) {
                    Text(stringResource(KMR.strings.mc_nothing_downloading), color = EggflixColors.muted, fontSize = 14.sp)
                }
                s.downloading.items.forEach { d ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().card().padding(12.dp),
                    ) {
                        Text(
                            d.title.orEmpty(),
                            color = EggflixColors.text,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Bar(d.progress.toFloat(), EggflixColors.accent)
                        Text(
                            "${(d.progress * 100).roundToInt()}% · ${EggikuMissionControlWidget.speed(d.speed)}",
                            color = EggflixColors.muted,
                            fontSize = 12.sp,
                        )
                    }
                }
                if (s.downloading.fetching > 0) {
                    Text(
                        stringResource(KMR.strings.mc_fetching, s.downloading.fetching),
                        color = EggflixColors.muted,
                        fontSize = 12.sp,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Count(
                        Modifier.weight(1f),
                        s.queue.waiting,
                        stringResource(KMR.strings.mc_waiting_label),
                        EggflixColors.text,
                    )
                    Count(Modifier.weight(1f), s.queue.paused, stringResource(KMR.strings.mc_paused), EggflixColors.text)
                    Count(Modifier.weight(1f), s.queue.stalled, stringResource(KMR.strings.mc_stalled), Color(0xFFFFB4B4))
                }
            }
        }
        item {
            Section(stringResource(KMR.strings.mc_pc)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.card().padding(14.dp)) {
                    Meter(stringResource(KMR.strings.mc_cpu), s.pc.cpu, Color(0xFFFFC27A))
                    Meter(stringResource(KMR.strings.mc_gpu), s.pc.gpu, Color(0xFFFF8E6E))
                    val disk = s.pc.disk
                    Meter(
                        stringResource(KMR.strings.mc_disk) + (disk?.drive?.let { " $it" } ?: ""),
                        disk?.busy,
                        if ((disk?.busy ?: 0) >= 90) Color(0xFFFF6B5A) else EggflixColors.accent,
                    )
                }
            }
        }
        item {
            Section(stringResource(KMR.strings.mc_drives)) {
                s.drives.forEach { d ->
                    val used = if (d.total > 0) ((d.total - d.free) / d.total).toFloat() else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(d.drive, fontWeight = FontWeight.Bold, color = EggflixColors.text, fontSize = 14.sp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                d.label + " · " + stringResource(
                                    KMR.strings.mc_free,
                                    EggikuMissionControlWidget.bytes(d.free),
                                ),
                                color = EggflixColors.muted,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                            )
                            BusyPill(d.busy)
                        }
                        Bar(
                            used,
                            if (used >= 0.9f) {
                                Color(0xFFFF6B5A)
                            } else if (used >= 0.75f) {
                                Color(0xFFFF8E6E)
                            } else {
                                EggflixColors.accent
                            },
                        )
                    }
                }
            }
        }
        if (s.fresh.isNotEmpty()) {
            item {
                Text(
                    stringResource(KMR.strings.mc_new),
                    fontFamily = EggflixFont,
                    fontSize = 19.sp,
                    color = EggflixColors.text,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(s.fresh, key = { it.id }) { f ->
                        Column(Modifier.width(104.dp)) {
                            Poster(f.id, f.title.orEmpty())
                            Spacer(Modifier.height(4.dp))
                            Text(
                                f.title.orEmpty(),
                                color = EggflixColors.text,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(f.sub.orEmpty(), color = EggflixColors.muted, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Poster(id: String, title: String) {
        val image by produceState<ImageBitmap?>(null, id) {
            value = withIOContext {
                runCatching {
                    val bytes = EggikuMissionControl.poster(id, tall = true)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(14.dp))
                .background(EggflixColors.raised),
        ) {
            image?.let {
                Image(it, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
    }

    @Composable
    private fun PairCard(pair: Pair, onStart: () -> Unit, onCancel: () -> Unit) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().card().padding(22.dp),
        ) {
            Box(
                Modifier.size(60.dp).clip(CircleShape).background(Color(0x296BE39B)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Computer, contentDescription = null, tint = Color(0xFF8FF0B5)) }
            Text(
                stringResource(KMR.strings.mc_pair_title),
                fontFamily = EggflixFont,
                fontSize = 21.sp,
                color = EggflixColors.text,
            )
            Text(stringResource(KMR.strings.mc_pair_body), color = EggflixColors.muted, fontSize = 14.sp)
            when (pair) {
                is Pair.Waiting -> {
                    Text(
                        pair.code.chunked(3).joinToString(" "),
                        fontFamily = EggflixFont,
                        fontSize = 44.sp,
                        letterSpacing = 4.sp,
                        color = EggflixColors.accent,
                    )
                    Text(
                        stringResource(KMR.strings.mc_pair_waiting, pair.minutes),
                        color = EggflixColors.muted,
                        fontSize = 13.sp,
                    )
                    OutlinedButton(onClick = onCancel) { Text(stringResource(KMR.strings.mc_cancel)) }
                }
                Pair.Starting -> CircularProgressIndicator(color = EggflixColors.accent)
                else -> {
                    if (pair is Pair.Failed) Text(pair.message, color = Color(0xFFFFB4B4), fontSize = 13.sp)
                    Button(
                        onClick = onStart,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EggflixColors.accent,
                            contentColor = EggflixColors.onAccent,
                        ),
                    ) { Text(stringResource(KMR.strings.mc_pair_start), fontWeight = FontWeight.Bold) }
                }
            }
            Text(stringResource(KMR.strings.mc_pair_privacy), color = EggflixColors.muted, fontSize = 12.sp)
        }
    }

    @Composable
    private fun AddWidget() {
        val context = LocalContext.current
        val manager = remember { AppWidgetManager.getInstance(context) }
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().card().padding(14.dp),
        ) {
            Text(stringResource(KMR.strings.mc_add_widget), color = EggflixColors.text, fontWeight = FontWeight.Bold)
            Text(stringResource(KMR.strings.mc_add_widget_hint), color = EggflixColors.muted, fontSize = 13.sp)
            if (manager.isRequestPinAppWidgetSupported) {
                OutlinedButton(
                    onClick = {
                        manager.requestPinAppWidget(
                            ComponentName(context, EggikuMissionControlWidgetReceiver::class.java),
                            null,
                            null,
                        )
                    },
                ) { Text(stringResource(KMR.strings.mc_add_widget)) }
            }
        }
    }

    @Composable
    private fun Section(title: String, content: @Composable () -> Unit) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Text(title, fontFamily = EggflixFont, fontSize = 19.sp, color = EggflixColors.text)
            content()
        }
    }

    @Composable
    private fun Count(modifier: Modifier, value: Int, label: String, color: Color) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f))
                .padding(vertical = 10.dp),
        ) {
            Text("$value", fontFamily = EggflixFont, fontSize = 22.sp, color = color)
            Text(label, fontSize = 12.sp, color = EggflixColors.muted)
        }
    }

    @Composable
    private fun Meter(name: String, value: Int?, color: Color) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row {
                Text(name, color = EggflixColors.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(value?.let { "$it%" } ?: "–", color = EggflixColors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Bar((value ?: 0) / 100f, color)
        }
    }

    @Composable
    private fun BusyPill(busy: Int?) {
        val (bg, fg) = when {
            busy == null -> Color.White.copy(alpha = 0.1f) to EggflixColors.muted
            busy >= 90 -> Color(0xFFFF6B5A) to Color(0xFF2A0A06)
            busy >= 30 -> Color(0x40FFD98A) to Color(0xFFFFE3A8)
            else -> Color.White.copy(alpha = 0.1f) to EggflixColors.muted
        }
        Text(
            when {
                busy == null -> "–"
                busy < 5 -> stringResource(KMR.strings.mc_idle)
                else -> stringResource(KMR.strings.mc_busy, busy)
            },
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }

    @Composable
    private fun Bar(progress: Float, color: Color) {
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = Color.White.copy(alpha = 0.14f),
            drawStopIndicator = {},
            gapSize = 0.dp,
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
        )
    }

    @Composable
    private fun Note(text: String) {
        Text(
            text,
            color = EggflixColors.muted,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().card().padding(16.dp),
        )
    }

    @Composable
    private fun Modifier.card() = this
        .clip(RoundedCornerShape(20.dp))
        .background(EggflixColors.surface)
        .border(1.dp, Color(0x24FFDCA0), RoundedCornerShape(20.dp))
}
// KMK <--
