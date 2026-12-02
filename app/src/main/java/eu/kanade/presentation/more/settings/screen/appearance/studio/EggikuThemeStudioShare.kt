package eu.kanade.presentation.more.settings.screen.appearance.studio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.client.android.Intents
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import eu.kanade.presentation.theme.EggikuCustomTheme
import eu.kanade.presentation.theme.EggikuThemeCodec
import eu.kanade.presentation.theme.EggikuThemeIcon
import eu.kanade.presentation.theme.EggikuThemePacks
import eu.kanade.presentation.theme.eggikuCustomScheme
import eu.kanade.tachiyomi.data.avatar.EggikuAvatars
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.system.toast
import exh.log.xLogE
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/** Your saved themes, naming, sharing (code and QR), importing and theme packs */
@Composable
internal fun EggikuShareSection(
    state: EggikuThemeStudioScreenModel.State,
    screenModel: EggikuThemeStudioScreenModel,
    defaultName: String,
    onRestart: () -> Unit,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val cardShape = RoundedCornerShape(LocalEggikuCorners.current.card + 4.dp)
    var showPaste by remember { mutableStateOf(false) }
    val draft = state.draft.let { it.copy(name = it.name.ifBlank { defaultName }) }
    val code = remember(draft) { EggikuThemeCodec.encode(draft) }
    val scheme = remember(draft, isDark) { eggikuCustomScheme(draft, isDark) }

    val scanPrompt = stringResource(KMR.strings.theme_studio_scan_prompt)
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents ?: return@rememberLauncherForActivityResult
        if (!screenModel.import(contents)) context.toast(KMR.strings.theme_import_invalid)
    }
    val scanOptions = remember(scanPrompt) {
        ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setOrientationLocked(false)
            setPrompt(scanPrompt)
            addExtra(Intents.Scan.SCAN_TYPE, Intents.Scan.MIXED_SCAN)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_my_themes),
                trailing = stringResource(KMR.strings.theme_studio_my_themes_hint),
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.saved, key = { it.id }) { theme ->
                    SavedThemeTile(
                        theme = theme,
                        inUse = theme.id == state.activeId,
                        isDark = isDark,
                        onUse = {
                            screenModel.use(theme)
                            onRestart()
                        },
                        onEdit = { screenModel.edit(theme) },
                        onDuplicate = { screenModel.duplicate(theme) },
                        onDelete = { screenModel.delete(theme) },
                    )
                }
                item(key = "new") {
                    NewThemeTile(onClick = screenModel::newTheme)
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_this_theme),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = state.draft.name,
                        onValueChange = screenModel::setName,
                        label = { Text(stringResource(KMR.strings.theme_studio_name)) },
                        placeholder = { Text(defaultName) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            screenModel.saveAndUse(defaultName)
                            onRestart()
                        },
                    ) {
                        Text(stringResource(KMR.strings.theme_studio_save_short))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EggikuThemeIcon.entries.forEach { icon ->
                        val on = icon == state.draft.iconType
                        val colors = MaterialTheme.colorScheme
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (on) colors.primary else colors.surfaceContainerHigh)
                                .clickable { screenModel.setIcon(icon.name) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon.vector(),
                                contentDescription = null,
                                tint = if (on) colors.onPrimary else colors.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_share),
                trailing = stringResource(KMR.strings.theme_studio_camera_tip),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val qr = remember(draft) { qrBitmap(EggikuThemeCodec.link(draft)) }
                    if (qr != null) {
                        Image(
                            bitmap = qr.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(112.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .padding(6.dp),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = code,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FilledTonalButton(
                            onClick = {
                                context.getSystemService<ClipboardManager>()
                                    ?.setPrimaryClip(ClipData.newPlainText("Eggiku theme", code))
                                context.toast(KMR.strings.theme_studio_copied)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(KMR.strings.theme_studio_copy_code), maxLines = 1)
                        }
                        val shareText = stringResource(KMR.strings.theme_studio_share_text, draft.name, code)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(KMR.strings.theme_import),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showPaste = true }) {
                        Icon(Icons.Outlined.ContentPaste, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(KMR.strings.theme_studio_paste), maxLines = 1)
                    }
                    TextButton(onClick = { scanLauncher.launch(scanOptions) }) {
                        Icon(Icons.Outlined.QrCodeScanner, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(KMR.strings.theme_studio_scan), maxLines = 1)
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StudioLabel(
                text = stringResource(KMR.strings.theme_studio_pack),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = remember(scheme) { EggikuCustomThemePack.iconBitmap(scheme) }
                    Image(
                        bitmap = icon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                    AvatarBackdropPreview(scheme)
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(KMR.strings.theme_studio_pack_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(KMR.strings.theme_studio_pack_summary),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = {
                        screenModel.saveAndUse(defaultName)
                        val iconAsked = EggikuCustomThemePack.make(context, screenModel.state.value.draft)
                        val message = if (iconAsked) {
                            KMR.strings.theme_studio_pack_done
                        } else {
                            KMR.strings.theme_studio_pack_no_icon
                        }
                        context.toast(message)
                        onRestart()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(KMR.strings.theme_studio_pack_make))
                }
            }
        }
    }

    if (showPaste) {
        PasteCodeDialog(
            onDismiss = { showPaste = false },
            onImport = { text ->
                if (screenModel.import(text)) {
                    showPaste = false
                } else {
                    context.toast(KMR.strings.theme_import_invalid)
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SavedThemeTile(
    theme: EggikuCustomTheme,
    inUse: Boolean,
    isDark: Boolean,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = remember(theme, isDark) { eggikuCustomScheme(theme, isDark) }
    val shape = RoundedCornerShape(LocalEggikuCorners.current.card)
    var menu by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.width(96.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .clip(shape)
                    .background(scheme.background)
                    .border(
                        width = if (inUse) 2.dp else 1.dp,
                        color = if (inUse) scheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = shape,
                    )
                    .combinedClickable(onClick = onUse, onLongClick = { menu = true })
                    .padding(8.dp),
            ) {
                Icon(
                    imageVector = theme.iconType.vector(),
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                if (inUse) {
                    Text(
                        text = stringResource(KMR.strings.theme_studio_in_use),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onPrimary,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(scheme.primary)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
                Column(
                    modifier = Modifier.align(Alignment.BottomStart),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        Modifier
                            .width(26.dp)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(scheme.primary),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(scheme.surfaceContainerLow),
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(scheme.surfaceContainerLow),
                        ) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .offset(x = 2.dp, y = (-2).dp)
                                    .width(18.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(scheme.tertiary),
                            )
                        }
                    }
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(KMR.strings.theme_studio_edit)) },
                    onClick = {
                        menu = false
                        onEdit()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(KMR.strings.theme_studio_duplicate)) },
                    onClick = {
                        menu = false
                        onDuplicate()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(MR.strings.action_delete)) },
                    onClick = {
                        menu = false
                        onDelete()
                    },
                )
            }
        }
        Text(
            text = theme.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NewThemeTile(onClick: () -> Unit) {
    val shape = RoundedCornerShape(LocalEggikuCorners.current.card)
    Column(
        modifier = Modifier.width(96.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(shape)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, shape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Add, null)
        }
        Text(
            text = stringResource(KMR.strings.theme_studio_new),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AvatarBackdropPreview(scheme: ColorScheme) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(scheme.primary),
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(scheme.onPrimary.copy(alpha = 0.85f)),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 12.dp)
                .width(38.dp)
                .height(34.dp)
                .clip(CircleShape)
                .background(scheme.onPrimary.copy(alpha = 0.85f)),
        )
    }
}

@Composable
private fun PasteCodeDialog(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    val context = LocalContext.current
    var text by remember {
        val clip = context.getSystemService<ClipboardManager>()?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.text?.toString().orEmpty()
        mutableStateOf(if (EggikuThemeCodec.decode(clip) != null) clip else "")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(KMR.strings.theme_import)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("EGK1-…") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onImport(text) }) {
                Text(stringResource(KMR.strings.theme_import_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}

private fun qrBitmap(text: String): Bitmap? = runCatching {
    BarcodeEncoder().encodeBitmap(text, BarcodeFormat.QR_CODE, 480, 480)
}.getOrNull()

/** A custom theme's pack: a home screen icon in its colors, the avatar backdrop and the reader's background */
object EggikuCustomThemePack {

    /** @return false when the launcher can't add home screen icons (the rest is still applied) */
    fun make(context: Context, theme: EggikuCustomTheme): Boolean {
        val scheme = eggikuCustomScheme(theme, isDark = true)
        try {
            val avatar = EggikuAvatars.mine()
            val pattern = avatar.bgPattern?.takeUnless { it.startsWith("theme-") } ?: "solid"
            EggikuAvatars.save(
                avatar.copy(bgColor = "#%06X".format(scheme.primary.toArgb() and 0xFFFFFF), bgPattern = pattern),
            )
            Injekt.get<ReaderPreferences>().readerTheme().set(EggikuThemePacks.READER_THEME_BACKGROUND)
        } catch (e: Exception) {
            xLogE("Eggiku: couldn't apply the custom theme pack", e)
        }
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val info = ShortcutInfoCompat.Builder(context, "eggiku-theme-" + theme.id)
            .setShortLabel(theme.name.ifBlank { "Eggiku" })
            .setIcon(IconCompat.createWithAdaptiveBitmap(iconBitmap(scheme)))
            .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN))
            .build()
        return runCatching { ShortcutManagerCompat.requestPinShortcut(context, info, null) }.getOrDefault(false)
    }

    /** The egg on a gradient, sized for an adaptive icon (the egg stays inside the safe zone) */
    fun iconBitmap(scheme: ColorScheme): Bitmap {
        val size = 432f
        val bitmap = createBitmap(size.toInt(), size.toInt())
        val canvas = android.graphics.Canvas(bitmap)
        val background = scheme.background
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f,
            0f,
            size,
            size,
            lerp(background, scheme.primary, 0.30f).toArgb(),
            background.toArgb(),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, size, size, paint)
        paint.shader = null
        paint.color = scheme.primary.toArgb()
        canvas.drawOval(RectF(size / 2 - 88f, size / 2 - 112f, size / 2 + 88f, size / 2 + 116f), paint)
        paint.color = scheme.tertiary.toArgb()
        canvas.drawCircle(size / 2, size / 2 + 28f, 38f, paint)
        return bitmap
    }
}
// KMK <--
