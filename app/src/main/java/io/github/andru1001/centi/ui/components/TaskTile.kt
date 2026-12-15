@file:OptIn(ExperimentalFoundationApi::class)

package io.github.andru1001.centi.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.ui.theme.TypeCongreso
import io.github.andru1001.centi.ui.theme.TypeExamen
import io.github.andru1001.centi.ui.theme.TypeOtro
import io.github.andru1001.centi.ui.theme.TypeTarea
import io.github.andru1001.centi.util.DateFormats
import io.github.andru1001.centi.util.ValueFormats
import java.time.LocalDate

fun EventType.color(): Color = when (this) {
    EventType.TAREA -> TypeTarea
    EventType.EXAMEN -> TypeExamen
    EventType.CONGRESO -> TypeCongreso
    EventType.OTRO -> TypeOtro
}

/** Tarjeta compacta: formato cuadrícula (pestaña Todas) o fila (Calendario). */
@Composable
fun TaskTile(
    event: Event,
    today: LocalDate,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    asRow: Boolean = false,
) {
    val overdue = event.dueDate.isBefore(today)
    val relativeColor = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(
                Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(event.type.color()),
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = if (asRow) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (asRow) {
                    val details = listOf(event.subject, DateFormats.time(event.dueMinuteOfDay))
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Text(text = details, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        text = "${DateFormats.shortDate(event.dueDate)} · ${DateFormats.time(event.dueMinuteOfDay)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                ValueFormats.label(event)?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Text(
                    text = DateFormats.relativeDue(event.dueDate, today),
                    style = MaterialTheme.typography.labelMedium,
                    color = relativeColor,
                )
            }
        }
    }
}
