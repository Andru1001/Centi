@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.settings

import android.widget.Toast
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.ui.text.input.KeyboardType
import io.github.andru1001.centi.academic.CycleMath
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.settings.ThemeMode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.R
import io.github.andru1001.centi.util.DateFormats
import io.github.andru1001.centi.util.Permissions
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    val notifications = remember(refresh) { Permissions.notificationsEnabled(context) }
    val exactAlarms = remember(refresh) { Permissions.canScheduleExactAlarms(context) }
    val battery = remember(refresh) { Permissions.isIgnoringBatteryOptimizations(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
            ThemeCard(viewModel)
            RemindersCard(viewModel)
            CyclesCard(viewModel)
            PermissionRow(
                label = stringResource(R.string.perm_notifications),
                granted = notifications,
                actionLabel = stringResource(R.string.perm_open_settings),
                onAction = {
                    Permissions.launchWithFallback(context, Permissions.notificationSettingsIntent(context))
                },
            )
            PermissionRow(
                label = stringResource(R.string.perm_exact_alarms),
                granted = exactAlarms,
                actionLabel = stringResource(R.string.perm_open_settings),
                onAction = {
                    Permissions.launchWithFallback(context, Permissions.exactAlarmSettingsIntent(context))
                },
            )
            PermissionRow(
                label = stringResource(R.string.perm_battery),
                granted = battery,
                actionLabel = stringResource(R.string.perm_allow_background),
                onAction = {
                    Permissions.launchWithFallback(context, Permissions.batteryIntent(context))
                },
            )
            Text(
                text = stringResource(R.string.perm_samsung_help),
                style = MaterialTheme.typography.bodyMedium,
            )
            val scheduledMessage = stringResource(R.string.perm_test_scheduled)
            Button(
                onClick = {
                    viewModel.scheduleTest()
                    Toast.makeText(context, scheduledMessage, Toast.LENGTH_LONG).show()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.perm_test_reminder))
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(if (granted) R.string.perm_granted else R.string.perm_missing),
                    color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            if (!granted) {
                OutlinedButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun ThemeCard(viewModel: SettingsViewModel) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val modes = listOf(
        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark),
    )
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, (value, label) ->
                    SegmentedButton(
                        selected = mode == value,
                        onClick = { viewModel.setThemeMode(value) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        icon = {},
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }
        }
    }
}

@Composable
private fun RemindersCard(viewModel: SettingsViewModel) {
    val weighted by viewModel.weightedReminders.collectAsStateWithLifecycle()
    val nudges by viewModel.startNudges.collectAsStateWithLifecycle()
    Card(modifier = Modifier.fillMaxWidth()) {
      Column {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.weighted_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.weighted_help), style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = weighted, onCheckedChange = viewModel::setWeightedReminders)
        }
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.start_nudges_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.start_nudges_help), style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = nudges, onCheckedChange = viewModel::setStartNudges)
        }
      }
    }
}

@Composable
private fun CyclesCard(viewModel: SettingsViewModel) {
    val cycles by viewModel.cycles.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CycleDraft?>(null) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.cycles_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.cycles_help), style = MaterialTheme.typography.bodySmall)
            cycles.forEach { cycle ->
                val monday = CycleMath.monday(cycle.startEpochDay)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (cycle.isCurrent) "${cycle.name} · ${stringResource(R.string.cycle_current)}" else cycle.name,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = "${DateFormats.longDate(monday)} ${monday.year} · ${cycle.weeks} semanas",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (!cycle.isCurrent) {
                        TextButton(onClick = { viewModel.setCurrent(cycle.id) }) {
                            Text(stringResource(R.string.cycle_make_current))
                        }
                    }
                    TextButton(onClick = { editing = CycleDraft(cycle, cycle.name, monday, cycle.weeks.toString()) }) {
                        Text(stringResource(R.string.action_edit))
                    }
                }
            }
            OutlinedButton(onClick = {
                val nextStart = cycles.maxOfOrNull { CycleMath.monday(it.startEpochDay) }?.plusWeeks(20)
                    ?: LocalDate.now().with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.MONDAY))
                editing = CycleDraft(null, "", nextStart, "16")
            }) { Text(stringResource(R.string.cycle_new)) }
        }
    }

    editing?.let { draft ->
        CycleDialog(
            draft = draft,
            onDismiss = { editing = null },
            onSave = { cycle, makeCurrent ->
                viewModel.saveCycle(cycle, makeCurrent)
                editing = null
            },
        )
    }
}

private data class CycleDraft(val original: Cycle?, val name: String, val monday: LocalDate, val weeks: String)

@Composable
private fun CycleDialog(
    draft: CycleDraft,
    onDismiss: () -> Unit,
    onSave: (Cycle, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(draft.name) }
    var monday by remember { mutableStateOf(draft.monday) }
    var weeksText by remember { mutableStateOf(draft.weeks) }
    var makeCurrent by remember { mutableStateOf(draft.original == null) }
    var showPicker by remember { mutableStateOf(false) }
    val weeks = weeksText.trim().toIntOrNull()
    val valid = name.isNotBlank() && weeks != null && weeks in 1..30

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (draft.original == null) R.string.cycle_new else R.string.cycle_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.cycle_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("${stringResource(R.string.cycle_start_label)}: ${DateFormats.longDate(monday)} ${monday.year}")
                }
                OutlinedTextField(
                    value = weeksText,
                    onValueChange = { weeksText = it.filter(Char::isDigit).take(2) },
                    label = { Text(stringResource(R.string.cycle_weeks)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (draft.original?.isCurrent != true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = makeCurrent, onCheckedChange = { makeCurrent = it })
                        Text(stringResource(R.string.cycle_make_current), Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val base = draft.original ?: Cycle(name = "", startEpochDay = 0, weeks = 16, isCurrent = false)
                    onSave(
                        base.copy(name = name.trim(), startEpochDay = monday.toEpochDay(), weeks = weeks ?: 16),
                        makeCurrent,
                    )
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )

    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = monday.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        // Siempre se guarda el lunes de esa semana.
                        val picked = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        monday = picked.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                    }
                    showPicker = false
                }) { Text(stringResource(R.string.action_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
