package eu.kanade.presentation.eggling

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.data.eggling.Eggling
import eu.kanade.tachiyomi.data.eggling.EgglingForm
import eu.kanade.tachiyomi.data.eggling.EgglingSave
import eu.kanade.tachiyomi.data.eggling.EgglingSpecies
import eu.kanade.tachiyomi.data.eggling.EgglingStage
import eu.kanade.tachiyomi.data.eggling.EgglingState
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.LocalEggikuCorners
import tachiyomi.presentation.core.i18n.stringResource

// KMK -->

fun EgglingSpecies.label(): StringResource = when (this) {
    EgglingSpecies.CHICK -> KMR.strings.eggling_species_chick
    EgglingSpecies.OWLET -> KMR.strings.eggling_species_owlet
    EgglingSpecies.ALIEN -> KMR.strings.eggling_species_alien
    EgglingSpecies.TURTLE -> KMR.strings.eggling_species_turtle
    EgglingSpecies.LADYBUG -> KMR.strings.eggling_species_ladybug
    EgglingSpecies.DRAGON -> KMR.strings.eggling_species_dragon
}

fun EgglingForm.label(): StringResource = when (this) {
    EgglingForm.HORROR -> KMR.strings.eggling_form_horror
    EgglingForm.MYSTERY -> KMR.strings.eggling_form_mystery
    EgglingForm.PSYCHOLOGICAL -> KMR.strings.eggling_form_psychological
    EgglingForm.SCIFI -> KMR.strings.eggling_form_scifi
    EgglingForm.SPORTS -> KMR.strings.eggling_form_sports
    EgglingForm.HISTORICAL -> KMR.strings.eggling_form_historical
    EgglingForm.SUPERNATURAL -> KMR.strings.eggling_form_supernatural
    EgglingForm.SLICE_OF_LIFE -> KMR.strings.eggling_form_slice_of_life
    EgglingForm.ROMANCE -> KMR.strings.eggling_form_romance
    EgglingForm.COMEDY -> KMR.strings.eggling_form_comedy
    EgglingForm.FANTASY -> KMR.strings.eggling_form_fantasy
    EgglingForm.MARTIAL_ARTS -> KMR.strings.eggling_form_martial_arts
    EgglingForm.BACK_AFTER_BREAK -> KMR.strings.eggling_form_back_after_break
    EgglingForm.BINGE_READER -> KMR.strings.eggling_form_binge_reader
    EgglingForm.SERIES_HOPPER -> KMR.strings.eggling_form_series_hopper
    EgglingForm.RE_READER -> KMR.strings.eggling_form_re_reader
    EgglingForm.STREAK_KEEPER -> KMR.strings.eggling_form_streak_keeper
    EgglingForm.NIGHT_READER -> KMR.strings.eggling_form_night_reader
    EgglingForm.EARLY_BIRD -> KMR.strings.eggling_form_early_bird
    EgglingForm.WEEKEND_READER -> KMR.strings.eggling_form_weekend_reader
    EgglingForm.SLOW_READER -> KMR.strings.eggling_form_slow_reader
    EgglingForm.CLIFFHANGER -> KMR.strings.eggling_form_cliffhanger
    EgglingForm.COMPLETIONIST -> KMR.strings.eggling_form_completionist
    EgglingForm.HOARDER -> KMR.strings.eggling_form_hoarder
}

/** How to get a reading-habit form. Genre forms share one line */
private fun EgglingForm.howTo(): StringResource = when (this) {
    EgglingForm.BACK_AFTER_BREAK -> KMR.strings.eggling_how_back_after_break
    EgglingForm.BINGE_READER -> KMR.strings.eggling_how_binge_reader
    EgglingForm.SERIES_HOPPER -> KMR.strings.eggling_how_series_hopper
    EgglingForm.RE_READER -> KMR.strings.eggling_how_re_reader
    EgglingForm.STREAK_KEEPER -> KMR.strings.eggling_how_streak_keeper
    EgglingForm.NIGHT_READER -> KMR.strings.eggling_how_night_reader
    EgglingForm.EARLY_BIRD -> KMR.strings.eggling_how_early_bird
    EgglingForm.WEEKEND_READER -> KMR.strings.eggling_how_weekend_reader
    EgglingForm.SLOW_READER -> KMR.strings.eggling_how_slow_reader
    EgglingForm.CLIFFHANGER -> KMR.strings.eggling_how_cliffhanger
    EgglingForm.COMPLETIONIST -> KMR.strings.eggling_how_completionist
    EgglingForm.HOARDER -> KMR.strings.eggling_how_hoarder
    else -> KMR.strings.eggling_how_genre
}

/** Every form: collected ones to wear, the rest as shadows that say how to get them when tapped */
@Composable
internal fun EgglingFormPicker(state: EgglingState) {
    var asked by remember { mutableStateOf<EgglingForm?>(null) }
    val collected = state.save.forms
    val forms = remember(collected) { EgglingForm.entries.sortedBy { it.name !in collected } }
    val picked = state.save.form
    val wear = { form: String ->
        asked = null
        Eggling.update { it.copy(form = form) }
        Unit
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(
                KMR.strings.eggling_forms,
                forms.count { it.name in collected },
                forms.size,
            ),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "auto") {
                FormTile(
                    art = state.autoForm?.art() ?: state.species.art(EgglingStage.ADULT),
                    label = stringResource(KMR.strings.eggling_form_auto),
                    selected = picked != EgglingSave.PLAIN && picked !in collected,
                    locked = false,
                    onClick = { wear("") },
                )
            }
            item(key = "plain") {
                FormTile(
                    art = state.species.art(EgglingStage.ADULT),
                    label = stringResource(state.species.label()),
                    selected = picked == EgglingSave.PLAIN,
                    locked = false,
                    onClick = { wear(EgglingSave.PLAIN) },
                )
            }
            items(forms, key = { it.name }) { form ->
                val locked = form.name !in collected
                FormTile(
                    art = form.art(),
                    label = stringResource(form.label()),
                    selected = !locked && picked == form.name,
                    locked = locked,
                    onClick = { if (locked) asked = form else wear(form.name) },
                )
            }
        }
        val form = asked
        Text(
            text = when {
                form != null && form.fromGenre ->
                    stringResource(KMR.strings.eggling_how_genre, stringResource(form.label()))
                form != null -> stringResource(form.howTo())
                !state.grown -> stringResource(KMR.strings.eggling_forms_young, EgglingStage.ADULT_LEVEL)
                else -> stringResource(KMR.strings.eggling_forms_hint)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FormTile(art: Int, label: String, selected: Boolean, locked: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(LocalEggikuCorners.current.card)
    Column(
        modifier = Modifier
            .width(92.dp)
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .border(2.dp, if (selected) scheme.primary else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            AsyncImage(
                model = art,
                contentDescription = null,
                modifier = Modifier.size(76.dp),
                colorFilter = if (locked) ColorFilter.tint(scheme.onSurfaceVariant.copy(alpha = 0.3f)) else null,
            )
            if (locked) {
                Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(18.dp), tint = scheme.onSurface)
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (locked) scheme.onSurfaceVariant else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
// KMK <--
