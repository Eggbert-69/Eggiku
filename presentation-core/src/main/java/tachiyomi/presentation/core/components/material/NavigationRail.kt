package tachiyomi.presentation.core.components.material

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp

/**
 * Center-aligned M3 Navigation rail
 *
 * @see [androidx.compose.material3.NavigationRail]
 */
@Composable
fun NavigationRail(
    modifier: Modifier = Modifier,
    // KMK -->
    containerColor: Color = NavigationBarDefaults.containerColor,
    // KMK <--
    contentColor: Color = contentColorFor(containerColor),
    header: @Composable (ColumnScope.() -> Unit)? = null,
    windowInsets: WindowInsets = NavigationRailDefaults.windowInsets,
    content: @Composable ColumnScope.() -> Unit,
) {
    // KMK -->
    // Flat tab bar chosen: a full-height glass strip along the edge instead of the capsule
    if (LocalGlassEnabled.current && LocalEggikuFlatTabBar.current) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Column(
                modifier = modifier
                    .fillMaxHeight()
                    .glass(shape = RectangleShape, outlined = false)
                    .windowInsetsPadding(windowInsets)
                    .width(88.dp)
                    .padding(vertical = 12.dp)
                    .selectableGroup(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, alignment = Alignment.CenterVertically),
            ) {
                if (header != null) {
                    header()
                    Spacer(Modifier.height(MaterialTheme.padding.small))
                }
                content()
            }
        }
        return
    }
    // Unfolded: the same floating glass capsule as the bottom bar, standing on its side
    if (LocalGlassEnabled.current) {
        Box(
            modifier = modifier
                .fillMaxHeight()
                .windowInsetsPadding(windowInsets)
                .padding(start = 12.dp, top = 12.dp, end = 4.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Column(
                    modifier = Modifier
                        .width(80.dp)
                        .glass(shape = GlassDefaults.BarShape)
                        .padding(vertical = 12.dp)
                        .selectableGroup(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, alignment = Alignment.CenterVertically),
                ) {
                    if (header != null) {
                        header()
                        Spacer(Modifier.height(MaterialTheme.padding.small))
                    }
                    content()
                }
            }
        }
        return
    }
    // KMK <--
    androidx.compose.material3.Surface(
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier,
        // KMK -->
        // Same flat colour as the bottom bar instead of a tinted slab
        tonalElevation = NavigationBarDefaults.Elevation,
        // KMK <--
    ) {
        Column(
            Modifier
                .fillMaxHeight()
                .windowInsetsPadding(windowInsets)
                .widthIn(min = 80.dp)
                .padding(vertical = MaterialTheme.padding.extraSmall)
                .selectableGroup(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(
                MaterialTheme.padding.extraSmall,
                alignment = Alignment.CenterVertically,
            ),
        ) {
            if (header != null) {
                header()
                Spacer(Modifier.height(MaterialTheme.padding.small))
            }
            content()
        }
    }
}
