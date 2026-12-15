@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.edit

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Una sugerencia tocable; [selected] indica que ya coincide con el valor actual del formulario. */
class ChipItem(val label: String, val selected: Boolean, val onClick: () -> Unit)

/** Fila desplazable con hasta unas pocas sugerencias. Nada se aplica sin tocar. */
@Composable
fun SuggestionChipsRow(chips: List<ChipItem>, modifier: Modifier = Modifier) {
    if (chips.isEmpty()) return
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chips.forEach { chip ->
            SuggestionChip(
                onClick = chip.onClick,
                label = { Text(chip.label, maxLines = 1) },
                icon = if (chip.selected) {
                    { Icon(Icons.Default.Check, contentDescription = null) }
                } else {
                    null
                },
            )
        }
    }
}
