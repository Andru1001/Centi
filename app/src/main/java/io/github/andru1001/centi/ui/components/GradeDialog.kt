package io.github.andru1001.centi.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.centi.CentiLayout
import io.github.andru1001.centi.centi.CentiView
import io.github.andru1001.centi.academic.GradeInput
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.util.valueLabel

/** "¿Qué nota sacaste?" al completar una carta académica con peso. */
@Composable
fun GradeDialog(
    event: Event,
    legs: Int,
    onSave: (Double) -> Unit,
    onLater: () -> Unit,
) {
    var text by rememberSaveable(event.id) { mutableStateOf("") }
    var showError by rememberSaveable(event.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onLater,
        icon = {
            CentiView(
                legs = legs,
                segments = CentiLayout.MINI_SEGMENTS,
                modifier = Modifier.size(64.dp, 48.dp),
            )
        },
        title = { Text("¿Qué nota sacaste?") },
        text = {
            Column {
                Text(listOfNotNull(event.title, event.valueLabel()).joinToString(" · "))
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        showError = false
                    },
                    label = { Text("Nota (0 a 20)") },
                    isError = showError,
                    supportingText = { if (showError) Text("Escribe un número de 0 a 20") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val grade = GradeInput.parse(text)
                if (grade == null) showError = true else onSave(grade)
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onLater) { Text("Luego") } },
    )
}
