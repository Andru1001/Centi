@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.all

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import io.github.andru1001.centi.ui.components.PermissionsCard
import io.github.andru1001.centi.ui.components.TaskActionsSheet
import io.github.andru1001.centi.ui.components.TaskTile
import io.github.andru1001.centi.ui.components.rememberCompleteTask
import io.github.andru1001.centi.ui.tasks.TasksViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private data class TaskSection(val label: String, val events: List<Event>)

@Composable
fun AllTasksScreen(
    onEditEvent: (Long) -> Unit,
    viewModel: TasksViewModel = viewModel(factory = TasksViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val tasks = ui.pending
    val courses = ui.courses
    val today = ui.today
    var showDone by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshToday() }

    val haptic = LocalHapticFeedback.current
    val completeTask = rememberCompleteTask()
    var selected by remember { mutableStateOf<Event?>(null) }

    val labelOverdue = stringResource(R.string.section_overdue)
    val labelThisWeek = stringResource(R.string.section_this_week)
    val labelNextWeek = stringResource(R.string.section_next_week)
    val labelLater = stringResource(R.string.section_later)
    val sections = remember(tasks, today, labelOverdue, labelThisWeek, labelNextWeek, labelLater) {
        buildSections(tasks, today, labelOverdue, labelThisWeek, labelNextWeek, labelLater)
    }

    val labelDone = stringResource(R.string.section_done)
    val allSections = remember(sections, showDone, ui.done, labelDone) {
        if (showDone && ui.done.isNotEmpty()) sections + TaskSection(labelDone, ui.done) else sections
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_all)) },
                actions = {
                    FilterChip(
                        selected = showDone,
                        onClick = { showDone = !showDone },
                        label = { Text(stringResource(R.string.show_done)) },
                        modifier = Modifier.padding(end = 12.dp),
                    )
                },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "permissions", span = { GridItemSpan(maxLineSpan) }) {
                PermissionsCard(Modifier.padding(top = 8.dp))
            }
            if (tasks.isEmpty() && !(showDone && ui.done.isNotEmpty())) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.deck_empty_title))
                    }
                }
            } else {
                item(key = "count", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = if (tasks.size == 1) {
                            stringResource(R.string.tasks_count_one)
                        } else {
                            stringResource(R.string.tasks_count_other, tasks.size)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            allSections.forEach { section ->
                item(key = "header-${section.label}", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = section.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(section.events, key = { it.id }) { event ->
                    TaskTile(
                        event = event,
                        course = event.courseId?.let { courses[it] },
                        today = today,
                        steps = ui.subtaskProgress[event.id],
                        onClick = { onEditEvent(event.id) },
                        onLongClick = {
                            if (!event.isDone) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                selected = event
                            }
                        },
                    )
                }
            }
        }
    }

    selected?.let { event ->
        TaskActionsSheet(
            event = event,
            course = event.courseId?.let { courses[it] },
            today = today,
            onDismiss = { selected = null },
            onComplete = completeTask,
            onEdit = { onEditEvent(it.id) },
        )
    }
}

private fun buildSections(
    tasks: List<Event>,
    today: LocalDate,
    labelOverdue: String,
    labelThisWeek: String,
    labelNextWeek: String,
    labelLater: String,
): List<TaskSection> {
    val endThisWeek = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    val endNextWeek = endThisWeek.plusDays(7)
    val overdue = tasks.filter { it.dueDate.isBefore(today) }
    val thisWeek = tasks.filter { !it.dueDate.isBefore(today) && !it.dueDate.isAfter(endThisWeek) }
    val nextWeek = tasks.filter { it.dueDate.isAfter(endThisWeek) && !it.dueDate.isAfter(endNextWeek) }
    val later = tasks.filter { it.dueDate.isAfter(endNextWeek) }
    return listOf(
        TaskSection(labelOverdue, overdue),
        TaskSection(labelThisWeek, thisWeek),
        TaskSection(labelNextWeek, nextWeek),
        TaskSection(labelLater, later),
    ).filter { it.events.isNotEmpty() }
}
