@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.settings

import android.widget.Toast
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
import io.github.andru1001.centi.CentiApp
import io.github.andru1001.centi.R
import io.github.andru1001.centi.util.DateFormats
import io.github.andru1001.centi.util.Permissions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    val notifications = remember(refresh) { Permissions.notificationsEnabled(context) }
    val exactAlarms = remember(refresh) { Permissions.canScheduleExactAlarms(context) }
    val battery = remember(refresh) { Permissions.isIgnoringBatteryOptimizations(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.permissions_title)) },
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
            CycleStartCard()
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
                    (context.applicationContext as CentiApp).container.reminderScheduler.scheduleTest()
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
private fun CycleStartCard() {
    val context = LocalContext.current
    val settings = (context.applicationContext as CentiApp).container.cycleSettings
    val start by settings.cycleStart.collectAsStateWithLifecycle()
    var showPicker by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.cycle_start_title), style = MaterialTheme.typography.titleMedium)
            Text(
                text = start?.let { DateFormats.longDate(it) + " " + it.year }
                    ?: stringResource(R.string.cycle_start_unset),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(stringResource(R.string.cycle_start_help), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showPicker = true }) { Text(stringResource(R.string.cycle_start_pick)) }
                if (start != null) {
                    TextButton(onClick = { settings.setCycleStart(null) }) {
                        Text(stringResource(R.string.cycle_start_clear))
                    }
                }
            }
        }
    }

    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (start ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        settings.setCycleStart(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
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
