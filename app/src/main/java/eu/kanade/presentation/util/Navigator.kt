package eu.kanade.presentation.util

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.ScreenModelStore
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.core.stack.StackEvent
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.ScreenTransitionContent
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.plus
import soup.compose.material.motion.animation.materialSharedAxisX
import soup.compose.material.motion.animation.rememberSlideDistance
import tachiyomi.presentation.core.components.material.EggikuLastTap
import tachiyomi.presentation.core.components.material.EggikuMotion
import tachiyomi.presentation.core.components.material.EggikuScreenMotion
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.rememberRapidNavigation

/**
 * For invoking back press to the parent activity
 */
val LocalBackPress: ProvidableCompositionLocal<(() -> Unit)?> = staticCompositionLocalOf { null }

interface Tab : cafe.adriel.voyager.navigator.tab.Tab {
    suspend fun onReselect(navigator: Navigator) {}

    // SY -->
    @Composable
    fun isEnabled(): Boolean = true
    // SY <--
}

abstract class Screen : Screen {

    override val key: ScreenKey = uniqueScreenKey
}

/**
 * A variant of ScreenModel.coroutineScope except with the IO dispatcher instead of the
 * main dispatcher.
 */
val ScreenModel.ioCoroutineScope: CoroutineScope
    get() = ScreenModelStore.getOrPutDependency(
        screenModel = this,
        name = "ScreenModelIoCoroutineScope",
        factory = { key -> CoroutineScope(Dispatchers.IO + SupervisorJob()) + CoroutineName(key) },
        onDispose = { scope -> scope.cancel() },
    )

interface AssistContentScreen {
    fun onProvideAssistUrl(): String?
}

@Composable
fun DefaultNavigatorScreenTransition(
    navigator: Navigator,
    modifier: Modifier = Modifier,
) {
    val slideDistance = rememberSlideDistance()
    // KMK -->
    val motion = LocalEggikuMotion.current
    val rapid = rememberRapidNavigation(navigator.lastItem.key)
    ScreenTransition(
        navigator = navigator,
        transition = {
            eggikuScreenTransform(
                motion = motion,
                rapid = rapid,
                forward = navigator.lastEvent != StackEvent.Pop,
                slideDistance = slideDistance,
            )
        },
        modifier = modifier,
        shared = motion.screen == EggikuScreenMotion.SHARED && !motion.still && !motion.reduceMotion,
    )
    // KMK <--
}

// KMK -->
/**
 * Opening and closing screens, as picked under Motion > Screens. Smooth easing, no bounce, and the
 * new screen starts fading in right away so there's never a blank moment
 */
private fun eggikuScreenTransform(
    motion: EggikuMotion,
    rapid: Boolean,
    forward: Boolean,
    slideDistance: Int,
): ContentTransform {
    // Fast back-and-forth skips straight to where you end up
    if (motion.still || rapid) return EnterTransition.None togetherWith ExitTransition.None
    val fadeIn = fadeIn(motion.tween(SCREEN_IN_MILLIS))
    val fadeOut = fadeOut(motion.tween(SCREEN_OUT_MILLIS))
    if (motion.reduceMotion) return fadeIn togetherWith fadeOut
    return when (motion.screen) {
        EggikuScreenMotion.SLIDE -> materialSharedAxisX(forward, slideDistance, motion.ms(SCREEN_MILLIS))
        EggikuScreenMotion.FADE_RISE -> if (forward) {
            (fadeIn + slideInVertically(motion.tween(SCREEN_MILLIS)) { it / 16 }) togetherWith fadeOut
        } else {
            fadeIn togetherWith (fadeOut + slideOutVertically(motion.tween(SCREEN_OUT_MILLIS)) { it / 16 })
        }
        EggikuScreenMotion.ZOOM -> {
            val origin = TransformOrigin(EggikuLastTap.x, EggikuLastTap.y)
            if (forward) {
                val grow = scaleIn(motion.tween(SCREEN_MILLIS), initialScale = 0.88f, transformOrigin = origin)
                (fadeIn + grow) togetherWith (fadeOut + scaleOut(motion.tween(SCREEN_OUT_MILLIS), targetScale = 1.03f))
            } else {
                (fadeIn + scaleIn(motion.tween(SCREEN_MILLIS), initialScale = 1.03f)) togetherWith
                    (fadeOut + scaleOut(motion.tween(SCREEN_OUT_MILLIS), targetScale = 0.88f))
            }
        }
        // The cover flies on its own; the screens just cross-fade around it
        EggikuScreenMotion.SHARED -> {
            fadeIn(motion.tween(SCREEN_MILLIS)) togetherWith fadeOut(motion.tween(SCREEN_MILLIS))
        }
    }
}

private const val SCREEN_MILLIS = 320
private const val SCREEN_IN_MILLIS = 220
private const val SCREEN_OUT_MILLIS = 150

/** The pieces a shared cover needs to fly between screens; only there with Motion > Screens > Shared cover */
class EggikuSharedScopes(val shared: SharedTransitionScope, val animated: AnimatedVisibilityScope)

val LocalEggikuSharedScopes = staticCompositionLocalOf<EggikuSharedScopes?> { null }
// KMK <--

@Composable
fun ScreenTransition(
    navigator: Navigator,
    transition: AnimatedContentTransitionScope<Screen>.() -> ContentTransform,
    modifier: Modifier = Modifier,
    // KMK -->
    shared: Boolean = false,
    // KMK <--
    content: ScreenTransitionContent = { it.Content() },
) {
    // KMK -->
    // Registered before the content so back handlers inside screens (and nested navigators) keep priority even
    // when everything is composed at once, e.g. after the activity is recreated.
    BackHandler(enabled = navigator.canPop, onBack = navigator::pop)
    // KMK <--

    // KMK -->
    if (shared) {
        // Shared cover: covers on both screens are linked, so they fly from one place to the other
        SharedTransitionLayout(modifier) {
            val sharedScope = this
            AnimatedContent(
                targetState = navigator.lastItem,
                transitionSpec = transition,
                label = "transition",
                contentKey = { it.key },
            ) { screen ->
                CompositionLocalProvider(LocalEggikuSharedScopes provides EggikuSharedScopes(sharedScope, this)) {
                    navigator.saveableState("transition", screen) {
                        content(screen)
                    }
                }
            }
        }
        return
    }
    // KMK <--
    AnimatedContent(
        targetState = navigator.lastItem,
        transitionSpec = transition,
        modifier = modifier,
        label = "transition",
        // KMK -->
        // Key children by the same key saveableState uses, like Voyager's ScreenTransition. Keying by equality
        // lets two screens sharing a key be composed at once (e.g. a restored copy of an object screen and the
        // object itself), crashing with "Key <screen.key>:transition was used multiple times".
        contentKey = { it.key },
        // KMK <--
    ) { screen ->
        navigator.saveableState("transition", screen) {
            content(screen)
        }
    }
    // KMK: BackHandler moved above AnimatedContent
}
