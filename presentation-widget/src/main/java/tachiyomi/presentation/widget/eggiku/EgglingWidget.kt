package tachiyomi.presentation.widget.eggiku

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import tachiyomi.core.common.Constants
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.presentation.widget.R
import tachiyomi.presentation.widget.components.LockedWidget
import tachiyomi.presentation.widget.util.appWidgetBackgroundRadius
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

// KMK -->

/** What the app last drew for the Eggling widget: a picture of it, its name and how it's doing */
object EgglingWidgetData {
    private val store: PreferenceStore by lazy { Injekt.get() }

    fun image() = store.getString(Preference.appStateKey("eggling_widget_image"), "")
    fun title() = store.getString(Preference.appStateKey("eggling_widget_title"), "")
    fun line() = store.getString(Preference.appStateKey("eggling_widget_line"), "")
}

/** Eggiku home screen widget: your Eggling */
class EgglingWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    @SuppressLint("RestrictedApi")
    private val foreground = ColorProvider(R.color.appwidget_on_secondary_container)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val locked = Injekt.get<SecurityPreferences>().useAuthenticator().get()
        val bitmap = withIOContext {
            EgglingWidgetData.image().get()
                .takeIf { it.isNotBlank() && File(it).exists() }
                ?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
        }
        val title = EgglingWidgetData.title().get()
        val line = EgglingWidgetData.line().get()
        val container = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.appwidget_background))
            .appWidgetBackground()
            .appWidgetBackgroundRadius()
            .padding(10.dp)

        provideContent {
            if (locked) {
                LockedWidget(foreground = foreground, modifier = container)
                return@provideContent
            }
            val openApp = Intent(LocalContext.current, Class.forName(Constants.MAIN_ACTIVITY))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            Row(
                modifier = container.clickable(actionStartActivity(openApp)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (bitmap != null) {
                    Image(
                        provider = ImageProvider(bitmap),
                        contentDescription = title,
                        modifier = GlanceModifier.size(96.dp),
                    )
                    Spacer(GlanceModifier.width(8.dp))
                }
                Column {
                    Text(
                        text = title,
                        style = TextStyle(color = foreground, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        text = line,
                        style = TextStyle(color = foreground, fontSize = 12.sp),
                        maxLines = 3,
                    )
                }
            }
        }
    }

    companion object {
        /** Redraws every placed Eggling widget */
        suspend fun refresh(context: Context = Injekt.get<Application>()) {
            try {
                GlanceAppWidgetManager(context)
                    .getGlanceIds(EgglingWidget::class.java)
                    .forEach { EgglingWidget().update(context, it) }
            } catch (_: Exception) {
                // No widget placed, or the launcher isn't ready
            }
        }
    }
}

class EgglingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget
        get() = EgglingWidget()
}
// KMK <--
