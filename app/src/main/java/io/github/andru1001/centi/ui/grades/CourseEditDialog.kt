package io.github.andru1001.centi.ui.grades

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.R
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.ui.components.ColorPicker

/** Crear o editar un curso. El color sugerido es el primero libre del ciclo. */
@Composable
fun CourseEditDialog(
    initial: Course?,
    cycleId: Long,
    suggestedColor: Int,
    onDismiss: () -> Unit,
    onSave: (Course) -> Unit,
    initialName: String = "",
) {
    var name by remember { mutableStateOf(initial?.name ?: initialName) }
    var shortName by remember { mutableStateOf(initial?.shortName ?: CourseNames.shortName(initialName)) }
    var shortEdited by remember { mutableStateOf(initial != null) }
    var code by remember { mutableStateOf(initial?.code.orEmpty()) }
    var creditsText by remember { mutableStateOf((initial?.credits ?: 3).toString()) }
    var colorIndex by remember { mutableStateOf(initial?.colorIndex ?: suggestedColor) }
    val credits = creditsText.toIntOrNull()
    val valid = name.isNotBlank() && credits != null && credits in 1..20

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.course_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (!shortEdited) shortName = CourseNames.shortName(it)
                    },
                    label = { Text(stringResource(R.string.course_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = shortName,
                    onValueChange = {
                        shortName = it
                        shortEdited = true
                    },
                    label = { Text(stringResource(R.string.course_short)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.trim() },
                        label = { Text(stringResource(R.string.course_code)) },
                        singleLine = true,
                        modifier = Modifier.weight(2f),
                    )
                    OutlinedTextField(
                        value = creditsText,
                        onValueChange = { creditsText = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.course_credits)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(stringResource(R.string.course_color), style = MaterialTheme.typography.labelLarge)
                ColorPicker(selected = colorIndex, onSelect = { colorIndex = it })
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val base = initial ?: Course(
                        cycleId = cycleId, name = "", shortName = "", code = "", credits = 3,
                        colorIndex = 0, createdAt = System.currentTimeMillis(),
                    )
                    onSave(
                        base.copy(
                            name = CourseNames.prettify(name),
                            shortName = shortName.trim().ifEmpty { CourseNames.shortName(name) },
                            code = code.trim(),
                            credits = credits ?: 3,
                            colorIndex = colorIndex,
                        ),
                    )
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
