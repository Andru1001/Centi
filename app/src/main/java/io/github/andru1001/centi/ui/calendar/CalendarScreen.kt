@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.R
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.ui.components.TaskActionsSheet
import io.github.andru1001.centi.ui.components.TaskTile
import io.github.andru1001.centi.ui.components.rememberCompleteTask
import io.github.andru1001.centi.util.DateFormats
import java.time.LocalDate

@Composable
fun CalendarScreen(
    onEditEvent: (Long) -> Unit,
    viewModel: CalendarViewModel = viewModel(factory = CalendarViewModel.Factory),
) {
    val month by viewModel.month.collectAsStateWithLifecycle()
    val selected by viewModel.selectedDate.collectAsStateWithLifecycle()
    val eventsByDay by viewModel.eventsByDay.collectAsStateWithLifecycle()
    val selectedEvents by viewModel.selectedEvents.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }
    val haptic = LocalHapticFeedback.current
    val completeTask = rememberCompleteTask()
    var sheetEvent by remember { mutableStateOf<Event?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = viewModel::previousMonth) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.prev_month),
                            )
                        }
                        Text(DateFormats.monthYear(month.atDay(1)))
                        IconButton(onClick = viewModel::nextMonth) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.next_month),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 8.dp)) {
            MonthGrid(
                month = month,
                selected = selected,
                today = today,
                eventsByDay = eventsByDay,
                courses = courses,
                onSelect = viewModel::select,
            )
            Text(
                text = DateFormats.longDate(selected),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            )
            if (selectedEvents.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.empty_day))
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp, start = 8.dp, end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(selectedEvents, key = { it.id }) { event ->
                        TaskTile(
                            event = event,
                            course = event.courseId?.let { courses[it] },
                            today = today,
                            onClick = { onEditEvent(event.id) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                sheetEvent = event
                            },
                            asRow = true,
                        )
                    }
                }
            }
        }
    }

    sheetEvent?.let { event ->
        TaskActionsSheet(
            event = event,
            course = event.courseId?.let { courses[it] },
            today = today,
            onDismiss = { sheetEvent = null },
            onComplete = completeTask,
            onEdit = { onEditEvent(it.id) },
        )
    }
}
