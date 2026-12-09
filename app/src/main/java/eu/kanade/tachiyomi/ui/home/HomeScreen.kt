package eu.kanade.tachiyomi.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.library.components.EggikuOfflineOverlay
import eu.kanade.presentation.music.EggikuBigPlayerHost
import eu.kanade.presentation.music.EggikuNowPlayingBar
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.data.offline.EggikuOffline
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.libraryUpdateError.LibraryUpdateErrorScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.eggikuTutorialTarget
import soup.compose.material.motion.animation.materialFadeThroughIn
import soup.compose.material.motion.animation.materialFadeThroughOut
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.EggikuEffect
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.EggikuTabMotion
import tachiyomi.presentation.core.components.material.LocalEggikuEffect
import tachiyomi.presentation.core.components.material.LocalEggikuMotion
import tachiyomi.presentation.core.components.material.LocalGlassEnabled
import tachiyomi.presentation.core.components.material.LocalScaffoldExtraBottomInset
import tachiyomi.presentation.core.components.material.NavigationBar
import tachiyomi.presentation.core.components.material.NavigationRail
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.eggikuInkLabel
import tachiyomi.presentation.core.components.material.eggikuMaterialBase
import tachiyomi.presentation.core.components.material.eggikuMaterialPill
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object HomeScreen : Screen() {
    @Suppress("unused")
    private fun readResolve(): Any = HomeScreen

    private val librarySearchEvent = Channel<String>()
    private val openTabEvent = Channel<Tab>()
    private val showBottomNavEvent = Channel<Boolean>()

    @Suppress("ConstPropertyName")
    private const val TabFadeDuration = /* KMK --> */140/* KMK <-- */

    @Suppress("ConstPropertyName")
    private const val TabNavigatorKey = "HomeTabs"

    private val TABS = listOf(
        LibraryTab,
        UpdatesTab,
        HistoryTab,
        BrowseTab,
        MoreTab,
    )

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow

        // SY -->
        val scope = rememberCoroutineScope()
        val alwaysShowLabel by remember {
            Injekt.get<UiPreferences>().bottomBarLabels().asState(scope)
        }
        // SY <--

        TabNavigator(
            tab = LibraryTab,
            key = TabNavigatorKey,
        ) { tabNavigator ->
            // Provide usable navigator to content screen
            CompositionLocalProvider(LocalNavigator provides navigator) {
                // KMK -->
                val gui = eggikuGui
                val tabletUi = isTabletUi()
                Box(Modifier.fillMaxSize()) {
                    // KMK <--
                    Scaffold(
                        // KMK -->
                        // Midnight Ink: a masthead with the tabs across the top instead of a bottom bar
                        topBar = {
                            if (gui == EggikuGui.MIDNIGHT_INK && !tabletUi) InkMasthead()
                        },
                        // KMK <--
                        startBar = {
                            if (isTabletUi()) {
                                NavigationRail(
                                    // KMK -->
                                    modifier = Modifier.eggikuTabSlide(),
                                    // KMK <--
                                ) {
                                    TABS
                                        // SY -->
                                        .fastFilter { it.isEnabled() }
                                        // SY <--
                                        .fastForEach {
                                            NavigationRailItem(it/* SY --> */, alwaysShowLabel/* SY <-- */)
                                        }
                                }
                            }
                        },
                        bottomBar = {
                            // KMK -->
                            // Eggiku: the now-playing bar sits just above the tabs while music plays
                            if (isTabletUi()) {
                                EggikuNowPlayingBar(modifier = Modifier.navigationBarsPadding())
                            }
                            // KMK <--
                            if (!isTabletUi()) {
                                val bottomNavVisible by produceState(initialValue = true) {
                                    showBottomNavEvent.receiveAsFlow().collectLatest { value = it }
                                }
                                // KMK -->
                                Column {
                                    EggikuNowPlayingBar(
                                        modifier = if (bottomNavVisible) Modifier else Modifier.navigationBarsPadding(),
                                    )
                                    // KMK <--
                                    AnimatedVisibility(
                                        // KMK -->
                                        visible = bottomNavVisible && gui != EggikuGui.MIDNIGHT_INK,
                                        // KMK <--
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        // KMK -->
                                        when (gui) {
                                            EggikuGui.FLOATING_ISLANDS -> NavigationBar(
                                                modifier = Modifier.eggikuTabSlide(),
                                            ) {
                                                TABS.fastFilter { it.isEnabled() }.fastForEach { IslandsNavItem(it) }
                                            }
                                            EggikuGui.AURORA -> AuroraNavBar(
                                                TABS.fastFilter { it.isEnabled() },
                                            )
                                            else -> Unit
                                        }
                                        if (gui == EggikuGui.CUSTOM) {
                                            // KMK <--
                                            NavigationBar(
                                                // KMK -->
                                                modifier = Modifier.eggikuTabSlide(),
                                                // KMK <--
                                            ) {
                                                TABS
                                                    // SY -->
                                                    .fastFilter { it.isEnabled() }
                                                    // SY <--
                                                    .fastForEach {
                                                        NavigationBarItem(it/* SY --> */, alwaysShowLabel/* SY <-- */)
                                                    }
                                            }
                                            // KMK -->
                                        }
                                        // KMK <--
                                    }
                                    // KMK -->
                                }
                                // KMK <--
                            }
                        },
                        contentWindowInsets = WindowInsets(0),
                    ) { contentPadding ->
                        // KMK -->
                        // With glass on, tabs draw behind the floating navigation bar and keep its height clear
                        val glassEnabled = LocalGlassEnabled.current
                        val layoutDirection = LocalLayoutDirection.current
                        val bodyPadding = if (glassEnabled) {
                            PaddingValues(
                                start = contentPadding.calculateStartPadding(layoutDirection),
                                top = contentPadding.calculateTopPadding(),
                                end = contentPadding.calculateEndPadding(layoutDirection),
                            )
                        } else {
                            contentPadding
                        }
                        val extraBottomInset = if (glassEnabled) contentPadding.calculateBottomPadding() else 0.dp
                        // KMK <--
                        Box(
                            modifier = Modifier
                                .padding(/* KMK --> */bodyPadding/* KMK <-- */)
                                .consumeWindowInsets(contentPadding),
                        ) {
                            // KMK -->
                            val motion = LocalEggikuMotion.current
                            // KMK <--
                            AnimatedContent(
                                targetState = tabNavigator.current,
                                transitionSpec = {
                                    // KMK -->
                                    // Motion > Tabs
                                    val forward = TABS.indexOfFirst { it::class == targetState::class } >
                                        TABS.indexOfFirst { it::class == initialState::class }
                                    when {
                                        motion.still || motion.tab == EggikuTabMotion.INSTANT -> {
                                            EnterTransition.None togetherWith ExitTransition.None
                                        }
                                        motion.tab == EggikuTabMotion.SLIDE && !motion.reduceMotion -> {
                                            val slide = motion.tween<IntOffset>(260)
                                            val enter = slideInHorizontally(slide) { width ->
                                                if (forward) width / 3 else -width / 3
                                            }
                                            val exit = slideOutHorizontally(motion.tween(200)) { width ->
                                                if (forward) -width / 3 else width / 3
                                            }
                                            (enter + fadeIn(motion.tween(200))) togetherWith
                                                (exit + fadeOut(motion.tween(150)))
                                        }
                                        else -> {
                                            val fade = motion.ms(TabFadeDuration).coerceAtLeast(1)
                                            // KMK <--
                                            materialFadeThroughIn(initialScale = 1f, durationMillis = fade) togetherWith
                                                materialFadeThroughOut(durationMillis = fade)
                                            // KMK -->
                                        }
                                    }
                                    // KMK <--
                                },
                                label = "tabContent",
                                contentKey = { it.key },
                            ) {
                                tabNavigator.saveableState(key = "currentTab", it) {
                                    // KMK -->
                                    CompositionLocalProvider(LocalScaffoldExtraBottomInset provides extraBottomInset) {
                                        // KMK <--
                                        it.Content()
                                        // KMK -->
                                    }
                                    // KMK <--
                                }
                            }
                        }
                    }
                    // KMK -->
                    // Eggiku Offline mode: "You're offline", "Back online" and the short pill
                    EggikuOfflineOverlay()
                    EggikuBigPlayerHost()
                }
                // KMK <--
            }

            val goToLibraryTab = { tabNavigator.current = LibraryTab }

            BackHandler(enabled = tabNavigator.current != LibraryTab, onBack = goToLibraryTab)

            // KMK -->
            val eggikuContext = LocalContext.current
            // KMK <--
            LaunchedEffect(Unit) {
                // KMK -->
                launch { EggikuOffline.watch(eggikuContext) }
                // KMK <--
                launch {
                    librarySearchEvent.receiveAsFlow().collectLatest {
                        goToLibraryTab()
                        LibraryTab.search(it)
                    }
                }
                launch {
                    openTabEvent.receiveAsFlow().collectLatest {
                        tabNavigator.current = when (it) {
                            is Tab.Library -> LibraryTab
                            Tab.Updates -> UpdatesTab
                            Tab.History -> HistoryTab
                            is Tab.Browse -> {
                                if (it.toExtensions) {
                                    BrowseTab.showExtension()
                                }
                                BrowseTab
                            }
                            is Tab.More -> MoreTab
                        }

                        if (it is Tab.Library && it.mangaIdToOpen != null) {
                            navigator.push(MangaScreen(it.mangaIdToOpen))
                        }
                        if (it is Tab.More) {
                            if (it.toDownloads) {
                                navigator.push(DownloadQueueScreen)
                                // KMK -->
                            } else if (it.toLibraryUpdateErrors) {
                                navigator.push(LibraryUpdateErrorScreen())
                                // KMK <--
                            }
                        }
                    }
                }
            }
        }
    }

    // KMK -->
    // Eggiku tab bar: touch a tab and the highlight jumps there right away; keep your finger down and
    // slide along the bar to move it, let go to switch. Slide off the bar to cancel.
    private const val SLIDE_CANCEL_DP = 56
    private val slideBounds = mutableStateMapOf<String, Rect>()
    private val slideTabs = mutableMapOf<String, eu.kanade.presentation.util.Tab>()
    private var slideHover by mutableStateOf<String?>(null)

    @Composable
    private fun Modifier.eggikuTabSlide(): Modifier {
        val tabNavigator = LocalTabNavigator.current
        val navigator by rememberUpdatedState(LocalNavigator.currentOrThrow)
        val scope = rememberCoroutineScope()
        val haptics = LocalHapticFeedback.current
        var origin by remember { mutableStateOf<LayoutCoordinates?>(null) }
        fun keyAt(position: Offset, nearest: Boolean): String? {
            val coordinates = origin?.takeIf { it.isAttached } ?: return null
            val root = coordinates.localToRoot(position)
            val hit = slideBounds.entries.firstOrNull { it.value.contains(root) }?.key
            if (hit != null || !nearest) return hit
            // Mid-slide, gaps between tabs go to the nearest one so the highlight never drops out
            return slideBounds.entries.minByOrNull { (it.value.center - root).getDistanceSquared() }?.key
        }
        return this
            .onGloballyPositioned { origin = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startKey = keyAt(down.position, nearest = false) ?: return@awaitEachGesture
                    down.consume()
                    slideHover = startKey
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val cancelPx = SLIDE_CANCEL_DP.dp.toPx()
                    var moved = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        val p = change.position
                        val inside = p.x > -cancelPx && p.y > -cancelPx &&
                            p.x < size.width + cancelPx && p.y < size.height + cancelPx
                        val key = if (inside) keyAt(p, nearest = true) else null
                        if (key != slideHover) {
                            slideHover = key
                            if (key != null) {
                                moved = moved || key != startKey
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                    val picked = slideHover?.let { slideTabs[it] }
                    slideHover = null
                    when {
                        picked == null -> Unit
                        tabNavigator.current::class != picked::class -> tabNavigator.current = picked
                        !moved -> scope.launch { picked.onReselect(navigator) }
                    }
                }
            }
    }

    /**
     * One tab in the bar or the unfolded side rail. The pill springs in under the tab you're on (or
     * your finger), sized to fit so it's never cut off at the bar's rounded ends.
     */
    @Composable
    private fun EggikuNavItem(
        tab: eu.kanade.presentation.util.Tab,
        alwaysShowLabel: Boolean,
        rail: Boolean,
        modifier: Modifier = Modifier,
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = tabNavigator.current::class == tab::class
        val slideKey = tab::class.java.name
        slideTabs[slideKey] = tab
        DisposableEffect(slideKey) { onDispose { slideBounds.remove(slideKey) } }
        val shownSelected = slideHover?.let { it == slideKey } ?: selected
        val motion = LocalEggikuMotion.current
        val amount by animateFloatAsState(
            targetValue = if (shownSelected) 1f else 0f,
            // Motion > Tabs: Bounce stretches the highlight over with a wobble, Instant snaps it
            animationSpec = when {
                motion.still || motion.tab == EggikuTabMotion.INSTANT -> snap()
                motion.tab == EggikuTabMotion.BOUNCE -> motion.spring(Spring.StiffnessMediumLow)
                else -> motion.tween(200)
            },
            label = "tabPill",
        )
        val colors = MaterialTheme.colorScheme
        // KMK -->
        // Comic Universe: the highlight is polished metal, satin or glowing, with matching text
        val materialPill = eggikuMaterialPill()
        val onPill = if (materialPill != null) eggikuMaterialBase().second else colors.onSecondaryContainer
        val contentColor = lerp(colors.onSurfaceVariant, onPill, amount.coerceIn(0f, 1f))
        // KMK <--
        // Offline: Updates and Browse need the internet, so they fade back
        val online by EggikuOffline.online.collectAsState()
        val needsInternet = !online && (tab is UpdatesTab || tab is BrowseTab)
        Column(
            modifier = modifier
                .graphicsLayer { alpha = if (needsInternet) 0.38f else 1f }
                .onGloballyPositioned { slideBounds[slideKey] = it.boundsInRoot() }
                .eggikuTutorialTarget(EggikuTutorial.tabTarget(tab))
                .semantics(mergeDescendants = true) {
                    role = Role.Tab
                    this.selected = selected
                    onClick {
                        if (!selected) tabNavigator.current = tab else scope.launch { tab.onReselect(navigator) }
                        true
                    }
                }
                .then(if (rail) Modifier.width(80.dp).padding(vertical = 6.dp) else Modifier.fillMaxHeight()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .widthIn(max = 56.dp)
                    .fillMaxWidth()
                    .height(32.dp),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            scaleX = 0.5f + 0.5f * amount
                            alpha = amount.coerceIn(0f, 1f)
                        }
                        .then(
                            // Volcanic: the highlight glows like magma
                            if (materialPill != null) {
                                Modifier.background(materialPill, CircleShape)
                            } else if (LocalEggikuEffect.current == EggikuEffect.VOLCANIC) {
                                Modifier.background(
                                    Brush.horizontalGradient(listOf(colors.primary, colors.secondary)),
                                    CircleShape,
                                    alpha = 0.6f,
                                )
                            } else {
                                Modifier.background(colors.secondaryContainer, CircleShape)
                            },
                        ),
                )
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    NavigationIconItem(tab)
                }
            }
            Text(
                text = tab.options.title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .graphicsLayer { alpha = if (alwaysShowLabel) 1f else amount.coerceIn(0f, 1f) },
            )
        }
    }
    // KMK <--

    // KMK -->
    /** Tap or reselect a tab, like the regular tab bar */
    @Composable
    private fun rememberTabClick(tab: eu.kanade.presentation.util.Tab): () -> Unit {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        return {
            if (tabNavigator.current::class != tab::class) {
                tabNavigator.current = tab
            } else {
                scope.launch { tab.onReselect(navigator) }
            }
        }
    }

    /**
     * Floating Islands: the tab you're on grows into a colored pill with its icon and name; the others
     * are just icons. Slide along the bar to move between tabs, as with the regular bar.
     */
    @Composable
    private fun RowScope.IslandsNavItem(tab: eu.kanade.presentation.util.Tab) {
        val tabNavigator = LocalTabNavigator.current
        val selected = tabNavigator.current::class == tab::class
        val slideKey = tab::class.java.name
        slideTabs[slideKey] = tab
        DisposableEffect(slideKey) { onDispose { slideBounds.remove(slideKey) } }
        val shownSelected = slideHover?.let { it == slideKey } ?: selected
        val motion = LocalEggikuMotion.current
        val amount by animateFloatAsState(
            targetValue = if (shownSelected) 1f else 0f,
            animationSpec = if (motion.still) snap() else motion.spring(Spring.StiffnessMediumLow),
            label = "islandsPill",
        )
        val colors = MaterialTheme.colorScheme
        val shown = amount.coerceIn(0f, 1f)
        val online by EggikuOffline.online.collectAsState()
        val needsInternet = !online && (tab is UpdatesTab || tab is BrowseTab)
        val onClick = rememberTabClick(tab)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f + amount * 1.2f)
                .fillMaxHeight()
                .graphicsLayer { alpha = if (needsInternet) 0.38f else 1f }
                .onGloballyPositioned { slideBounds[slideKey] = it.boundsInRoot() }
                .eggikuTutorialTarget(EggikuTutorial.tabTarget(tab))
                .semantics(mergeDescendants = true) {
                    role = Role.Tab
                    this.selected = selected
                    onClick {
                        onClick()
                        true
                    }
                },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(44.dp)
                    .graphicsLayer { clip = false }
                    .background(colors.primary.copy(alpha = shown), CircleShape)
                    .padding(horizontal = 12.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides lerp(colors.onSurfaceVariant, colors.onPrimary, shown)) {
                    NavigationIconItem(tab)
                    if (shown > 0.5f) {
                        Text(
                            text = tab.options.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .graphicsLayer { alpha = (shown - 0.5f) * 2f },
                        )
                    }
                }
            }
        }
    }

    /**
     * Aurora: a frosted capsule with the tabs and their names, and Browse split off into its own round
     * button beside it.
     */
    @Composable
    private fun AuroraNavBar(tabs: List<eu.kanade.presentation.util.Tab>) {
        val tabNavigator = LocalTabNavigator.current
        val colors = MaterialTheme.colorScheme
        val browse = tabs.firstOrNull { it is BrowseTab }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .glass(shape = CircleShape)
                    .padding(horizontal = 6.dp)
                    .selectableGroup(),
            ) {
                tabs.filter { it !is BrowseTab }.fastForEach { tab ->
                    val selected = tabNavigator.current::class == tab::class
                    val onClick = rememberTabClick(tab)
                    val pill by animateColorAsState(
                        if (selected) colors.onSurface.copy(alpha = 0.12f) else Color.Transparent,
                        label = "auroraPill",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(CircleShape)
                            .background(pill)
                            .eggikuTutorialTarget(EggikuTutorial.tabTarget(tab))
                            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides if (selected) colors.onSurface else colors.onSurfaceVariant,
                        ) {
                            NavigationIconItem(tab)
                            Text(
                                text = tab.options.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (browse != null) {
                val selected = tabNavigator.current::class == browse::class
                val onClick = rememberTabClick(browse)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .then(
                            if (selected) {
                                Modifier.background(colors.primary, CircleShape)
                            } else {
                                Modifier.glass(shape = CircleShape)
                            },
                        )
                        .clip(CircleShape)
                        .eggikuTutorialTarget(EggikuTutorial.tabTarget(browse))
                        .selectable(selected = selected, role = Role.Tab, onClick = onClick),
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides if (selected) colors.onPrimary else colors.onSurface,
                    ) {
                        NavigationIconItem(browse)
                    }
                }
            }
        }
    }

    /**
     * Midnight Ink: today's date, the Eggiku wordmark, and the tabs as spaced-out capitals on a thin
     * line, underlined under the one you're on.
     */
    @Composable
    private fun InkMasthead() {
        val tabNavigator = LocalTabNavigator.current
        val colors = MaterialTheme.colorScheme
        val date = remember {
            java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("EEE · MMM d", java.util.Locale.getDefault()))
                .uppercase(java.util.Locale.getDefault())
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .statusBarsPadding()
                .padding(horizontal = 22.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
            ) {
                Text(
                    text = date,
                    style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Text(
                    text = stringResource(MR.strings.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif),
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            HorizontalDivider(thickness = 1.dp, color = colors.onBackground)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                TABS.fastFilter { it.isEnabled() }.fastForEach { tab ->
                    val selected = tabNavigator.current::class == tab::class
                    val onClick = rememberTabClick(tab)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .eggikuTutorialTarget(EggikuTutorial.tabTarget(tab))
                            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                            .padding(top = 12.dp),
                    ) {
                        Text(
                            text = tab.options.title.uppercase(),
                            style = eggikuInkLabel(MaterialTheme.typography.labelSmall),
                            color = if (selected) colors.onBackground else colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Box(
                            Modifier
                                .padding(top = 7.dp)
                                .width(24.dp)
                                .height(2.dp)
                                .background(if (selected) colors.primary else Color.Transparent),
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = colors.onBackground.copy(alpha = 0.16f))
        }
    }
    // KMK <--

    @Composable
    private fun RowScope.NavigationBarItem(
        tab: eu.kanade.presentation.util.Tab,
        // SY -->
        alwaysShowLabel: Boolean,
        // SY <--
    ) {
        // KMK -->
        EggikuNavItem(tab, alwaysShowLabel, rail = false, modifier = Modifier.weight(1f))
        // KMK <--
    }

    @Composable
    fun NavigationRailItem(
        tab: eu.kanade.presentation.util.Tab,
        // SY -->
        alwaysShowLabel: Boolean,
        // SY <--
    ) {
        // KMK -->
        EggikuNavItem(tab, alwaysShowLabel, rail = true)
        // KMK <--
    }

    @Composable
    private fun NavigationIconItem(tab: eu.kanade.presentation.util.Tab) {
        BadgedBox(
            badge = {
                when {
                    tab is UpdatesTab -> {
                        val count by produceState(initialValue = 0) {
                            val pref = Injekt.get<LibraryPreferences>()
                            combine(
                                pref.newShowUpdatesCount().changes(),
                                pref.newUpdatesCount().changes(),
                            ) { show, count -> if (show) count else 0 }
                                .collectLatest { value = it }
                        }
                        if (count > 0) {
                            Badge {
                                val desc = pluralStringResource(
                                    MR.plurals.notification_chapters_generic,
                                    count = count,
                                    count,
                                )
                                Text(
                                    text = count.toString(),
                                    modifier = Modifier.semantics { contentDescription = desc },
                                )
                            }
                        }
                    }
                    BrowseTab::class.isInstance(tab) -> {
                        val count by produceState(initialValue = 0) {
                            Injekt.get<SourcePreferences>().extensionUpdatesCount().changes()
                                .collectLatest { value = it }
                        }
                        if (count > 0) {
                            Badge {
                                val desc = pluralStringResource(
                                    MR.plurals.update_check_notification_ext_updates,
                                    count = count,
                                    count,
                                )
                                Text(
                                    text = count.toString(),
                                    modifier = Modifier.semantics { contentDescription = desc },
                                )
                            }
                        }
                    }
                }
            },
        ) {
            Icon(
                painter = tab.options.icon!!,
                contentDescription = tab.options.title,
                // KMK -->
                modifier = Modifier.eggikuTabTapAnimation(tab),
                // KMK <--
            )
        }
    }

    // KMK -->
    /**
     * Eggiku: each tab icon does its own little move when you switch to it. The bookcase rocks
     * (the egg wobbles), the bell jingles, the portal door stretches open; the others pop.
     */
    @Composable
    private fun Modifier.eggikuTabTapAnimation(tab: eu.kanade.presentation.util.Tab): Modifier {
        val tabNavigator = LocalTabNavigator.current
        val selected = tabNavigator.current::class == tab::class
        val motion = LocalEggikuMotion.current
        // The little icon dances are part of Motion > Tabs > Bounce
        val reduceMotion = motion.still || motion.reduceMotion || motion.tab != EggikuTabMotion.BOUNCE
        val rotation = remember { Animatable(0f) }
        val scaleX = remember { Animatable(1f) }
        val scaleY = remember { Animatable(1f) }
        var wasSelected by remember { mutableStateOf(selected) }
        LaunchedEffect(selected) {
            val justSelected = selected && !wasSelected
            wasSelected = selected
            if (!justSelected || reduceMotion) return@LaunchedEffect
            when (tab) {
                is LibraryTab -> rotation.animateTo(
                    0f,
                    keyframes {
                        durationMillis = 420
                        0f at 0
                        -9f at 90
                        7f at 200
                        -3f at 310
                        0f at 420
                    },
                )
                is UpdatesTab -> rotation.animateTo(
                    0f,
                    keyframes {
                        durationMillis = 520
                        0f at 0
                        16f at 70
                        -13f at 160
                        9f at 250
                        -5f at 340
                        2f at 430
                        0f at 520
                    },
                )
                is BrowseTab -> coroutineScope {
                    launch {
                        scaleY.animateTo(
                            1f,
                            keyframes {
                                durationMillis = 360
                                1f at 0
                                0.78f at 90
                                1.16f at 210
                                1f at 360
                            },
                        )
                    }
                    scaleX.animateTo(
                        1f,
                        keyframes {
                            durationMillis = 360
                            1f at 0
                            1.14f at 90
                            0.92f at 210
                            1f at 360
                        },
                    )
                }
                else -> coroutineScope {
                    val pop = keyframes<Float> {
                        durationMillis = 240
                        1f at 0
                        1.18f at 90
                        0.96f at 170
                        1f at 240
                    }
                    launch { scaleY.animateTo(1f, pop) }
                    scaleX.animateTo(1f, pop)
                }
            }
        }
        return this.graphicsLayer {
            rotationZ = rotation.value
            this.scaleX = scaleX.value
            this.scaleY = scaleY.value
            // The bell swings from its top; the others from the bottom, like they're sitting on a shelf
            transformOrigin = if (tab is UpdatesTab) TransformOrigin(0.5f, 0.1f) else TransformOrigin(0.5f, 0.9f)
        }
    }
    // KMK <--

    suspend fun search(query: String) {
        librarySearchEvent.send(query)
    }

    suspend fun openTab(tab: Tab) {
        openTabEvent.send(tab)
    }

    suspend fun showBottomNav(show: Boolean) {
        showBottomNavEvent.send(show)
    }

    sealed interface Tab {
        data class Library(val mangaIdToOpen: Long? = null) : Tab
        data object Updates : Tab
        data object History : Tab
        data class Browse(val toExtensions: Boolean = false) : Tab
        data class More(
            val toDownloads: Boolean,
            // KMK -->
            val toLibraryUpdateErrors: Boolean = false,
            // KMK <--
        ) : Tab
    }
}
