package mihon.feature.tutorial

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import cafe.adriel.voyager.navigator.Navigator
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.PreferenceStore
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
/**
 * Eggiku tutorial: walks you through the real screens. Each step opens the screen it talks about and
 * puts a spotlight on the actual button, which you can tap to go on.
 *
 * Anything can be pointed at by tagging it with [eggikuTutorialTarget]. Top bar buttons, Browse page
 * tabs, More tiles and rows and settings rows are tagged by their title automatically.
 */
object EggikuTutorial {

    /** Where each tagged thing is on screen right now, in root coordinates */
    val targets = mutableStateMapOf<String, Rect>()

    data class Run(
        val section: EggikuTutorialSection,
        val step: Int = 0,
        /** The full tour carries on into the next section */
        val tour: Boolean = false,
    ) {
        val current: EggikuTutorialStep get() = section.steps[step]

        /** The screen change that applies to this step: its own, or the last one before it in the section */
        val go: (suspend (Navigator) -> Unit)? get() = section.steps.subList(0, step + 1).lastOrNull { it.go != null }?.go
        val isLast: Boolean get() = step == section.steps.lastIndex && (!tour || nextSection == null)
        val nextSection: EggikuTutorialSection?
            get() = EggikuTutorialSections.all.getOrNull(EggikuTutorialSections.all.indexOf(section) + 1)
    }

    var run by mutableStateOf<Run?>(null)
        private set

    val active: Boolean get() = run != null

    private val preferenceStore: PreferenceStore by lazy { Injekt.get() }

    /** Sections you've finished, for the ticks on the Tutorial page */
    fun donePref() = preferenceStore.getStringSet("eggiku_tutorial_done", emptySet())

    /** The "want a quick tour?" question only comes up once */
    fun offeredPref() = preferenceStore.getBoolean("eggiku_tutorial_offered", false)

    fun start(section: EggikuTutorialSection) {
        offeredPref().set(true)
        run = Run(section)
    }

    fun startTour() {
        offeredPref().set(true)
        run = Run(EggikuTutorialSections.all.first(), tour = true)
    }

    fun next() {
        val r = run ?: return
        when {
            r.step < r.section.steps.lastIndex -> run = r.copy(step = r.step + 1)
            else -> {
                markDone(r.section)
                val following = r.nextSection
                run = if (r.tour && following != null) Run(following, tour = true) else null
            }
        }
    }

    fun back() {
        val r = run ?: return
        if (r.step > 0) {
            run = r.copy(step = r.step - 1)
            return
        }
        if (!r.tour) return
        val index = EggikuTutorialSections.all.indexOf(r.section)
        val previous = EggikuTutorialSections.all.getOrNull(index - 1) ?: return
        run = Run(previous, step = previous.steps.lastIndex, tour = true)
    }

    fun stop() {
        run = null
    }

    private fun markDone(section: EggikuTutorialSection) {
        donePref().set(donePref().get() + section.id)
    }

    fun tabTarget(tab: Any): String = "tab:${tab::class.java.name}"
    fun actionTarget(title: String): String = "action:$title"
    fun pageTarget(title: String): String = "page:$title"
    fun moreTarget(title: String): String = "more:$title"
    fun prefTarget(title: String): String = "pref:$title"
    const val OVERFLOW = "action:overflow"
    const val LIBRARY_PILLS = "library:pills"
    const val LIBRARY_TOOLS = "library:tools"
    const val MORE_HERO = "more:hero"
    const val MORE_STATS = "more:stats"
}

/** Something on screen a step can point at; the first one that's showing wins */
sealed interface EggikuTutorialTarget {
    fun id(context: Context): String

    data class Id(val id: String) : EggikuTutorialTarget {
        override fun id(context: Context) = id
    }

    /** A top bar button, by its title */
    data class Action(val title: StringResource) : EggikuTutorialTarget {
        override fun id(context: Context) = EggikuTutorial.actionTarget(context.stringResource(title))
    }

    /** One of the page tabs at the top of Browse */
    data class Page(val title: StringResource) : EggikuTutorialTarget {
        override fun id(context: Context) = EggikuTutorial.pageTarget(context.stringResource(title))
    }

    /** A tile or row in the More tab */
    data class More(val title: StringResource) : EggikuTutorialTarget {
        override fun id(context: Context) = EggikuTutorial.moreTarget(context.stringResource(title))
    }

    /** A row in Settings */
    data class Pref(val title: StringResource) : EggikuTutorialTarget {
        override fun id(context: Context) = EggikuTutorial.prefTarget(context.stringResource(title))
    }
}

class EggikuTutorialStep(
    val title: StringResource,
    val body: StringResource,
    val targets: List<EggikuTutorialTarget> = emptyList(),
    /** Gets the right screen up before the step shows; null stays where you are */
    val go: (suspend (Navigator) -> Unit)? = null,
)

class EggikuTutorialSection(
    val id: String,
    val title: StringResource,
    val summary: StringResource,
    val steps: List<EggikuTutorialStep>,
)

/**
 * Lets the tutorial point at this. Costs nothing while no tutorial is running.
 */
@Composable
fun Modifier.eggikuTutorialTarget(id: String): Modifier {
    DisposableEffect(id) { onDispose { EggikuTutorial.targets.remove(id) } }
    if (!EggikuTutorial.active) return this
    return this.onGloballyPositioned {
        if (it.isAttached) EggikuTutorial.targets[id] = it.boundsInRoot()
    }
}
// KMK <--
