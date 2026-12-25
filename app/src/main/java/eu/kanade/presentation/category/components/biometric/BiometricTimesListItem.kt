package eu.kanade.presentation.category.components.biometric

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.category.biometric.TimeRangeItem
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.glassLite
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun BiometricTimesListItem(
    modifier: Modifier,
    timeRange: TimeRangeItem,
    onDelete: () -> Unit,
) {
    // KMK -->
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .glassLite(RoundedCornerShape(26.dp))
            .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(timeRange.formattedString, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                hoursAndMinutes(timeRange.timeRange.minutes().sumOf { it.last - it.first }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = stringResource(MR.strings.action_delete), tint = MaterialTheme.colorScheme.error)
        }
    }
    // KMK <--
}
