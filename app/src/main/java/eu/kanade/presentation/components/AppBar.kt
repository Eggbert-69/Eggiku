package eu.kanade.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.ImmutableList
import mihon.feature.tutorial.EggikuTutorial
import mihon.feature.tutorial.eggikuTutorialTarget
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.EggikuGui
import tachiyomi.presentation.core.components.material.EggikuTopBarStyle
import tachiyomi.presentation.core.components.material.LocalEggikuTopBar
import tachiyomi.presentation.core.components.material.LocalGlassEnabled
import tachiyomi.presentation.core.components.material.eggikuGui
import tachiyomi.presentation.core.components.material.eggikuPop
import tachiyomi.presentation.core.components.material.glass
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.clearFocusOnSoftKeyboardHide
import tachiyomi.presentation.core.util.runOnEnterKeyPressed
import tachiyomi.presentation.core.util.secondaryItemAlpha
import tachiyomi.presentation.core.util.showSoftKeyboard

const val SEARCH_DEBOUNCE_MILLIS = 250L

@Composable
fun AppBar(
    title: String?,

    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    // Text
    subtitle: String? = null,
    // Up button
    navigateUp: (() -> Unit)? = null,
    navigationIcon: ImageVector? = null,
    // Menu
    actions: @Composable RowScope.() -> Unit = {},
    // Action mode
    actionModeCounter: Int = 0,
    onCancelActionMode: () -> Unit = {},
    actionModeActions: @Composable RowScope.() -> Unit = {},

    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val isActionMode by remember(actionModeCounter) {
        derivedStateOf { actionModeCounter > 0 }
    }

    AppBar(
        modifier = modifier,
        backgroundColor = backgroundColor,
        titleContent = {
            if (isActionMode) {
                AppBarTitle(actionModeCounter.toString())
            } else {
                AppBarTitle(title, subtitle = subtitle)
            }
        },
        navigateUp = navigateUp,
        navigationIcon = navigationIcon,
        actions = {
            if (isActionMode) {
                actionModeActions()
            } else {
                actions()
            }
        },
        isActionMode = isActionMode,
        onCancelActionMode = onCancelActionMode,
        scrollBehavior = scrollBehavior,
    )
}

@Composable
fun AppBar(
    // Title
    titleContent: @Composable () -> Unit,

    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    // Up button
    navigateUp: (() -> Unit)? = null,
    navigationIcon: ImageVector? = null,
    // Menu
    actions: @Composable RowScope.() -> Unit = {},
    // Action mode
    isActionMode: Boolean = false,
    onCancelActionMode: () -> Unit = {},

    // KMK -->
    goHome: (() -> Boolean?)? = null,
    /** Main tabs get their GUI's big header; off while searching */
    guiHeader: Boolean = true,
    // KMK <--

    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    // KMK -->
    // A GUI's main tabs (no back button) open with a big title instead of a toolbar
    val gui = eggikuGui
    if (gui != EggikuGui.CUSTOM && guiHeader && !isActionMode && navigateUp == null && goHome == null &&
        backgroundColor == null
    ) {
        EggikuGuiTabHeader(gui = gui, modifier = modifier, titleContent = titleContent, actions = actions)
        return
    }
    // Pages you go into (settings, downloads, migration, extensions...) get the GUI's own bar too
    if (gui != EggikuGui.CUSTOM && !isActionMode && navigateUp != null && backgroundColor == null) {
        EggikuGuiSubBar(
            gui = gui,
            modifier = modifier,
            titleContent = titleContent,
            navigateUp = navigateUp,
            navigationIcon = navigationIcon,
            goHome = goHome,
            actions = actions,
        )
        return
    }
    // Top bar look from the theme customizer; screens that pick their own bar color keep it
    val scheme = MaterialTheme.colorScheme
    val topBar = if (backgroundColor == null && !isActionMode) LocalEggikuTopBar.current else EggikuTopBarStyle.FROSTED
    val glassEnabled = LocalGlassEnabled.current && backgroundColor == null && topBar == EggikuTopBarStyle.FROSTED
    val barModifier = when {
        topBar == EggikuTopBarStyle.FADE -> modifier.background(
            Brush.verticalGradient(
                0f to scheme.background.copy(alpha = 0.94f),
                0.7f to scheme.background.copy(alpha = 0.7f),
                1f to Color.Transparent,
            ),
        )
        glassEnabled -> modifier.glass(outlined = false)
        else -> modifier
    }
    val barColors = when {
        topBar == EggikuTopBarStyle.ACCENT -> TopAppBarDefaults.topAppBarColors(
            containerColor = scheme.primary,
            scrolledContainerColor = scheme.primary,
            navigationIconContentColor = scheme.onPrimary,
            titleContentColor = scheme.onPrimary,
            actionIconContentColor = scheme.onPrimary,
        )
        topBar == EggikuTopBarStyle.SOLID -> TopAppBarDefaults.topAppBarColors(
            containerColor = scheme.surfaceContainer,
            scrolledContainerColor = scheme.surfaceContainer,
        )
        glassEnabled || topBar == EggikuTopBarStyle.FADE -> TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
        )
        else -> TopAppBarDefaults.topAppBarColors(
            containerColor = backgroundColor ?: scheme.surfaceColorAtElevation(
                elevation = if (isActionMode) 3.dp else 0.dp,
            ),
        )
    }
    // KMK <--
    Column(
        modifier = /* KMK --> */barModifier/* KMK <-- */,
    ) {
        TopAppBar(
            navigationIcon = {
                if (isActionMode) {
                    IconButton(onClick = onCancelActionMode) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(MR.strings.action_cancel),
                        )
                    }
                } else {
                    // KMK -->
                    Row {
                        // KMK <--
                        navigateUp?.let {
                            IconButton(onClick = it) {
                                UpIcon(navigationIcon = navigationIcon)
                            }
                        }
                        // KMK -->
                        goHome?.let {
                            IconButton(onClick = { it.invoke() }) {
                                UpIcon(navigationIcon = Icons.Filled.Home)
                            }
                        }
                        // KMK <--
                    }
                }
            },
            title = titleContent,
            actions = actions,
            colors = /* KMK --> */barColors/* KMK <-- */,
            scrollBehavior = scrollBehavior,
        )
    }
}

// KMK -->

/**
 * A GUI's bar for pages you go into. Floating Islands: a glass back button, a bold title and the
 * buttons in a glass capsule. Aurora: everything in one frosted capsule floating under the status bar.
 */
@Composable
private fun EggikuGuiSubBar(
    gui: EggikuGui,
    modifier: Modifier,
    titleContent: @Composable () -> Unit,
    navigateUp: () -> Unit,
    navigationIcon: ImageVector?,
    goHome: (() -> Boolean?)?,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fade = Modifier.background(
        Brush.verticalGradient(
            0f to colors.background.copy(alpha = 0.94f),
            0.8f to colors.background.copy(alpha = 0.6f),
            1f to Color.Transparent,
        ),
    )
    val titleStyle = MaterialTheme.typography.titleLarge.copy(
        fontWeight = FontWeight.ExtraBold,
        color = colors.onBackground,
    )
    val back: @Composable () -> Unit = {
        IconButton(onClick = navigateUp) { UpIcon(navigationIcon = navigationIcon) }
        goHome?.let {
            IconButton(onClick = { it.invoke() }) { UpIcon(navigationIcon = Icons.Filled.Home) }
        }
    }
    when (gui) {
        EggikuGui.AURORA -> Box(
            modifier = modifier
                .fillMaxWidth()
                .then(fade)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .glass(shape = CircleShape)
                    .padding(horizontal = 4.dp),
            ) {
                back()
                Box(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                    ProvideTextStyle(titleStyle.copy(fontSize = 18.sp)) { titleContent() }
                }
                actions()
            }
        }
        else -> Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
                .fillMaxWidth()
                .then(fade)
                .statusBarsPadding()
                .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Row(modifier = Modifier.glass(shape = CircleShape)) { back() }
            Box(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                ProvideTextStyle(titleStyle) { titleContent() }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.glass(shape = CircleShape),
                content = actions,
            )
        }
    }
}

/**
 * A GUI's header for the main tabs. Floating Islands: a big bold title with the buttons in a glass
 * capsule. Aurora: a bold title with a frosted capsule.
 */
@Composable
private fun EggikuGuiTabHeader(
    gui: EggikuGui,
    modifier: Modifier,
    titleContent: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val titleStyle = when (gui) {
        EggikuGui.AURORA -> type.headlineMedium.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 30.sp,
            letterSpacing = (-0.5).sp,
        )
        else -> type.headlineLarge.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 34.sp,
            letterSpacing = (-1).sp,
        )
    }
    val background = Modifier.background(
        Brush.verticalGradient(
            0f to colors.background.copy(alpha = 0.94f),
            0.75f to colors.background.copy(alpha = 0.7f),
            1f to Color.Transparent,
        ),
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(background)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            ProvideTextStyle(titleStyle.copy(color = colors.onBackground)) {
                titleContent()
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.glass(shape = CircleShape),
            content = actions,
        )
    }
}
// KMK <--

@Composable
fun AppBarTitle(
    title: String?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(modifier = modifier) {
        title?.let {
            Text(
                text = it,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.basicMarquee(
                    repeatDelayMillis = 2_000,
                ),
            )
        }
    }
}

@Composable
fun AppBarActions(
    actions: ImmutableList<AppBar.AppBarAction>,
) {
    var showMenu by remember { mutableStateOf(false) }

    actions.filterIsInstance<AppBar.Action>().map {
        TooltipBox(
            positionProvider = rememberTooltipPositionProvider(/* KMK --> */TooltipAnchorPosition.Below/* KMK <-- */),
            tooltip = {
                PlainTooltip {
                    Text(it.title)
                }
            },
            state = rememberTooltipState(),
            focusable = false,
        ) {
            IconButton(
                onClick = it.onClick,
                enabled = it.enabled,
                // KMK -->
                modifier = Modifier.eggikuTutorialTarget(EggikuTutorial.actionTarget(it.title)),
                // KMK <--
            ) {
                Icon(
                    imageVector = it.icon,
                    tint = it.iconTint ?: LocalContentColor.current,
                    contentDescription = it.title,
                    // KMK -->
                    // Pops when the icon changes, e.g. bookmarking or cracking the 18+ egg
                    modifier = Modifier.eggikuPop(it.icon),
                    // KMK <--
                )
            }
        }
    }

    // KMK -->
    actions.filterIsInstance<AppBar.ActionCompose>().map {
        TooltipBox(
            positionProvider = rememberTooltipPositionProvider(/* KMK --> */TooltipAnchorPosition.Below/* KMK <-- */),
            tooltip = {
                PlainTooltip {
                    Text(it.title)
                }
            },
            state = rememberTooltipState(),
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                it.content()
            }
        }
    }
    // KMK <--

    val overflowActions = actions.filterIsInstance<AppBar.OverflowAction>()
    if (overflowActions.isNotEmpty()) {
        TooltipBox(
            positionProvider = rememberTooltipPositionProvider(/* KMK --> */TooltipAnchorPosition.Below/* KMK <-- */),
            tooltip = {
                PlainTooltip {
                    Text(stringResource(MR.strings.action_menu_overflow_description))
                }
            },
            state = rememberTooltipState(),
            focusable = false,
        ) {
            IconButton(
                onClick = { showMenu = !showMenu },
                // KMK -->
                modifier = Modifier.eggikuTutorialTarget(EggikuTutorial.OVERFLOW),
                // KMK <--
            ) {
                Icon(
                    Icons.Outlined.MoreVert,
                    contentDescription = stringResource(MR.strings.action_menu_overflow_description),
                )
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
        ) {
            overflowActions.map {
                DropdownMenuItem(
                    onClick = {
                        it.onClick()
                        showMenu = false
                    },
                    text = { Text(it.title, fontWeight = FontWeight.Normal) },
                )
            }
        }
    }
}

/**
 * @param searchEnabled Set to false if you don't want to show search action.
 * @param searchQuery If null, use normal toolbar.
 * @param placeholderText If null, [MR.strings.action_search_hint] is used.
 */
@Composable
fun SearchToolbar(
    searchQuery: String?,
    onChangeSearchQuery: (String?) -> Unit,
    modifier: Modifier = Modifier,
    titleContent: @Composable () -> Unit = {},
    navigateUp: (() -> Unit)? = null,
    searchEnabled: Boolean = true,
    placeholderText: String? = null,
    onSearch: (String) -> Unit = {},
    onClickCloseSearch: () -> Unit = { onChangeSearchQuery(null) },
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val focusRequester = remember { FocusRequester() }

    AppBar(
        modifier = modifier,
        // KMK -->
        guiHeader = searchQuery == null,
        // KMK <--
        titleContent = {
            if (searchQuery == null) return@AppBar titleContent()

            val keyboardController = LocalSoftwareKeyboardController.current
            val focusManager = LocalFocusManager.current

            val searchAndClearFocus: () -> Unit = f@{
                if (searchQuery.isBlank()) return@f
                onSearch(searchQuery)
                focusManager.clearFocus()
                keyboardController?.hide()
                focusManager.moveFocus(FocusDirection.Next)
            }

            BasicTextField(
                value = searchQuery,
                onValueChange = onChangeSearchQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .runOnEnterKeyPressed(action = searchAndClearFocus)
                    .showSoftKeyboard(remember { searchQuery.isEmpty() })
                    .clearFocusOnSoftKeyboardHide(),
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Normal,
                    fontSize = 18.sp,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { searchAndClearFocus() }),
                singleLine = true,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
                visualTransformation = visualTransformation,
                interactionSource = interactionSource,
                decorationBox = { innerTextField ->
                    TextFieldDefaults.DecorationBox(
                        value = searchQuery,
                        innerTextField = innerTextField,
                        enabled = true,
                        singleLine = true,
                        visualTransformation = visualTransformation,
                        interactionSource = interactionSource,
                        placeholder = {
                            Text(
                                modifier = Modifier.secondaryItemAlpha(),
                                text = (placeholderText ?: stringResource(MR.strings.action_search_hint)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Normal,
                                ),
                            )
                        },
                        container = {},
                    )
                },
            )
        },
        navigateUp = if (searchQuery == null) navigateUp else onClickCloseSearch,
        actions = {
            key("search") {
                val onClick = { onChangeSearchQuery("") }

                if (!searchEnabled) {
                    // Don't show search action
                } else if (searchQuery == null) {
                    TooltipBox(
                        positionProvider = rememberTooltipPositionProvider(/* KMK --> */TooltipAnchorPosition.Below/* KMK <-- */),
                        tooltip = {
                            PlainTooltip {
                                Text(stringResource(MR.strings.action_search))
                            }
                        },
                        state = rememberTooltipState(),
                        focusable = false,
                    ) {
                        IconButton(
                            onClick = onClick,
                            // KMK -->
                            modifier = Modifier.eggikuTutorialTarget(
                                EggikuTutorial.actionTarget(stringResource(MR.strings.action_search)),
                            ),
                            // KMK <--
                        ) {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = stringResource(MR.strings.action_search),
                            )
                        }
                    }
                } else if (searchQuery.isNotEmpty()) {
                    TooltipBox(
                        positionProvider = rememberTooltipPositionProvider(/* KMK --> */TooltipAnchorPosition.Below/* KMK <-- */),
                        tooltip = {
                            PlainTooltip {
                                Text(stringResource(MR.strings.action_reset))
                            }
                        },
                        state = rememberTooltipState(),
                        focusable = false,
                    ) {
                        IconButton(
                            onClick = {
                                onClick()
                                focusRequester.requestFocus()
                            },
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = stringResource(MR.strings.action_reset),
                            )
                        }
                    }
                }
            }

            key("actions") { actions() }
        },
        isActionMode = false,
        scrollBehavior = scrollBehavior,
    )
}

@Composable
fun UpIcon(
    modifier: Modifier = Modifier,
    navigationIcon: ImageVector? = null,
) {
    val icon = navigationIcon
        ?: Icons.AutoMirrored.Outlined.ArrowBack
    Icon(
        imageVector = icon,
        contentDescription = stringResource(MR.strings.action_bar_up_description),
        modifier = modifier,
    )
}

sealed interface AppBar {
    sealed interface AppBarAction

    data class Action(
        val title: String,
        val icon: ImageVector,
        val iconTint: Color? = null,
        val onClick: () -> Unit,
        val enabled: Boolean = true,
    ) : AppBarAction

    // KMK -->
    data class ActionCompose(
        val title: String,
        val content: @Composable () -> Unit,
    ) : AppBarAction
    // KMK <--

    data class OverflowAction(
        val title: String,
        val onClick: () -> Unit,
    ) : AppBarAction
}
