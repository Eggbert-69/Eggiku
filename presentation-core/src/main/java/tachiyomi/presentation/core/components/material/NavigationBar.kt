package tachiyomi.presentation.core.components.material

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * M3 Navbar with no horizontal spacer
 *
 * @see [androidx.compose.material3.NavigationBar]
 */
@Composable
fun NavigationBar(
    modifier: Modifier = Modifier,
    containerColor: Color = NavigationBarDefaults.containerColor,
    contentColor: Color = MaterialTheme.colorScheme.contentColorFor(containerColor),
    tonalElevation: Dp = NavigationBarDefaults.Elevation,
    windowInsets: WindowInsets = NavigationBarDefaults.windowInsets,
    // KMK -->
    /** Aurora GUIs: a round button split off to the right of the tabs, like search */
    eggikuTrailing: (@Composable () -> Unit)? = null,
    // KMK <--
    content: @Composable RowScope.() -> Unit,
) {
    // KMK -->
    // Each GUI has its own tab bar
    when (eggikuLayout) {
        EggikuLayout.INK -> {
            // Text-only tabs on a thin line, flat along the bottom edge
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Column(
                    modifier = modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .windowInsetsPadding(windowInsets),
                ) {
                    EggikuHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 8.dp)
                            .selectableGroup(),
                        content = content,
                    )
                }
            }
            return
        }
        EggikuLayout.INK_GLASS, EggikuLayout.GALLERY -> {
            // A slim dark pill
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(windowInsets)
                    .padding(start = 28.dp, top = 4.dp, end = 28.dp, bottom = 10.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .glass(shape = CircleShape, tint = Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 10.dp)
                            .selectableGroup(),
                        content = content,
                    )
                }
            }
            return
        }
        EggikuLayout.AURORA -> if (eggikuTrailing != null) {
            // The tab capsule, with a round button split off beside it
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(windowInsets)
                    .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .glass(shape = CircleShape)
                            .padding(horizontal = 8.dp)
                            .selectableGroup(),
                        content = content,
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .glass(shape = CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        eggikuTrailing()
                    }
                }
            }
            return
        }
        else -> Unit
    }
    if (LocalGlassEnabled.current && LocalEggikuFlatTabBar.current) {
        // Flat glass bar along the bottom edge, reaching under the system navigation bar
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .glass(shape = RectangleShape, outlined = false)
                    .windowInsetsPadding(windowInsets)
                    .height(64.dp)
                    .padding(horizontal = 8.dp)
                    .selectableGroup(),
                content = content,
            )
        }
        return
    }
    if (LocalGlassEnabled.current) {
        // Floating glass capsule; the screen content shows through and around it
        Box(
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(windowInsets)
                .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 8.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .glass(shape = GlassDefaults.BarShape)
                        // Keeps the first and last tab's highlight clear of the rounded ends
                        .padding(horizontal = 8.dp)
                        .selectableGroup(),
                    content = content,
                )
            }
        }
        return
    }
    // KMK <--
    androidx.compose.material3.Surface(
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(windowInsets)
                .height(80.dp)
                .selectableGroup(),
            content = content,
        )
    }
}
