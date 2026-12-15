@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.edit

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.ocr.weekToDate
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
    val cycleStart by viewModel.cycleStart.collectAsStateWithLifecycle()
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
    val suggestions = state.suggestions
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    // La tarea pudo completarse (y borrarse) desde la notificación.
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
                    TextButton(onClick = { viewModel.save(onClose) }) {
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

            val types = EventType.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                types.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = state.type == type,
                        onClick = { viewModel.setType(type) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size),
                        icon = {},
                        label = { Text(stringResource(type.labelRes), maxLines = 1) },
                    )
                }
            }

            SuggestionChipsRow(
                suggestions.types.take(3).map { t ->
                    ChipItem(stringResource(t.labelRes), state.type == t) { viewModel.setType(t) }
                },
            )

            OutlinedTextField(
                value = state.subject,
                onValueChange = viewModel::setSubject,
                label = { Text(stringResource(R.string.field_subject)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SuggestionChipsRow(
                suggestions.subjects.take(3).map { s ->
                    ChipItem(s.take(40), state.subject.trim() == s) { viewModel.setSubject(s) }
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

            // Fechas sugeridas: las del texto y las derivadas de "Semana N" si hay inicio de ciclo.
            val dateChips = buildList {
                suggestions.dates.take(3).forEach { date ->
                    add(ChipItem(DateFormats.chipDate(date), state.date == date) { viewModel.setDate(date) })
                }
                suggestions.weeks.forEach { week ->
                    val start = cycleStart
                    if (start == null) {
                        add(ChipItem(stringResource(R.string.week_chip_setup, week), false, onOpenSettings))
                    } else {
                        val date = weekToDate(start, week)
                        add(
                            ChipItem("Sem. $week · ${DateFormats.chipDate(date)}", state.date == date) {
                                viewModel.setDate(date)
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

            Text(stringResource(R.string.field_value), style = MaterialTheme.typography.titleSmall)
            val kinds = ValueKind.entries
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
                                    when (kind) {
                                        ValueKind.NONE -> R.string.value_none
                                        ValueKind.PERCENT -> R.string.value_percent
                                        ValueKind.POINTS -> R.string.value_points
                                    },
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
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = state.valueOf,
                        onValueChange = viewModel::setValueOf,
                        label = { Text(stringResource(R.string.field_value_of)) },
                        singleLine = true,
                        modifier = Modifier.weight(2f),
                    )
                }
            }

            SuggestionChipsRow(
                suggestions.values.take(3).map { v ->
                    val label = ValueFormats.label(v.kind, v.value, v.of).orEmpty()
                    val selected = state.valueKind == v.kind &&
                        state.valueText.trim().replace(',', '.').toDoubleOrNull() == v.value &&
                        state.valueOf.trim() == v.of
                    ChipItem(label, selected) { viewModel.applyValue(v) }
                },
            )

            OutlinedTextField(
                value = state.notes,
                onValueChange = viewModel::setNotes,
                label = { Text(stringResource(R.string.field_notes)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

        }
    }

    if (showDatePicker) {
        // selectedDateMillis es medianoche UTC.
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
