package eu.kanade.presentation.eggling

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.google.zxing.BarcodeFormat
import com.google.zxing.client.android.Intents
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.eggling.Eggling
import eu.kanade.tachiyomi.data.eggling.EgglingCodec
import eu.kanade.tachiyomi.data.eggling.EgglingEvents
import eu.kanade.tachiyomi.data.eggling.EgglingMood
import eu.kanade.tachiyomi.data.eggling.EgglingOutfit
import eu.kanade.tachiyomi.data.eggling.EgglingState
import eu.kanade.tachiyomi.data.eggling.EgglingTrait
import eu.kanade.tachiyomi.data.eggling.EgglingWidgetBridge
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.delay
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.components.material.LocalEggikuEffect
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.eggikuListCard
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

private fun EgglingMood.text(): StringResource = when (this) {
    EgglingMood.HAPPY -> KMR.strings.eggling_mood_happy
    EgglingMood.CONTENT -> KMR.strings.eggling_mood_content
    EgglingMood.HUNGRY -> KMR.strings.eggling_mood_hungry
    EgglingMood.GRUMPY -> KMR.strings.eggling_mood_grumpy
    EgglingMood.SLEEPING -> KMR.strings.eggling_mood_sleeping
    EgglingMood.CHEERING -> KMR.strings.eggling_mood_cheering
}

fun EgglingTrait.label(): StringResource = when (this) {
    EgglingTrait.SPOOKY -> KMR.strings.eggling_trait_spooky
    EgglingTrait.FLUFFY -> KMR.strings.eggling_trait_fluffy
    EgglingTrait.SPIKY -> KMR.strings.eggling_trait_spiky
    EgglingTrait.SLEEPY -> KMR.strings.eggling_trait_sleepy
    EgglingTrait.MAGIC -> KMR.strings.eggling_trait_magic
}

private fun EgglingOutfit.label(): StringResource = when (this) {
    EgglingOutfit.BOW -> KMR.strings.eggling_outfit_bow
    EgglingOutfit.SCARF -> KMR.strings.eggling_outfit_scarf
    EgglingOutfit.HEADPHONES -> KMR.strings.eggling_outfit_headphones
    EgglingOutfit.WIZARD_HAT -> KMR.strings.eggling_outfit_wizard_hat
    EgglingOutfit.CROWN -> KMR.strings.eggling_outfit_crown
}

/** "Mochi · Lv 4" (or just the name, before hatching) */
fun EgglingState.titleText(context: Context): String {
    val name = save.name.ifBlank { context.stringResource(KMR.strings.eggling_default_name) }
    return if (hatched) context.stringResource(KMR.strings.eggling_title_level, name, level) else name
}

fun EgglingState.moodText(context: Context): String = when {
    save.starved -> context.stringResource(KMR.strings.eggling_mood_starved)
    hatched -> context.stringResource(mood().text())
    else -> context.stringResource(KMR.strings.eggling_mood_egg, chaptersToHatch)
}

@Composable
private fun EgglingState.title(): String {
    val name = save.name.ifBlank { stringResource(KMR.strings.eggling_default_name) }
    return if (hatched) stringResource(KMR.strings.eggling_title_level, name, level) else name
}

@Composable
private fun EgglingState.moodLine(): String = when {
    save.starved -> stringResource(KMR.strings.eggling_mood_starved)
    hatched -> stringResource(mood().text())
    else -> stringResource(KMR.strings.eggling_mood_egg, chaptersToHatch)
}

/** Your Eggling on the More tab */
@Composable
fun EgglingCard(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val state by Eggling.state.collectAsState()
    LaunchedEffect(Unit) {
        Eggling.refresh()
        EgglingWidgetBridge.update()
    }
    val current = state ?: return
    val scheme = MaterialTheme.colorScheme
    val effect = LocalEggikuEffect.current
    val look = remember(current, scheme, effect) { current.look(scheme, effect) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .eggikuListCard(horizontal = 0.dp, vertical = 0.dp)
            .clickable { navigator?.push(EgglingScreen()) }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EgglingView(
            look = look,
            modifier = Modifier.size(84.dp),
            onPet = { Eggling.update { it.copy(pets = it.pets + 1) } },
            hopOnShow = true,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = current.title(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = current.moodLine(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
            LinearProgressIndicator(
                progress = { current.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .height(6.dp)
                    .clip(CircleShape),
            )
        }
    }
}

/** A quick "Nom!" from your Eggling in the corner of the reader when you finish a chapter */
@Composable
fun EgglingCameo(modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    val state by Eggling.state.collectAsState()
    LaunchedEffect(Unit) {
        if (Eggling.state.value == null) Eggling.refresh()
        EgglingEvents.ate.collect {
            if (Eggling.save().readerCameo) {
                visible = true
                delay(CAMEO_MS)
                visible = false
            }
        }
    }
    val current = state ?: return
    val scheme = MaterialTheme.colorScheme
    val effect = LocalEggikuEffect.current
    val look = remember(current, scheme, effect) {
        current.look(scheme, effect, withMood = if (current.hatched) EgglingMood.CHEERING else EgglingMood.CONTENT)
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = stringResource(if (current.hatched) KMR.strings.eggling_nom else KMR.strings.eggling_warmer),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(bottom = 64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            EgglingView(look = look, modifier = Modifier.size(96.dp))
        }
    }
}

private const val CAMEO_MS = 2_600L

/** Your Eggling up close: name, outfits, friends' Egglings visiting, sharing */
class EgglingScreen(private val importCode: String? = null) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val state by Eggling.state.collectAsState()
        var confirmStartOver by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            Eggling.refresh()
            importCode?.let { code -> addVisitor(context, code) }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.eggling_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            val current = state ?: return@Scaffold
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Hero(current)
                NameAndStats(current)
                Outfits(current)
                Visitors(current)
                Sharing(current)
                OutlinedButton(onClick = { confirmStartOver = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(KMR.strings.eggling_start_over))
                }
            }
        }

        if (confirmStartOver) {
            AlertDialog(
                onDismissRequest = { confirmStartOver = false },
                title = { Text(stringResource(KMR.strings.eggling_start_over)) },
                text = { Text(stringResource(KMR.strings.eggling_start_over_body)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmStartOver = false
                            Eggling.startOver()
                        },
                    ) { Text(stringResource(KMR.strings.eggling_start_over_confirm)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmStartOver = false }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }
    }
}

/** Adds a friend's Eggling from a code or link; false if it isn't one */
private fun addVisitor(context: Context, code: String): Boolean {
    val visitor = EgglingCodec.decode(code) ?: return false
    Eggling.update { save ->
        save.copy(visitors = (save.visitors.filterNot { it.name == visitor.name } + visitor).takeLast(MAX_VISITORS))
    }
    context.toast(context.stringResource(KMR.strings.eggling_visitor_added, visitor.name))
    return true
}

private const val MAX_VISITORS = 6

@Composable
private fun Hero(state: EgglingState) {
    val scheme = MaterialTheme.colorScheme
    val effect = LocalEggikuEffect.current
    val look = remember(state, scheme, effect) { state.look(scheme, effect) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalEggikuCorners.current.card + 8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EgglingView(
            look = look,
            modifier = Modifier.size(220.dp),
            onPet = { Eggling.update { it.copy(pets = it.pets + 1) } },
        )
        Text(
            text = state.title(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = state.moodLine(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        LinearProgressIndicator(
            progress = { state.progress },
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(8.dp)
                .clip(CircleShape),
        )
        Text(
            text = if (state.hatched) {
                stringResource(KMR.strings.eggling_next_level, state.chaptersToLevel)
            } else {
                stringResource(KMR.strings.eggling_pet_hint)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NameAndStats(state: EgglingState) {
    var name by remember { mutableStateOf(state.save.name) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { text ->
                name = text.take(24)
                Eggling.update { it.copy(name = name.trim()) }
            },
            label = { Text(stringResource(KMR.strings.eggling_name)) },
            placeholder = { Text(stringResource(KMR.strings.eggling_default_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(
                value = if (state.hatched) state.level.toString() else "-",
                label = stringResource(KMR.strings.eggling_level),
                modifier = Modifier.weight(1f),
            )
            Stat(
                value = state.chaptersEaten.toString(),
                label = stringResource(KMR.strings.eggling_eaten),
                modifier = Modifier.weight(1f),
            )
            Stat(
                value = state.save.pets.toString(),
                label = stringResource(KMR.strings.eggling_pets),
                modifier = Modifier.weight(1f),
            )
        }
        val form = listOfNotNull(state.primary, state.secondary).map { stringResource(it.label()) }
        Text(
            text = if (form.isEmpty()) {
                stringResource(KMR.strings.eggling_form_none)
            } else {
                stringResource(KMR.strings.eggling_form, form.joinToString(" + "))
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(LocalEggikuCorners.current.card))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Outfits(state: EgglingState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(KMR.strings.eggling_outfits),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutfitChip(
                    label = stringResource(KMR.strings.eggling_outfit_none),
                    selected = state.outfit == null,
                    locked = false,
                    onClick = { Eggling.update { it.copy(outfit = "") } },
                )
            }
            items(EgglingOutfit.entries) { outfit ->
                val locked = state.level < outfit.level
                OutfitChip(
                    label = if (locked) {
                        stringResource(KMR.strings.eggling_outfit_locked, outfit.level)
                    } else {
                        stringResource(outfit.label())
                    },
                    selected = state.outfit == outfit,
                    locked = locked,
                    onClick = { Eggling.update { it.copy(outfit = outfit.name) } },
                )
            }
        }
        SwitchLine(
            title = stringResource(KMR.strings.eggling_theme_outfits),
            checked = state.save.themeOutfits,
            onChange = { on -> Eggling.update { it.copy(themeOutfits = on) } },
        )
        SwitchLine(
            title = stringResource(KMR.strings.eggling_reader_cameo),
            checked = state.save.readerCameo,
            onChange = { on -> Eggling.update { it.copy(readerCameo = on) } },
        )
        SwitchLine(
            title = stringResource(KMR.strings.eggling_starve),
            subtitle = stringResource(KMR.strings.eggling_starve_summary),
            checked = state.save.starved,
            onChange = { on -> Eggling.setStarved(on) },
        )
    }
}

@Composable
private fun OutfitChip(label: String, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) scheme.primary else scheme.surfaceContainerLow)
            .clickable(enabled = !locked, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (locked) {
            Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                selected -> scheme.onPrimary
                locked -> scheme.onSurfaceVariant
                else -> scheme.onSurface
            },
        )
    }
}

@Composable
private fun SwitchLine(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalEggikuCorners.current.card))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Visitors(state: EgglingState) {
    if (state.save.visitors.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(KMR.strings.eggling_visitors),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.save.visitors, key = { it.name }) { visitor ->
                val look = remember(visitor, scheme) { visitor.look(scheme) }
                Column(
                    modifier = Modifier
                        .width(92.dp)
                        .clip(RoundedCornerShape(LocalEggikuCorners.current.card))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = { Eggling.update { save -> save.copy(visitors = save.visitors - visitor) } },
                        )
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EgglingView(look = look, modifier = Modifier.size(72.dp))
                    Text(
                        text = visitor.name,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(KMR.strings.eggling_level_short, visitor.level),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            text = stringResource(KMR.strings.eggling_visitors_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Sharing(state: EgglingState) {
    val context = LocalContext.current
    val fallback = stringResource(KMR.strings.eggling_default_name)
    val code = remember(state) { EgglingCodec.encode(state, fallback) }
    val qr = remember(state) {
        runCatching {
            BarcodeEncoder().encodeBitmap(EgglingCodec.link(state, fallback), BarcodeFormat.QR_CODE, 420, 420)
        }.getOrNull()
    }
    var showPaste by remember { mutableStateOf(false) }
    val prompt = stringResource(KMR.strings.eggling_scan_prompt)
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents ?: return@rememberLauncherForActivityResult
        if (!addVisitor(context, contents)) context.toast(KMR.strings.eggling_code_invalid)
    }
    val shareText = stringResource(KMR.strings.eggling_share_text, state.save.name.ifBlank { fallback }, code)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LocalEggikuCorners.current.card + 4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(KMR.strings.eggling_share_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (qr != null) {
                Image(
                    bitmap = qr.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .size(108.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .padding(6.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = {
                        context.getSystemService<ClipboardManager>()
                            ?.setPrimaryClip(ClipData.newPlainText("Eggling", code))
                        context.toast(KMR.strings.eggling_copied)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(KMR.strings.theme_studio_copy_code), maxLines = 1)
                }
                FilledTonalButton(
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(send, null))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(KMR.strings.theme_studio_send), maxLines = 1)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(KMR.strings.eggling_add_friend),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showPaste = true }) {
                Icon(Icons.Outlined.ContentPaste, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(KMR.strings.theme_studio_paste), maxLines = 1)
            }
            TextButton(
                onClick = {
                    scanner.launch(
                        ScanOptions().apply {
                            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            setOrientationLocked(false)
                            setPrompt(prompt)
                            addExtra(Intents.Scan.SCAN_TYPE, Intents.Scan.MIXED_SCAN)
                        },
                    )
                },
            ) {
                Icon(Icons.Outlined.QrCodeScanner, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(KMR.strings.theme_studio_scan), maxLines = 1)
            }
        }
    }

    if (showPaste) {
        var text by remember {
            val clip = context.getSystemService<ClipboardManager>()?.primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.text?.toString().orEmpty()
            mutableStateOf(if (EgglingCodec.decode(clip) != null) clip else "")
        }
        AlertDialog(
            onDismissRequest = { showPaste = false },
            title = { Text(stringResource(KMR.strings.eggling_add_friend)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("EGL1-…") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (addVisitor(context, text)) {
                            showPaste = false
                        } else {
                            context.toast(KMR.strings.eggling_code_invalid)
                        }
                    },
                ) { Text(stringResource(KMR.strings.theme_import_apply)) }
            },
            dismissButton = {
                TextButton(onClick = { showPaste = false }) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
    }
}
// KMK <--
