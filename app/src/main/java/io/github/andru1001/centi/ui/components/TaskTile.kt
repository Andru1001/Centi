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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.academic.GradeMath
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.SubtaskCount
import io.github.andru1001.centi.util.DateFormats
import io.github.andru1001.centi.util.valueLabel
import java.time.LocalDate

/** Tarjeta compacta: formato cuadrícula (pestaña Todas) o fila (Calendario). */
@Composable
fun TaskTile(
    event: Event,
    course: Course?,
    today: LocalDate,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    asRow: Boolean = false,
    steps: SubtaskCount? = null,
) {
    val accent = accentFor(event, course)
    val done = event.isDone
    val overdue = !done && event.dueDate.isBefore(today)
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
                    .background(accent),
            )
            Column(
                Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp).alpha(if (done) 0.6f else 1f),
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = if (asRow) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val typeText = if (event.type.isAcademic) event.type.abbr else event.type.label
                val progress = steps?.takeIf { it.total > 0 }?.let { "${it.done}/${it.total}" }.orEmpty()
                val kind = listOf(course?.shortName.orEmpty(), typeText, progress)
                    .filter { it.isNotBlank() }.joinToString(" · ")
                if (kind.isNotEmpty()) {
                    Text(
                        text = kind,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (asRow) {
                    Text(text = DateFormats.time(event.dueMinuteOfDay), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        text = "${DateFormats.shortDate(event.dueDate)} · ${DateFormats.time(event.dueMinuteOfDay)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                event.valueLabel()?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                if (done) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = event.grade?.let { "Hecha · nota ${GradeMath.format1(it)}" } ?: "Hecha",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                } else {
                    Text(
                        text = DateFormats.relativeDue(event.dueDate, today),
                        style = MaterialTheme.typography.labelMedium,
                        color = relativeColor,
                    )
                }
            }
        }
    }
}
