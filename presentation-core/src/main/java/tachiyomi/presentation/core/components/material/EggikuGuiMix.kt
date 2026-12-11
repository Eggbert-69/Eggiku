package tachiyomi.presentation.core.components.material

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

// KMK -->

/** The parts of the app that can each have their own GUI when Look > Mix is on */
enum class EggikuGuiPart { LIBRARY, BROWSE, HISTORY, TITLE, READER }

/**
 * Mix and match: a GUI for each part of the app. The Library's GUI also sets the tab bar, Updates, More
 * and the app-wide finish (glass, corners, background), so everything around the tabs stays consistent.
 */
@Immutable
data class EggikuGuiMix(val parts: Map<EggikuGuiPart, EggikuGui>) {

    operator fun get(part: EggikuGuiPart): EggikuGui = parts[part] ?: EggikuGui.CUSTOM

    fun with(part: EggikuGuiPart, gui: EggikuGui): EggikuGuiMix = EggikuGuiMix(parts + (part to gui))

    val library: EggikuGui get() = get(EggikuGuiPart.LIBRARY)

    fun encode(): String = EggikuGuiPart.entries.joinToString(",") { "${it.name}:${get(it).name}" }

    companion object {
        /** Every part on [gui]: where Mix starts when it's first turned on */
        fun all(gui: EggikuGui) = EggikuGuiMix(EggikuGuiPart.entries.associateWith { gui })

        fun decode(raw: String, fallback: EggikuGui): EggikuGuiMix {
            val saved = raw.split(',').mapNotNull { pair ->
                val (part, gui) = pair.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                val p = EggikuGuiPart.entries.firstOrNull { it.name == part } ?: return@mapNotNull null
                val g = EggikuGui.entries.firstOrNull { it.name == gui } ?: return@mapNotNull null
                p to g
            }.toMap()
            return EggikuGuiMix(EggikuGuiPart.entries.associateWith { saved[it] ?: fallback })
        }
    }
}

/** The mix in use, or null when every part follows one GUI */
val LocalEggikuGuiMix = staticCompositionLocalOf<EggikuGuiMix?> { null }

/** Shows [content] in [part]'s GUI when Mix is on; otherwise in the one GUI */
@Composable
fun EggikuGuiFor(part: EggikuGuiPart, content: @Composable () -> Unit) {
    val mix = LocalEggikuGuiMix.current
    if (mix == null) {
        content()
    } else {
        CompositionLocalProvider(LocalEggikuGui provides mix[part], content = content)
    }
}
// KMK <--
