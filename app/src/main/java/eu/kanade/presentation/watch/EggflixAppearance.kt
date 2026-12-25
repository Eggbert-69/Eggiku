package eu.kanade.presentation.watch

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.data.watch.EggikuWatchPreferences
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.presentation.core.util.collectAsState as collectPrefAsState

// KMK -->
internal fun cinemaPreferences() = Injekt.get<EggikuWatchPreferences>()

private enum class Cinema(val id: String, val night: Long, val day: Long, val accent: Long, val deep: Long, val glow: Boolean = false) {
    Crimson("crimson", 0xFF090103, 0xFFFFF6F4, 0xFFFF4656, 0xFFB80020, true),
    Afterglow("afterglow", 0xFF100E29, 0xFFFFF3E8, 0xFFFF96AF, 0xFF9C1559, true),
    Premiere("premiere", 0xFF0A0806, 0xFFFFF8EB, 0xFFFFD98A, 0xFF8D5200),
    Glacier("glacier", 0xFF041B23, 0xFFE9FBFC, 0xFF60E0DD, 0xFF006D70),
    Bloom("bloom", 0xFF24101D, 0xFFFFF1F5, 0xFFFF9EB9, 0xFFA72B5B),
    Volt("volt", 0xFF0C1207, 0xFFF5FCEB, 0xFFC4FC4C, 0xFF486600),
    Orbit("orbit", 0xFF160F2E, 0xFFF6F1FF, 0xFFBC9CFF, 0xFF6435B6),
    ;

    val title
        get() = when (this) {
            Crimson -> KMR.strings.fx_crimson
            Afterglow -> KMR.strings.fx_afterglow
            Premiere -> KMR.strings.fx_premiere
            Glacier -> KMR.strings.fx_glacier
            Bloom -> KMR.strings.fx_bloom
            Volt -> KMR.strings.fx_volt
            Orbit -> KMR.strings.fx_orbit
        }
}

internal class CinemaPalette(private val styleId: String, light: Boolean, val strength: Float) {
    private val style = Cinema.entries.firstOrNull { it.id == styleId } ?: Cinema.Premiere
    val background = Color(if (light) style.day else style.night)
    val accent = Color(if (light) style.deep else style.accent)
    val onAccent = if (light) Color.White else Color(0xFF100916)
    val gradientStart = if (style == Cinema.Afterglow && !light) Color(0xFFFFCC77) else accent
    val text = if (light) Color(0xFF201827) else Color(0xFFFFF9F6)
    val muted = androidx.compose.ui.graphics.lerp(background, text, 0.75f)
    val surface = androidx.compose.ui.graphics.lerp(background, accent, 0.065f)
    val raised = androidx.compose.ui.graphics.lerp(background, accent, 0.13f)
    val oculus = if (light) Color(0xFF4233A2) else Color(0xFFC9D1FF)
    val corner = when (style) {
        Cinema.Volt -> 4.dp
        Cinema.Glacier -> 22.dp
        Cinema.Bloom, Cinema.Orbit -> 18.dp
        else -> 12.dp
    }
    val headline = TextStyle(
        fontSize = 34.sp,
        lineHeight = 36.sp,
        fontFamily = if (style == Cinema.Bloom) FontFamily.Serif else EggflixFont,
        fontStyle = if (style == Cinema.Afterglow || style == Cinema.Volt) FontStyle.Italic else FontStyle.Normal,
        letterSpacing = when (style) {
            Cinema.Crimson -> 1.5.sp
            Cinema.Volt, Cinema.Afterglow -> (-1).sp
            else -> 0.sp
        },
        shadow = if (strength > 0f) Shadow(accent.copy(alpha = strength), blurRadius = 26f) else null,
    )
    val scheme = (if (light) lightColorScheme() else darkColorScheme()).copy(
        primary = accent, onPrimary = onAccent, primaryContainer = raised, onPrimaryContainer = accent,
        secondary = gradientStart, onSecondary = onAccent, secondaryContainer = raised, onSecondaryContainer = text,
        background = background, onBackground = text, surface = background, onSurface = text,
        surfaceVariant = surface, onSurfaceVariant = muted, surfaceContainerLowest = background,
        surfaceContainerLow = surface, surfaceContainer = surface, surfaceContainerHigh = raised,
        surfaceContainerHighest = raised, outline = muted, outlineVariant = muted.copy(alpha = 0.35f),
    )
}

internal val LocalPretendPlus = compositionLocalOf { false }
private val LocalCinema = staticCompositionLocalOf { CinemaPalette("premiere", false, 0f) }
internal val EggflixColors: CinemaPalette
    @Composable get() = LocalCinema.current

@Composable
fun EggflixTheme(content: @Composable () -> Unit) {
    val prefs = remember { cinemaPreferences() }
    val id by prefs.cinemaStyle().collectPrefAsState()
    val style = Cinema.entries.firstOrNull { it.id == id } ?: Cinema.Premiere
    val colors = key(style) {
        val light by prefs.cinemaLight(style.id).collectPrefAsState()
        val glow by prefs.cinemaGlow(style.id).collectPrefAsState()
        remember(light, glow) {
            CinemaPalette(style.id, light, if (style.glow) glow.coerceIn(0, 100) / 100f else 0f)
        }
    }
    val plus by prefs.pretendPlus().collectPrefAsState()
    CompositionLocalProvider(LocalCinema provides colors, LocalPretendPlus provides plus) {
        MaterialTheme(colorScheme = colors.scheme) {
            // Plain text follows EggFlix's light or dark look, not Eggiku's
            CompositionLocalProvider(LocalContentColor provides colors.text, content = content)
        }
    }
}

@Composable
internal fun Modifier.cinemaHalo(enabled: Boolean): Modifier {
    val colors = EggflixColors
    if (!enabled || colors.strength == 0f) return this
    val tint = colors.accent.copy(alpha = colors.strength)
    return shadow(18.dp, CircleShape, clip = false, ambientColor = tint, spotColor = tint)
}

@Composable
internal fun CinemaSettings(prefs: EggikuWatchPreferences) {
    val id by prefs.cinemaStyle().collectPrefAsState()
    val plus = LocalPretendPlus.current
    var offer by remember { mutableStateOf(false) }
    Text(stringResource(KMR.strings.fx_appearance), style = MaterialTheme.typography.titleMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Cinema.entries.forEach { style ->
            FilterChip(
                selected = style.id == id,
                onClick = { prefs.cinemaStyle().set(style.id) },
                leadingIcon = {
                    Box(
                        Modifier.size(18.dp)
                            .background(Brush.linearGradient(listOf(Color(style.accent), Color(style.deep))), CircleShape)
                            .border(1.dp, EggflixColors.text.copy(alpha = 0.25f), CircleShape),
                    )
                },
                label = { Text(stringResource(style.title)) },
            )
        }
    }
    key(id) {
        val light by prefs.cinemaLight(id).collectPrefAsState()
        SwitchRow(stringResource(KMR.strings.fx_light), light) { prefs.cinemaLight(id).set(it) }
        if (Cinema.entries.any { it.id == id && it.glow }) {
            var level by remember { mutableFloatStateOf(prefs.cinemaGlow(id).get().toFloat()) }
            Text(stringResource(KMR.strings.fx_glow) + "  " + level.toInt() + "%")
            Slider(
                value = level,
                onValueChange = { level = it },
                valueRange = 0f..100f,
                onValueChangeFinished = { prefs.cinemaGlow(id).set(level.toInt()) },
            )
        }
    }
    Column(
        Modifier.fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(EggflixColors.raised, EggflixColors.surface)),
                RoundedCornerShape(20.dp),
            )
            .border(1.dp, EggflixColors.accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(KMR.strings.fx_plus), color = EggflixColors.accent, style = MaterialTheme.typography.titleLarge)
        Text(stringResource(if (plus) KMR.strings.fx_enabled else KMR.strings.fx_offer))
        if (!plus) Text(stringResource(KMR.strings.fx_details), style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = { if (plus) prefs.pretendPlus().set(false) else offer = true },
            modifier = Modifier.fillMaxWidth().cinemaHalo(!plus),
        ) {
            Text(stringResource(if (plus) KMR.strings.fx_leave else KMR.strings.fx_join))
        }
    }
    if (offer) EggflixPlusOffer(onDismiss = { offer = false }, onAccepted = { offer = false })
}

@Composable
internal fun EggflixPlusOffer(onDismiss: () -> Unit, onAccepted: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(KMR.strings.fx_plus)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(KMR.strings.fx_offer), color = EggflixColors.accent)
                Text(stringResource(KMR.strings.fx_details))
                Text(stringResource(KMR.strings.fx_total), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                cinemaPreferences().pretendPlus().set(true)
                onAccepted()
            }) { Text(stringResource(KMR.strings.fx_accept)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(KMR.strings.fx_cancel)) } },
    )
}
// KMK <--
