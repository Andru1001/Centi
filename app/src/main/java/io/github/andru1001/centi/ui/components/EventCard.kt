@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.ui.theme.TypeCongreso
import io.github.andru1001.centi.ui.theme.TypeExamen
import io.github.andru1001.centi.ui.theme.TypeOtro
import io.github.andru1001.centi.ui.theme.TypeTarea
import io.github.andru1001.centi.util.DateFormats

fun EventType.color(): Color = when (this) {
    EventType.TAREA -> TypeTarea
    EventType.EXAMEN -> TypeExamen
    EventType.CONGRESO -> TypeCongreso
    EventType.OTRO -> TypeOtro
}

@Composable
fun EventCard(
    event: Event,
    onClick: () -> Unit,
    onToggleCompleted: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = event.completed, onCheckedChange = onToggleCompleted)
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (event.completed) TextDecoration.LineThrough else null,
                )
                val details = listOf(event.subject, DateFormats.time(event.dueMinuteOfDay))
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(text = details, style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.End) {
                SuggestionChip(
                    onClick = onClick,
                    label = { Text(stringResource(event.type.labelRes)) },
                )
            }
        }
    }
}
