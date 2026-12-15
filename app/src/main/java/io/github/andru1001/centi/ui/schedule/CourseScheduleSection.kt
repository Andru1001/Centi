package io.github.andru1001.centi.ui.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.R
import io.github.andru1001.centi.data.ClassSession
import io.github.andru1001.centi.schedule.ScheduleFormats
import io.github.andru1001.centi.ui.theme.CentiTheme

/** Sección "Horario" del detalle del curso: clases semanales y oferta de recalcular fechas estimadas. */
@Composable
fun CourseScheduleSection(
    sessions: List<ClassSession>,
    recomputeCount: Int,
    onAdd: () -> Unit,
    onEdit: (ClassSession) -> Unit,
    onDelete: (ClassSession) -> Unit,
    onImport: () -> Unit,
    onRecompute: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.schedule_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (sessions.isEmpty()) {
            Text(
                stringResource(R.string.schedule_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        sessions.forEach { s ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ScheduleFormats.session(s.dayOfWeek, s.startMinute, s.endMinute, s.room),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onEdit(s) }) {
                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.schedule_edit_class))
                }
                IconButton(onClick = { onDelete(s) }) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.schedule_delete_class))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(stringResource(R.string.schedule_add_class), modifier = Modifier.padding(start = 8.dp))
            }
            TextButton(onClick = onImport) { Text(stringResource(R.string.schedule_import_here)) }
        }
        if (recomputeCount > 0) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        pluralStringResource(R.plurals.schedule_recompute_offer, recomputeCount, recomputeCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = onRecompute, modifier = Modifier.padding(start = 8.dp)) {
                        Text(stringResource(R.string.schedule_recompute))
                    }
                }
            }
        }
    }
}

private fun previewSessions() = listOf(
    ClassSession(1, 1, 2, 420, 600, "O2-504"),
    ClassSession(2, 1, 4, 540, 660, "Virtual 59"),
)

@Preview(showBackground = true)
@Composable
private fun SchedulePreview() {
    CentiTheme { Column(Modifier.padding(16.dp)) { CourseScheduleSection(previewSessions(), 2, {}, {}, {}, {}, {}) } }
}

@Preview(showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun ScheduleDarkPreview() {
    CentiTheme(darkTheme = true) { Column(Modifier.padding(16.dp)) { CourseScheduleSection(emptyList(), 0, {}, {}, {}, {}, {}) } }
}
