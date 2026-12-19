@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.andru1001.centi.ui.edit

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.R
import io.github.andru1001.centi.academic.PartsMath
import io.github.andru1001.centi.academic.PartsMessages
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.ocr.PartSuggestions
import io.github.andru1001.centi.util.ValueOf
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.academic.EstimatedDates
import io.github.andru1001.centi.data.DateRule
import io.github.andru1001.centi.schedule.ScheduleFormats
import io.github.andru1001.centi.data.EventCategory
import io.github.andru1001.centi.data.CourseNames
import io.github.andru1001.centi.data.EventStatus
import io.github.andru1001.centi.ui.components.AttachmentRow
import io.github.andru1001.centi.ui.components.rememberCompleteTask
import io.github.andru1001.centi.ui.grades.CourseEditDialog
import io.github.andru1001.centi.ui.theme.CourseColors
import io.github.andru1001.centi.ui.theme.LocalCentiColors
import io.github.andru1001.centi.util.DateFormats
import io.github.andru1001.centi.util.ValueFormats
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun EditEventScreen(
    onClose: () -> Unit,
    onOpenSettings: () -> Unit = {},
    viewModel: EditEventViewModel = viewModel(factory = EditEventViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentCycle by viewModel.currentCycle.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val darkTheme = LocalCentiColors.current.dark
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val noCameraMessage = stringResource(R.string.photo_no_camera)
    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onImagePicked(uri)
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        viewModel.onCameraResult(ok)
    }
    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.onPdfPicked(uri)
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.attach(uri)
    }
    val context = LocalContext.current
    val completeTask = rememberCompleteTask()
    val noAppMessage = stringResource(R.string.files_open_failed)
    LaunchedEffect(state.fileError) {
        state.fileError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFileError()
        }
    }
    val suggestions = state.suggestions
    var showDatePicker by remember { mutableStateOf(false) }
    var showConfirmDate by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCourseDialog by remember { mutableStateOf(false) }
    var photoLaunched by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (viewModel.isNew && viewModel.pickMode == "photo" && !photoLaunched) {
            photoLaunched = true
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    LaunchedEffect(state.notFound) { if (state.notFound) onClose() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (viewModel.isNew) R.string.edit_new_title else R.string.edit_edit_title,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (!viewModel.isNew) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                    TextButton(onClick = { viewModel.save { onClose() } }) {
                        Text(stringResource(R.string.action_save))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (viewModel.isNew) {
                PhotoSuggestionsSection(
                    photo = state.photo,
                    suggestionCount = suggestions.count,
                    onPickPhoto = {
                        pickMedia.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onTakePhoto = {
                        try {
                            takePicture.launch(viewModel.newCameraUri())
                        } catch (_: ActivityNotFoundException) {
                            scope.launch { snackbarHostState.showSnackbar(noCameraMessage) }
                        }
                    },
                    onPickPdf = { pickPdf.launch(arrayOf("application/pdf")) },
                    onClear = viewModel::clearPhoto,
                )
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                label = { Text(stringResource(R.string.field_title)) },
                isError = state.titleError,
                supportingText = {
                    if (state.titleError) Text(stringResource(R.string.field_title_required))
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SuggestionChipsRow(
                suggestions.titles.take(3).map { t ->
                    ChipItem(t.take(40), state.title.trim() == t) { viewModel.setTitle(t) }
                },
            )

            val categories = EventCategory.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                categories.forEachIndexed { index, category ->
                    SegmentedButton(
                        selected = state.category == category,
                        onClick = { viewModel.setCategory(category) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = categories.size),
                        icon = {},
                        label = {
                            Text(
                                stringResource(
                                    if (category == EventCategory.ACADEMIC) R.string.category_academic
                                    else R.string.category_event,
                                ),
                                maxLines = 1,
                            )
                        },
                    )
                }
            }

            val categoryTypes = if (state.category == EventCategory.ACADEMIC) EventType.academic else EventType.events
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                categoryTypes.forEach { type ->
                    FilterChip(
                        selected = state.type == type,
                        onClick = { viewModel.setType(type) },
                        label = {
                            Text(if (type.isAcademic) "${type.abbr} · ${type.label}" else type.label)
                        },
                    )
                }
            }

            SuggestionChipsRow(
                suggestions.types.take(3).map { t ->
                    ChipItem(t.label, state.type == t) {
                        viewModel.setCategory(t.category)
                        viewModel.setType(t)
                    }
                },
            )

            var courseMenu by remember { mutableStateOf(false) }
            val selectable = courses.filter { it.cycleId == currentCycle?.id || it.id == state.courseId }
            val selectedCourse = courses.firstOrNull { it.id == state.courseId }
            ExposedDropdownMenuBox(expanded = courseMenu, onExpandedChange = { courseMenu = it }) {
                OutlinedTextField(
                    value = selectedCourse?.name ?: state.newCourseName?.let { "$it (nuevo)" }
                        ?: stringResource(R.string.course_none),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.field_course)) },
                    leadingIcon = if (selectedCourse != null) {
                        {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(CourseColors.of(selectedCourse.colorIndex).accent(darkTheme)),
                            )
                        }
                    } else null,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = courseMenu) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = courseMenu, onDismissRequest = { courseMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.course_none)) },
                        onClick = {
                            viewModel.setCourse(null)
                            courseMenu = false
                        },
                    )
                    selectable.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.name) },
                            leadingIcon = {
                                Box(
                                    Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(CourseColors.of(c.colorIndex).accent(darkTheme)),
                                )
                            },
                            onClick = {
                                viewModel.setCourse(c.id)
                                courseMenu = false
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.course_new)) },
                        onClick = {
                            courseMenu = false
                            showCourseDialog = true
                        },
                    )
                }
            }
            SuggestionChipsRow(
                suggestions.subjects.take(3).map { sName ->
                    val selected = selectedCourse?.let { CourseNames.key(it.name) == CourseNames.key(sName) } == true
                    ChipItem(sName.take(40), selected) { viewModel.suggestCourse(sName) }
                },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(2f)) {
                    Text(DateFormats.longDate(state.date))
                }
                OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.weight(1f)) {
                    Text(DateFormats.time(state.minuteOfDay))
                }
            }

            if (state.dateEstimated) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showConfirmDate = true }) {
                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.confirm_date), modifier = Modifier.padding(start = 6.dp))
                    }
                    Text(
                        stringResource(R.string.date_estimated_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                val options = viewModel.estimateOptions(state)
                if (options.size > 1) {
                    SuggestionChipsRow(
                        options.map { (rule, est) ->
                            val label = when (rule) {
                                DateRule.AUTO -> stringResource(R.string.rule_first, DateFormats.chipDate(est.date), ScheduleFormats.time(est.minuteOfDay))
                                DateRule.SECOND -> stringResource(R.string.rule_second, DateFormats.chipDate(est.date), ScheduleFormats.time(est.minuteOfDay))
                                DateRule.FRIDAY -> stringResource(R.string.rule_friday, DateFormats.chipDate(est.date))
                            }
                            ChipItem(label, state.dateRule == rule) { viewModel.applyRule(rule) }
                        },
                    )
                }
            }

            val dateChips = buildList {
                suggestions.dates.take(3).forEach { date ->
                    add(ChipItem(DateFormats.chipDate(date), state.date == date) { viewModel.setDate(date) })
                }
                suggestions.weeks.forEach { week ->
                    val cycle = currentCycle
                    if (cycle == null) {
                        add(ChipItem(stringResource(R.string.week_chip_setup, week), false, onOpenSettings))
                    } else {
                        val est = EstimatedDates.forWeek(
                            cycle.startEpochDay, week, viewModel.slotsFor(state.courseId), DateRule.AUTO,
                        )
                        add(
                            ChipItem("Sem. $week · ${DateFormats.chipDate(est.date)}", state.date == est.date) {
                                viewModel.pickWeek(week)
                            },
                        )
                    }
                }
            }
            SuggestionChipsRow(dateChips)
            SuggestionChipsRow(
                suggestions.minutesOfDay.take(3).map { m ->
                    ChipItem(DateFormats.time(m), state.minuteOfDay == m) { viewModel.setMinuteOfDay(m) }
                },
            )

            if (state.type.isAcademic) {
                Text(stringResource(R.string.field_value), style = MaterialTheme.typography.titleSmall)
                val kinds = listOf(ValueKind.NONE, ValueKind.PERCENT)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    kinds.forEachIndexed { index, kind ->
                        SegmentedButton(
                            selected = state.valueKind == kind,
                            onClick = { viewModel.setValueKind(kind) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = kinds.size),
                            icon = {},
                            label = {
                                Text(
                                    stringResource(
                                        if (kind == ValueKind.NONE) R.string.value_none else R.string.value_percent,
                                    ),
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                }
                if (state.valueKind != ValueKind.NONE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = state.valueText,
                            onValueChange = viewModel::setValueText,
                            label = { Text(stringResource(R.string.field_value_number)) },
                            suffix = { Text("%") },
                            isError = state.valueError,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        var ofMenu by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = ofMenu,
                            onExpandedChange = { ofMenu = it },
                            modifier = Modifier.weight(1.6f),
                        ) {
                            OutlinedTextField(
                                value = stringResource(
                                    if (state.ofCustom) R.string.value_of_other_field else R.string.value_of_total_field,
                                ),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(stringResource(R.string.field_value_of)) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ofMenu) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            )
                            ExposedDropdownMenu(expanded = ofMenu, onDismissRequest = { ofMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.value_of_total)) },
                                    onClick = {
                                        ofMenu = false
                                        viewModel.setOfCustom(false)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.value_of_other)) },
                                    onClick = {
                                        ofMenu = false
                                        viewModel.setOfCustom(true)
                                    },
                                )
                            }
                        }
                    }
                    if (state.valueError) {
                        Text(
                            stringResource(R.string.value_weight_required),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (state.ofCustom) {
                        OutlinedTextField(
                            value = state.ofText,
                            onValueChange = viewModel::setOfText,
                            label = { Text(stringResource(R.string.value_of_custom)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                SuggestionChipsRow(
                    suggestions.values.take(3).map { v ->
                        val label = ValueFormats.label(v.kind, v.value, v.of).orEmpty()
                        val selected = state.valueKind == v.kind &&
                            state.valueText.trim().replace(',', '.').toDoubleOrNull() == v.value &&
                            ValueOf.normalize(if (state.ofCustom) state.ofText else ValueOf.TOTAL) == ValueOf.normalize(v.of)
                        ChipItem(label, selected) { viewModel.applyValue(v) }
                    },
                )

                if (state.valueKind == ValueKind.PERCENT) {
                    if (!state.partsOn) {
                        OutlinedTextField(
                            value = state.gradeText,
                            onValueChange = viewModel::setGradeText,
                            label = { Text(stringResource(R.string.field_grade)) },
                            isError = state.gradeError,
                            supportingText = { if (state.gradeError) Text(stringResource(R.string.grade_invalid)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    PartsSection(
                        on = state.partsOn,
                        mode = state.partsMode,
                        parts = state.parts,
                        summary = PartsMessages.summary(PartsMath.result(state.partsMode, draftInputs(state))),
                        error = state.partsError,
                        groups = PartSuggestions.groups(suggestions.parts, state.title),
                        onToggle = viewModel::setPartsOn,
                        onMode = viewModel::setPartsMode,
                        onAdd = viewModel::addPart,
                        onName = viewModel::setPartName,
                        onAmount = viewModel::setPartAmount,
                        onScore = viewModel::setPartScore,
                        onMove = viewModel::movePart,
                        onRemove = viewModel::removePart,
                        onUse = viewModel::usePartSuggestion,
                    )
                }
            }

            OutlinedTextField(
                value = state.notes,
                onValueChange = viewModel::setNotes,
                label = { Text(stringResource(R.string.field_notes)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            StepsSection(
                steps = state.steps,
                canComplete = state.status == EventStatus.PENDING,
                onAdd = { viewModel.addStep(it) },
                onToggle = viewModel::toggleStep,
                onRename = viewModel::renameStep,
                onMove = viewModel::moveStep,
                onRemove = viewModel::removeStep,
                onSaveAndComplete = {
                    viewModel.save { saved ->
                        completeTask(saved)
                        onClose()
                    }
                },
            )

            Text(stringResource(R.string.files_title), style = MaterialTheme.typography.titleSmall)
            state.files.forEach { f ->
                AttachmentRow(
                    displayName = f.stored.displayName,
                    mimeType = f.stored.mimeType,
                    sizeBytes = f.stored.sizeBytes,
                    file = viewModel.fileOf(f.stored.fileName),
                    onOpen = {
                        try {
                            context.startActivity(viewModel.openIntent(f))
                        } catch (_: ActivityNotFoundException) {
                            scope.launch { snackbarHostState.showSnackbar(noAppMessage) }
                        }
                    },
                    onRemove = { viewModel.removeFile(f.key) },
                )
            }
            OutlinedButton(
                onClick = { pickFile.launch(arrayOf("application/pdf", "image/*")) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(painterResource(R.drawable.ic_attach_file), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.files_attach), modifier = Modifier.padding(start = 8.dp))
            }

            if (state.status == EventStatus.DONE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val doneDate = state.completedAt?.let {
                        DateFormats.shortDate(
                            Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate(),
                        )
                    }.orEmpty()
                    Text(stringResource(R.string.done_on, doneDate))
                    TextButton(onClick = viewModel::markPending) { Text(stringResource(R.string.mark_pending)) }
                }
            }

        }
    }

    if (showCourseDialog) {
        CourseEditDialog(
            initial = null,
            cycleId = currentCycle?.id ?: 1L,
            suggestedColor = viewModel.suggestedColor(),
            onDismiss = { showCourseDialog = false },
            onSave = {
                viewModel.createCourse(it)
                showCourseDialog = false
            },
        )
    }

    if (showConfirmDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showConfirmDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        viewModel.confirmDate(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showConfirmDate = false
                }) { Text(stringResource(R.string.action_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDate = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDatePicker) {

        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        viewModel.setDate(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.action_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = state.minuteOfDay / 60,
            initialMinute = state.minuteOfDay % 60,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setMinuteOfDay(timeState.hour * 60 + timeState.minute)
                    showTimePicker = false
                }) { Text(stringResource(R.string.action_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            text = { TimePicker(state = timeState) },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.delete(onClose)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}
