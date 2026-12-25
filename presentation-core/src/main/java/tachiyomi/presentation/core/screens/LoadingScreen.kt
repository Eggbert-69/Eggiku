package tachiyomi.presentation.core.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.EggikuEggSpinner
import tachiyomi.presentation.core.components.material.EggikuScreenBackdrop

@Composable
fun LoadingScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // KMK -->
        EggikuScreenBackdrop()
        EggikuEggSpinner(size = 64.dp)
        // KMK <--
    }
}
