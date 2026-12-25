package eu.kanade.presentation.watch

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.accessibility.CaptioningManager
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.kmk.KMR

// KMK -->

/** How subtitles are drawn. Phone follows Android's own caption settings. */
@OptIn(UnstableApi::class)
internal enum class EggikuSubtitleLook(val label: StringResource) {
    PHONE(KMR.strings.watch_sub_phone),
    OUTLINE(KMR.strings.watch_sub_outline),
    SHADOW(KMR.strings.watch_sub_shadow),
    BOX(KMR.strings.watch_sub_box),
    YELLOW(KMR.strings.watch_sub_yellow),
    ;

    fun style(context: Context): CaptionStyleCompat = when (this) {
        PHONE -> captions(context)?.let { CaptionStyleCompat.createFromCaptionStyle(it.userStyle) } ?: CaptionStyleCompat.DEFAULT
        OUTLINE -> made(Color.WHITE, Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
        SHADOW -> made(Color.WHITE, Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW)
        BOX -> made(Color.WHITE, Color.argb(190, 0, 0, 0), CaptionStyleCompat.EDGE_TYPE_NONE)
        YELLOW -> made(Color.rgb(255, 221, 64), Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_OUTLINE)
    }

    private fun made(text: Int, box: Int, edge: Int) =
        CaptionStyleCompat(text, box, Color.TRANSPARENT, edge, Color.BLACK, Typeface.DEFAULT_BOLD)

    /** Puts this look on the player's subtitles. A video's own sizes and colors give way once you pick yours. */
    fun applyTo(view: SubtitleView, sizePercent: Int) {
        view.setApplyEmbeddedStyles(this == PHONE)
        view.setApplyEmbeddedFontSizes(this == PHONE && sizePercent == 100)
        view.setStyle(style(view.context))
        view.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * phoneScale(view.context) * sizePercent / 100f)
    }

    companion object {
        val SIZES = listOf(
            75 to KMR.strings.watch_sub_small,
            100 to KMR.strings.watch_sub_normal,
            130 to KMR.strings.watch_sub_large,
            165 to KMR.strings.watch_sub_huge,
        )

        fun of(name: String) = entries.firstOrNull { it.name == name } ?: PHONE

        private fun captions(context: Context) = context.getSystemService(CaptioningManager::class.java)?.takeIf { it.isEnabled }

        fun phoneScale(context: Context): Float = captions(context)?.fontScale ?: 1f
    }
}
// KMK <--
