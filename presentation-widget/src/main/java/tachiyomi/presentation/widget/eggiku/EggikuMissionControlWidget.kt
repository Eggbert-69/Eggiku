package tachiyomi.presentation.widget.eggiku

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.format.DateFormat
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import org.json.JSONObject
import tachiyomi.core.common.Constants
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.widget.R
import tachiyomi.presentation.widget.components.LockedWidget
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.util.Date
import kotlin.math.roundToInt

// KMK -->

/**
 * Where the app leaves Mission Control's latest summary and posters for the widget. The app
 * (EggikuMissionControl) fetches them; the widget only draws what's here.
 */
object EggikuMissionControlWidgetData {
    const val MAX_POSTERS = 6

    fun dir(context: Context) = File(context.filesDir, "eggiku_mission_control")
    fun summaryFile(context: Context) = File(dir(context), "summary.json")
    fun posterFile(context: Context, id: String) = File(dir(context), "$id.jpg")

    /** Set by the app: fetch a fresh summary now (the widget's refresh button) */
    @Volatile
    var onRefresh: ((Context) -> Unit)? = null
}

private object Mc {
    val Glass = Color(0xD92A2116)
    val Tile = Color(0x33000000)
    val Label = Color(0xFFE0C08E)
    val Text = Color(0xFFFFFFFF)
    val Dim = Color(0xFFE8DCC8)
    val Track = Color(0x33FFFFFF)
    val Gold = Color(0xFFFFD98A)
    val Amber = Color(0xFFFFC27A)
    val Coral = Color(0xFFFF8E6E)
    val Red = Color(0xFFFF6B5A)
    val Bad = Color(0xFFFFB49A)
    val Ok = Color(0xFF8EE6A8)
}

private fun c(color: Color) = ColorProvider(color)

// Glance has its own LocalContext; the app's Compose string helpers read Compose UI's, which a
// home-screen widget doesn't have ("CompositionLocal LocalContext not present")
@Composable
private fun stringResource(resource: StringResource): String = LocalContext.current.stringResource(resource)

@Composable
private fun stringResource(resource: StringResource, vararg args: Any): String =
    LocalContext.current.stringResource(resource, *args)

@Composable
private fun pluralStringResource(resource: PluralsResource, count: Int, vararg args: Any): String =
    LocalContext.current.pluralStringResource(resource, count, *args)

/** What one summary.json holds, already turned into what the widget shows */
private class McData(
    val fetched: Long,
    val down: List<String>,
    val queueTotal: Int,
    val waiting: Int,
    val paused: Int,
    val stalled: Int,
    val downloading: Int,
    val fetching: Int,
    val speed: Long,
    val items: List<Triple<String, Float, Long?>>,
    val cpu: Int?,
    val gpu: Int?,
    val disk: Pair<String, Int>?,
    val drives: List<McDrive>,
    val fresh: List<McFresh>,
)

private class McDrive(val name: String, val label: String, val usedPct: Float, val free: Double, val busy: Int?)

private class McFresh(val id: String, val title: String, val count: Int, val kind: String, val ageSeconds: Long)

class EggikuMissionControlWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val locked = Injekt.get<SecurityPreferences>().useAuthenticator().get()
        val data = if (locked) null else withIOContext { read(context) }
        val posters = if (data == null) emptyMap() else withIOContext { posters(context, data) }

        provideContent {
            val container = GlanceModifier
                .fillMaxSize()
                .appWidgetBackground()
                .cornerRadius(28.dp)
                .background(c(Mc.Glass))
            if (locked) {
                LockedWidget(foreground = c(Mc.Text), modifier = container.padding(16.dp))
                return@provideContent
            }
            Content(container, data, posters)
        }
    }

    /**
     * Glance's own error screen only says "Can't show content". Show what actually went wrong
     * (and keep the full trace next to the summary) so it can be fixed without a cable.
     */
    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        runCatching {
            EggikuMissionControlWidgetData.dir(context).mkdirs()
            File(EggikuMissionControlWidgetData.dir(context), "widget_error.txt").writeText(throwable.stackTraceToString())
        }
        val text = buildString {
            append(context.stringResource(KMR.strings.mc_name)).append("\n\n")
            append(throwable.javaClass.simpleName)
            throwable.message?.let { append(": ").append(it.take(400)) }
            generateSequence(throwable.cause) { it.cause }.take(2).forEach { cause ->
                append("\n\n").append(cause.javaClass.simpleName)
                cause.message?.let { append(": ").append(it.take(200)) }
            }
        }
        val views = RemoteViews(context.packageName, R.layout.eggiku_mc_error)
        views.setTextViewText(R.id.mc_error_text, text)
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, views)
    }

    private fun read(context: Context): McData? {
        val file = EggikuMissionControlWidgetData.summaryFile(context)
        if (!file.exists()) return null
        return runCatching {
            val o = JSONObject(file.readText())
            val health = o.optJSONArray("health")
            val down = buildList {
                for (i in 0 until (health?.length() ?: 0)) {
                    val h = health!!.getJSONObject(i)
                    if (!h.optBoolean("ok")) add(h.optString("name"))
                }
            }
            val q = o.optJSONObject("queue") ?: JSONObject()
            val d = o.optJSONObject("downloading") ?: JSONObject()
            val items = d.optJSONArray("items")
            val pc = o.optJSONObject("pc") ?: JSONObject()
            val disk = pc.optJSONObject("disk")
            val drives = o.optJSONArray("drives")
            val fresh = o.optJSONArray("fresh")
            McData(
                fetched = file.lastModified(),
                down = down,
                queueTotal = q.optInt("total"),
                waiting = q.optInt("waiting"),
                paused = q.optInt("paused"),
                stalled = q.optInt("stalled"),
                downloading = d.optInt("count"),
                fetching = d.optInt("fetching"),
                speed = d.optLong("speed"),
                items = (0 until (items?.length() ?: 0)).map {
                    val x = items!!.getJSONObject(it)
                    Triple(
                        x.optString("title"),
                        x.optDouble("progress", 0.0).toFloat(),
                        if (x.isNull("eta")) null else x.optLong("eta"),
                    )
                },
                cpu = if (pc.isNull("cpu")) null else pc.optInt("cpu"),
                gpu = if (pc.isNull("gpu")) null else pc.optInt("gpu"),
                disk = disk?.let { it.optString("drive") to it.optInt("busy") },
                drives = (0 until (drives?.length() ?: 0)).map {
                    val x = drives!!.getJSONObject(it)
                    val total = x.optDouble("total", 0.0)
                    val free = x.optDouble("free", 0.0)
                    McDrive(
                        name = x.optString("drive"),
                        label = x.optString("label"),
                        usedPct = if (total > 0) ((total - free) / total).toFloat() else 0f,
                        free = free,
                        busy = if (x.isNull("busy")) null else x.optInt("busy"),
                    )
                },
                fresh = (0 until (fresh?.length() ?: 0)).map {
                    val x = fresh!!.getJSONObject(it)
                    McFresh(
                        id = x.optString("id"),
                        title = x.optString("title"),
                        count = x.optInt("count", 1),
                        kind = x.optString("kind"),
                        ageSeconds = x.optLong("age"),
                    )
                },
            )
        }.getOrNull()
    }

    private fun posters(context: Context, data: McData): Map<String, Bitmap> =
        data.fresh.take(EggikuMissionControlWidgetData.MAX_POSTERS).mapNotNull { f ->
            val file = EggikuMissionControlWidgetData.posterFile(context, f.id)
            if (!file.exists()) return@mapNotNull null
            // 16-bit pixels halve what the launcher has to be sent
            val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
            BitmapFactory.decodeFile(file.path, options)?.let { bmp ->
                // Keep RemoteViews small: about 120 x 180 pixels each is plenty
                val scaled = if (bmp.width > POSTER_PX) {
                    Bitmap.createScaledBitmap(bmp, POSTER_PX, (bmp.height * POSTER_PX.toFloat() / bmp.width).roundToInt(), true)
                } else {
                    bmp
                }
                f.id to scaled
            }
        }.toMap()

    @Composable
    private fun Content(modifier: GlanceModifier, data: McData?, posters: Map<String, Bitmap>) {
        val context = LocalContext.current
        val size = LocalSize.current
        val open = Intent(context, Class.forName(Constants.MAIN_ACTIVITY))
            .setAction(ACTION_OPEN)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        Column(modifier = modifier.padding(horizontal = 14.dp, vertical = 12.dp).clickable(actionStartActivity(open))) {
            Header(data)
            if (data == null) {
                Spacer(GlanceModifier.height(10.dp))
                Text(
                    stringResource(KMR.strings.mc_not_paired),
                    style = TextStyle(color = c(Mc.Dim), fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                )
                return@Column
            }
            // Glance draws at most 10 children per Row/Column, so each section is one Column
            Tiles(data)
            if (size.height >= 230.dp) {
                Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp)) { Downloading(data) }
            }
            if (size.height >= 290.dp) {
                Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp)) {
                    Drives(data, wide = size.width >= 300.dp)
                }
            }
            if (size.height >= 360.dp && data.fresh.isNotEmpty()) {
                Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp)) { Fresh(data, posters, size) }
            }
        }
    }

    @Composable
    private fun Header(data: McData?) {
        val context = LocalContext.current
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(KMR.strings.mc_name).uppercase(),
                style = label(13.sp),
                modifier = GlanceModifier.defaultWeight(),
            )
            if (data != null) {
                Box(
                    modifier = GlanceModifier.size(8.dp).cornerRadius(4.dp)
                        .background(c(if (data.down.isEmpty()) Mc.Ok else Mc.Red)),
                ) {}
                Spacer(GlanceModifier.width(6.dp))
                val status = if (data.down.isEmpty()) {
                    stringResource(KMR.strings.mc_all_ok)
                } else {
                    stringResource(KMR.strings.mc_down, data.down.joinToString(", "))
                }
                val time = DateFormat.getTimeFormat(context).format(Date(data.fetched))
                Text(
                    "$status · ${stringResource(KMR.strings.mc_synced, time)} ↻",
                    style = TextStyle(color = c(Mc.Dim), fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                    maxLines = 1,
                    modifier = GlanceModifier.clickable(actionRunCallback<EggikuMissionControlRefresh>()),
                )
            } else {
                Text(
                    "↻",
                    style = TextStyle(color = c(Mc.Dim), fontSize = 14.sp),
                    modifier = GlanceModifier.clickable(actionRunCallback<EggikuMissionControlRefresh>()),
                )
            }
        }
    }

    @Composable
    private fun Tiles(data: McData) {
        Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp)) {
            Tile(GlanceModifier.defaultWeight()) {
                Text(stringResource(KMR.strings.mc_queue).uppercase(), style = label(10.sp))
                Text("${data.queueTotal}", style = big())
                Text(
                    pluralStringResource(KMR.plurals.mc_waiting, data.waiting, data.waiting),
                    style = small(),
                    maxLines = 1,
                )
                Text(
                    stringResource(KMR.strings.mc_paused_stalled, data.paused, data.stalled),
                    style = small(if (data.stalled > 0) Mc.Bad else Mc.Dim),
                    maxLines = 1,
                )
            }
            Spacer(GlanceModifier.width(6.dp))
            Tile(GlanceModifier.defaultWeight()) {
                Text(stringResource(KMR.strings.mc_downloading).uppercase(), style = label(10.sp), maxLines = 1)
                Text("${data.downloading}", style = big())
                Text(stringResource(KMR.strings.mc_fetching, data.fetching), style = small(), maxLines = 1)
                Text(speed(data.speed), style = small(), maxLines = 1)
            }
            Spacer(GlanceModifier.width(6.dp))
            Tile(GlanceModifier.defaultWeight()) {
                Text(stringResource(KMR.strings.mc_pc).uppercase(), style = label(10.sp))
                Meter(stringResource(KMR.strings.mc_cpu), data.cpu, Mc.Amber)
                Meter(stringResource(KMR.strings.mc_gpu), data.gpu, Mc.Coral)
                val disk = data.disk
                Meter(
                    stringResource(KMR.strings.mc_disk) + (disk?.first?.let { " $it" } ?: ""),
                    disk?.second,
                    if ((disk?.second ?: 0) >= 90) Mc.Red else Mc.Gold,
                    hot = (disk?.second ?: 0) >= 90,
                )
            }
        }
    }

    @Composable
    private fun Tile(modifier: GlanceModifier, content: @Composable () -> Unit) {
        Column(modifier = modifier.cornerRadius(14.dp).background(c(Mc.Tile)).padding(8.dp)) { content() }
    }

    @Composable
    private fun Meter(name: String, value: Int?, color: Color, hot: Boolean = false) {
        // Two children per meter: the PC tile stays at 7 of Glance's 10
        Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp)) {
            Text(name, style = small(if (hot) Mc.Bad else Mc.Text), modifier = GlanceModifier.defaultWeight(), maxLines = 1)
            Text(
                value?.let { "$it%" } ?: "–",
                style = TextStyle(
                    color = c(if (hot) Mc.Bad else Mc.Text),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                ),
            )
        }
        LinearProgressIndicator(
            progress = (value ?: 0) / 100f,
            color = c(color),
            backgroundColor = c(Mc.Track),
            modifier = GlanceModifier.fillMaxWidth().height(4.dp),
        )
    }

    @Composable
    private fun Downloading(data: McData) {
        Text(stringResource(KMR.strings.mc_downloading_now).uppercase(), style = label(11.sp))
        val item = data.items.firstOrNull()
        if (item == null) {
            Text(stringResource(KMR.strings.mc_nothing_downloading), style = small(), maxLines = 1)
            return
        }
        val (title, progress, eta) = item
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                title,
                style = TextStyle(color = c(Mc.Text), fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Text("${(progress * 100).roundToInt()}% · ${eta(eta)}", style = small(), maxLines = 1)
        }
        Spacer(GlanceModifier.height(3.dp))
        LinearProgressIndicator(
            progress = progress,
            color = c(Mc.Gold),
            backgroundColor = c(Mc.Track),
            modifier = GlanceModifier.fillMaxWidth().height(5.dp),
        )
    }

    @Composable
    private fun Drives(data: McData, wide: Boolean) {
        Text(stringResource(KMR.strings.mc_drives).uppercase(), style = label(11.sp))
        val perRow = if (wide) 2 else 1
        data.drives.take(4).chunked(perRow).forEach { row ->
            Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 3.dp)) {
                row.forEachIndexed { i, d ->
                    if (i > 0) Spacer(GlanceModifier.width(12.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${d.name} ${stringResource(KMR.strings.mc_free, bytes(d.free))}",
                                style = small(),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight(),
                            )
                            val busy = d.busy
                            val (bg, fg) = when {
                                busy == null -> Mc.Track to Mc.Dim
                                busy >= 90 -> Mc.Red to Color(0xFF2A0A06)
                                busy >= 30 -> Color(0x40FFD98A) to Color(0xFFFFE3A8)
                                else -> Mc.Track to Mc.Dim
                            }
                            Text(
                                when {
                                    busy == null -> "–"
                                    busy < 5 -> stringResource(KMR.strings.mc_idle)
                                    else -> "$busy%"
                                },
                                style = TextStyle(color = c(fg), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                                modifier = GlanceModifier.cornerRadius(8.dp).background(c(bg)).padding(horizontal = 6.dp),
                            )
                        }
                        Spacer(GlanceModifier.height(2.dp))
                        LinearProgressIndicator(
                            progress = d.usedPct,
                            color = c(
                                if (d.usedPct >= 0.9f) {
                                    Mc.Red
                                } else if (d.usedPct >= 0.75f) {
                                    Mc.Coral
                                } else {
                                    Mc.Gold
                                },
                            ),
                            backgroundColor = c(Mc.Track),
                            modifier = GlanceModifier.fillMaxWidth().height(4.dp),
                        )
                    }
                }
                if (row.size < perRow) Spacer(GlanceModifier.defaultWeight())
            }
        }
    }

    @Composable
    private fun Fresh(data: McData, posters: Map<String, Bitmap>, size: DpSize) {
        Text(stringResource(KMR.strings.mc_new).uppercase(), style = label(11.sp))
        Spacer(GlanceModifier.height(4.dp))
        val count = when {
            size.width >= 340.dp -> 6
            size.width >= 260.dp -> 5
            else -> 4
        }
        // Posters share what's left of the height, at 2:3
        val gap = 6.dp
        val posterWidth = (size.width - 28.dp - gap * (count - 1)) / count
        val ageNow = (System.currentTimeMillis() - data.fetched) / 1000
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            data.fresh.take(count).forEachIndexed { i, f ->
                Column(modifier = GlanceModifier.width(posterWidth + if (i > 0) gap else 0.dp).padding(start = if (i > 0) gap else 0.dp)) {
                    val bmp = posters[f.id]
                    if (bmp != null) {
                        Image(
                            provider = ImageProvider(bmp),
                            contentDescription = f.title,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.width(posterWidth).height(posterWidth * 1.5f).cornerRadius(8.dp),
                        )
                    } else {
                        Box(
                            modifier = GlanceModifier.width(posterWidth).height(posterWidth * 1.5f).cornerRadius(8.dp)
                                .background(c(Mc.Tile)),
                        ) {}
                    }
                    Text(f.title, style = small(Mc.Text), maxLines = 1)
                    Text(
                        (if (f.count > 1) pluralStringResource(KMR.plurals.mc_eps, f.count, f.count) + " · " else "") +
                            ago(f.ageSeconds + ageNow),
                        style = TextStyle(color = c(Mc.Dim), fontSize = 9.sp, fontFamily = FontFamily.Monospace),
                        maxLines = 1,
                    )
                }
            }
        }
    }

    private fun label(size: TextUnit) =
        TextStyle(color = c(Mc.Label), fontSize = size, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)

    private fun big() =
        TextStyle(color = c(Mc.Text), fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)

    private fun small(color: Color = Mc.Dim) = TextStyle(color = c(color), fontSize = 10.sp, fontFamily = FontFamily.Monospace)

    @Composable
    private fun ago(seconds: Long): String = when {
        seconds < 3600 -> stringResource(KMR.strings.mc_ago_minutes, (seconds / 60).coerceAtLeast(1))
        seconds < 86400 -> stringResource(KMR.strings.mc_ago_hours, seconds / 3600)
        else -> stringResource(KMR.strings.mc_ago_days, seconds / 86400)
    }

    @Composable
    private fun eta(seconds: Long?): String = when {
        seconds == null || seconds >= 8_000_000 -> "–"
        seconds < 3600 -> stringResource(KMR.strings.mc_eta_minutes, (seconds / 60).coerceAtLeast(1))
        seconds < 86400 * 2 -> stringResource(KMR.strings.mc_eta_hours, seconds / 3600)
        else -> stringResource(KMR.strings.mc_eta_days, seconds / 86400)
    }

    companion object {
        /** MainActivity opens EggFlix's Server page for this */
        const val ACTION_OPEN = "app.eggiku.MISSION_CONTROL"

        private const val POSTER_PX = 140

        fun speed(bytesPerSecond: Long): String = when {
            bytesPerSecond >= 1_000_000 -> "%.1f MB/s".format(bytesPerSecond / 1_000_000.0)
            else -> "${(bytesPerSecond / 1000).coerceAtLeast(if (bytesPerSecond > 0) 1 else 0)} KB/s"
        }

        fun bytes(b: Double): String = when {
            b >= 1e12 -> "%.1f TB".format(b / 1e12)
            else -> "${(b / 1e9).roundToInt()} GB"
        }

        /** Redraws every placed Mission Control widget */
        suspend fun refresh(context: Context = Injekt.get<Application>()) {
            try {
                GlanceAppWidgetManager(context)
                    .getGlanceIds(EggikuMissionControlWidget::class.java)
                    .forEach { EggikuMissionControlWidget().update(context, it) }
            } catch (_: Exception) {
                // No widget placed, or the launcher isn't ready
            }
        }

        fun refreshAsync(context: Context) {
            launchIO { refresh(context) }
        }

        suspend fun isPlaced(context: Context): Boolean = try {
            GlanceAppWidgetManager(context).getGlanceIds(EggikuMissionControlWidget::class.java).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }
}

/** The widget's ↻: asks the app for a fresh summary */
class EggikuMissionControlRefresh : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        EggikuMissionControlWidgetData.onRefresh?.invoke(context)
    }
}

class EggikuMissionControlWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget
        get() = EggikuMissionControlWidget()
}
// KMK <--
