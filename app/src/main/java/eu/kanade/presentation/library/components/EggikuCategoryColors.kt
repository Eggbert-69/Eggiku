package eu.kanade.presentation.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.visualName
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.AlertDialog
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/**
 * Eggiku: colours you picked for your categories, saved as one preference ("id=#RRGGBB;…") so
 * they go into backups. Categories without one get an automatic colour.
 */
object EggikuCategoryColors {

    /** Swatches that read well on both dark and light themes */
    val swatches = listOf(
        0xFFF2C38E, 0xFFC27A4A, 0xFF73391D, 0xFFE57373,
        0xFFD8453B, 0xFFF48FB1, 0xFFCE93D8, 0xFF9C7BFF,
        0xFF7FA8E8, 0xFF2FB5C9, 0xFF4DB6AC, 0xFF6DBE5A,
        0xFFAED581, 0xFFFFD54F, 0xFFFFB74D, 0xFFB0BEC5,
    ).map { Color(it) }

    private val store: PreferenceStore by lazy { Injekt.get() }
    private fun pref() = store.getString("eggiku_category_colors", "")

    private val colors by lazy { mutableStateMapOf<Long, Color>().apply { putAll(saved()) } }

    private fun saved(): Map<Long, Color> = buildMap {
        pref().get().split(';').forEach { entry ->
            val id = entry.substringBefore('=').toLongOrNull() ?: return@forEach
            parse(entry.substringAfter('=', ""))?.let { put(id, it) }
        }
    }

    /** After a restore changed the saved colors */
    fun reload() {
        val fresh = saved()
        colors.keys.toList().filterNot { it in fresh }.forEach { colors.remove(it) }
        colors.putAll(fresh)
    }

    fun colorOf(categoryId: Long): Color? = colors[categoryId]

    fun set(categoryId: Long, color: Color?) {
        if (color == null) colors.remove(categoryId) else colors[categoryId] = color
        pref().set(colors.entries.joinToString(";") { "${it.key}=${hex(it.value)}" })
    }

    fun hex(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)

    fun parse(text: String): Color? {
        val clean = text.trim().removePrefix("#")
        if (clean.length != 6) return null
        val value = clean.toLongOrNull(16) ?: return null
        return Color(0xFF000000 or value)
    }
}

/** Pick a category's colour: 16 swatches, a hex code of your own, or back to automatic */
@Composable
fun EggikuCategoryColorDialog(category: Category, onDismiss: () -> Unit) {
    var picked by remember { mutableStateOf(EggikuCategoryColors.colorOf(category.id)) }
    var hexText by remember { mutableStateOf(picked?.let(EggikuCategoryColors::hex).orEmpty()) }
    val hexColor = EggikuCategoryColors.parse(hexText)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(KMR.strings.category_color_title, category.visualName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EggikuCategoryColors.swatches.chunked(4).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        row.forEach { color ->
                            val selected = picked == color
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .then(
                                        if (selected) {
                                            Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable {
                                        picked = color
                                        hexText = EggikuCategoryColors.hex(color)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.Black)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { text ->
                            hexText = text.take(7)
                            EggikuCategoryColors.parse(hexText)?.let { picked = it }
                        },
                        label = { Text(stringResource(KMR.strings.category_color_custom)) },
                        placeholder = { Text("#73391D") },
                        singleLine = true,
                        isError = hexText.isNotEmpty() && hexColor == null,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(hexColor ?: MaterialTheme.colorScheme.surfaceContainerHighest),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    EggikuCategoryColors.set(category.id, picked)
                    onDismiss()
                },
            ) { Text(stringResource(MR.strings.action_save)) }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        EggikuCategoryColors.set(category.id, null)
                        onDismiss()
                    },
                ) { Text(stringResource(KMR.strings.category_color_auto)) }
                TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
            }
        },
    )
}
// KMK <--
