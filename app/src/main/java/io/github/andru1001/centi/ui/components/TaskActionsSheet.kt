@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.data.Subtask
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.R
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.util.DateFormats
import io.github.andru1001.centi.util.valueLabel
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Hoja que aparece con la pulsación larga sobre una tarea. */
@Composable
fun TaskActionsSheet(
    event: Event,
    course: Course?,
    today: LocalDate,
    onDismiss: () -> Unit,
    onComplete: (Event) -> Unit,
    onEdit: (Event) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Los pasos se marcan al instante, sin pasar por Editar.
    val repository = (LocalContext.current.applicationContext as CentiApp).container.repository
    val steps by repository.observeSubtasks(event.id).collectAsStateWithLifecycle(emptyList<Subtask>())
    val allStepsDone = steps.isNotEmpty() && steps.all { it.done }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(event.title, style = MaterialTheme.typography.titleLarge, maxLines = 3)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accentFor(event, course)),
                )
                val typeAndSubject = listOf(event.type.badgeText, course?.shortName.orEmpty())
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(typeAndSubject, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                "${DateFormats.longDate(event.dueDate)} · ${DateFormats.time(event.dueMinuteOfDay)}",
                style = MaterialTheme.typography.bodyLarge,
            )
            event.valueLabel()?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.tertiary)
            }
            Text(
                DateFormats.relativeDue(event.dueDate, today),
                style = MaterialTheme.typography.titleMedium,
                color = if (event.dueDate.isBefore(today)) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            )
            if (steps.isNotEmpty()) {
                Text(
                    stringResource(R.string.steps_title) + " · " +
                        stringResource(R.string.steps_progress, steps.count { it.done }, steps.size),
                    style = MaterialTheme.typography.titleSmall,
                )
                steps.forEach { step ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = step.done,
                            onCheckedChange = { scope.launch { repository.setSubtaskDone(step.id, it) } },
                        )
                        Text(
                            step.title,
                            style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (step.done) TextDecoration.LineThrough else null,
                            maxLines = 2,
                        )
                    }
                }
            }
            if (allStepsDone) {
                Text(
                    stringResource(R.string.steps_all_done),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Button(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onDismiss()
                        onComplete(event)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.mark_completed)) }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onDismiss()
                        onEdit(event)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.action_edit)) }
            TextButton(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.action_cancel)) }
        }
    }
}
