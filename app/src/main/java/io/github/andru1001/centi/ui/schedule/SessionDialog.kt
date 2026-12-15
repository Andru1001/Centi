@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.schedule

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.R
import io.github.andru1001.centi.schedule.ScheduleFormats
import io.github.andru1001.centi.ui.theme.CentiTheme

private val DAY_INITIALS = listOf("L", "M", "X", "J", "V", "S", "D")
private val DAY_NAMES = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")

/** Edita una clase semanal: día, hora de inicio y fin, aula. No se notifica ni se muestra en Inicio. */
@Composable
fun SessionDialog(
    initialDay: Int,
    initialStart: Int,
    initialEnd: Int,
    initialRoom: String,
    title: String,
    onDismiss: () -> Unit,
    onSave: (day: Int, start: Int, end: Int, room: String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var day by remember { mutableIntStateOf(initialDay) }
    var start by remember { mutableIntStateOf(initialStart) }
    var end by remember { mutableIntStateOf(initialEnd) }
    var room by remember { mutableStateOf(initialRoom) }
    var pickFor by remember { mutableIntStateOf(0) } // 0 = ninguno, 1 = inicio, 2 = fin
    val valid = end > start && end <= 1439

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DAY_INITIALS.forEachIndexed { i, label ->
                        FilterChip(
                            selected = day == i + 1,
                            onClick = { day = i + 1 },
                            label = { Text(label) },
                            modifier = Modifier.semantics { contentDescription = DAY_NAMES[i] },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickFor = 1 }) {
                        Text(stringResource(R.string.session_start, ScheduleFormats.time(start)))
                    }
                    OutlinedButton(onClick = { pickFor = 2 }) {
                        Text(stringResource(R.string.session_end, ScheduleFormats.time(end)))
                    }
                }
                if (!valid) {
                    Text(
                        stringResource(R.string.session_invalid),
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text(stringResource(R.string.session_room)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete)) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(day, start, end, room.trim()) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )

    if (pickFor != 0) {
        val initial = if (pickFor == 1) start else end
        TimeDialog(
            initialMinute = initial,
            onDismiss = { pickFor = 0 },
            onPick = { m ->
                if (pickFor == 1) {
                    val len = (end - start).coerceAtLeast(30)
                    start = m
                    if (end <= start) end = (start + len).coerceAtMost(1439)
                } else {
                    end = m
                }
                pickFor = 0
            },
        )
    }
}

@Composable
private fun TimeDialog(initialMinute: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initialMinute / 60, initialMinute = initialMinute % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.action_accept)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Preview(showBackground = true)
@Composable
private fun SessionDialogPreview() {
    CentiTheme {
        SessionDialog(2, 420, 600, "O2-504", "Añadir clase", {}, { _, _, _, _ -> })
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun SessionDialogDarkPreview() {
    CentiTheme(darkTheme = true) {
        SessionDialog(4, 1200, 1320, "Virtual 61", "Editar clase", {}, { _, _, _, _ -> })
    }
}
