package io.github.andru1001.centi.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import io.github.andru1001.centi.R
import io.github.andru1001.centi.centi.AnimatedCenti
import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.data.SubtaskDraft
import io.github.andru1001.centi.ocr.SubtaskSuggestion
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.util.ValueFormats

/** Sección "Pasos" de la pantalla de edición: lista editable, sugerencias de rúbrica y aviso de "todos listos". */
@Composable
fun StepsSection(
    steps: List<SubtaskDraft>,
    suggestions: List<SubtaskSuggestion>,
    canComplete: Boolean,
    onAdd: (String) -> Unit,
    onToggle: (Long) -> Unit,
    onRename: (Long, String) -> Unit,
    onMove: (Long, Int) -> Unit,
    onRemove: (Long) -> Unit,
    onAddSuggested: (List<SubtaskSuggestion>) -> Unit,
    onSaveAndComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var newStep by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<SubtaskDraft?>(null) }
    val doneCount = steps.count { it.done }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.steps_title), style = MaterialTheme.typography.titleSmall)
            if (steps.isNotEmpty()) {
                Text(
                    stringResource(R.string.steps_progress, doneCount, steps.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        if (canComplete && steps.isNotEmpty() && doneCount == steps.size) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AnimatedCenti(width = 48.dp)
                        Text(
                            stringResource(R.string.steps_all_done),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Button(onClick = onSaveAndComplete, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.steps_save_and_complete))
                    }
                }
            }
        }

        steps.forEachIndexed { index, step ->
            var menu by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Checkbox(checked = step.done, onCheckedChange = { onToggle(step.key) })
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (step.done) TextDecoration.LineThrough else null,
                    color = if (step.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { renaming = step },
                )
                step.points?.let {
                    Text(
                        stringResource(R.string.steps_points, ValueFormats.number(it)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                Column {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.steps_more))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (index > 0) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.steps_move_up)) },
                                leadingIcon = { Icon(Icons.Default.KeyboardArrowUp, contentDescription = null) },
                                onClick = { menu = false; onMove(step.key, -1) },
                            )
                        }
                        if (index < steps.lastIndex) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.steps_move_down)) },
                                leadingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null) },
                                onClick = { menu = false; onMove(step.key, 1) },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_delete)) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                            onClick = { menu = false; onRemove(step.key) },
                        )
                    }
                }
            }
        }

        val pending = suggestions.filter { s -> steps.none { CourseNames.key(it.title) == CourseNames.key(s.title) } }
        if (pending.isNotEmpty()) {
            val chips = pending.map { s ->
                ChipItem(
                    s.points?.let { stringResource(R.string.steps_suggest_chip_points, s.title, ValueFormats.number(it)) }
                        ?: stringResource(R.string.steps_suggest_chip, s.title),
                    false,
                ) { onAddSuggested(listOf(s)) }
            } + ChipItem(stringResource(R.string.steps_suggest_all, pending.size), false) { onAddSuggested(pending) }
            SuggestionChipsRow(chips)
        }

        val submit = {
            onAdd(newStep)
            newStep = ""
        }
        OutlinedTextField(
            value = newStep,
            onValueChange = { newStep = it },
            label = { Text(stringResource(R.string.steps_add)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            trailingIcon = {
                IconButton(onClick = submit, enabled = newStep.isNotBlank()) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.steps_add_button))
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.steps_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    renaming?.let { step ->
        var text by remember(step.key) { mutableStateOf(step.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.steps_rename_title)) },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = { onRename(step.key, text); renaming = null }) {
                    Text(stringResource(R.string.action_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

private val previewSteps = listOf(
    SubtaskDraft(1, 1, "Redactar introducción", true, null),
    SubtaskDraft(2, 2, "Póster", true, 8.0),
    SubtaskDraft(3, 3, "Exposición", false, 12.0),
)

@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFFFEF7FF)
@Composable
private fun StepsSectionPreviewLight() {
    CentiTheme(darkTheme = false) {
        StepsSection(
            steps = previewSteps, suggestions = listOf(SubtaskSuggestion("Informe", 5.0, null)), canComplete = true,
            onAdd = {}, onToggle = {}, onRename = { _, _ -> }, onMove = { _, _ -> }, onRemove = {},
            onAddSuggested = {}, onSaveAndComplete = {}, modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFF141218)
@Composable
private fun StepsSectionPreviewDark() {
    CentiTheme(darkTheme = true) {
        StepsSection(
            steps = previewSteps.map { it.copy(done = true) }, suggestions = emptyList(), canComplete = true,
            onAdd = {}, onToggle = {}, onRename = { _, _ -> }, onMove = { _, _ -> }, onRemove = {},
            onAddSuggested = {}, onSaveAndComplete = {}, modifier = Modifier.padding(16.dp),
        )
    }
}
