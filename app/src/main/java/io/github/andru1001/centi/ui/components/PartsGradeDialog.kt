package io.github.andru1001.centi.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.R
import io.github.andru1001.centi.academic.PartInput
import io.github.andru1001.centi.academic.PartsMath
import io.github.andru1001.centi.academic.PartsMessages
import io.github.andru1001.centi.centi.AnimatedCenti
import io.github.andru1001.centi.centi.CentiMode
import io.github.andru1001.centi.centi.rememberCentiController
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.GradePart
import io.github.andru1001.centi.data.PartsMode
import io.github.andru1001.centi.ui.edit.PartsSummaryText
import io.github.andru1001.centi.util.ValueFormats
import io.github.andru1001.centi.util.valueLabel

@Composable
fun PartsGradeDialog(
    event: Event,
    parts: List<GradePart>,
    onSave: (Map<Long, Double?>) -> Unit,
    onLater: () -> Unit,
) {
    val mode = event.partsMode
    val texts = remember(event.id) {
        mutableStateMapOf<Long, String>().apply {
            parts.forEach { put(it.id, it.score?.let { s -> ValueFormats.number(s) }.orEmpty()) }
        }
    }
    val parsed = parts.associate { p ->
        val t = texts[p.id].orEmpty()
        p.id to if (t.isBlank()) null else PartsMath.parseScore(mode, p.weight, t)
    }
    val valid = parts.all { texts[it.id].orEmpty().isBlank() || parsed[it.id] != null }
    val summary = PartsMessages.summary(
        PartsMath.result(mode, parts.map { PartInput(it.name, it.weight, parsed[it.id]) }),
    )
    AlertDialog(
        onDismissRequest = onLater,
        icon = {
            val centi = rememberCentiController()
            LaunchedEffect(event.id) { centi.play(CentiMode.HAPPY) }
            AnimatedCenti(width = 64.dp, controller = centi)
        },
        title = { Text(stringResource(R.string.parts_dialog_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(listOfNotNull(event.title, event.valueLabel()).joinToString(" · "))
                parts.forEach { p ->
                    val text = texts[p.id].orEmpty()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(p.name, modifier = Modifier.weight(1f))
                        OutlinedTextField(
                            value = text,
                            onValueChange = { texts[p.id] = it },
                            isError = text.isNotBlank() && parsed[p.id] == null,
                            suffix = if (mode == PartsMode.POINTS) {
                                { Text("/ ${ValueFormats.number(p.weight)}") }
                            } else null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.width(120.dp),
                        )
                    }
                }
                PartsSummaryText(summary, Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(parsed) }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onLater) { Text("Luego") } },
    )
}
