package io.github.andru1001.centi.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.andru1001.centi.R
import io.github.andru1001.centi.util.Permissions

/** Avisos con botones según lo que falte. No muestra nada si todo está concedido. */
@Composable
fun PermissionsCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    val notifications = remember(refresh) { Permissions.notificationsEnabled(context) }
    val exactAlarms = remember(refresh) { Permissions.canScheduleExactAlarms(context) }
    val battery = remember(refresh) { Permissions.isIgnoringBatteryOptimizations(context) }

    if (notifications && exactAlarms && battery) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!notifications) {
            WarningCard(
                text = stringResource(R.string.warn_notifications),
                buttonLabel = stringResource(R.string.perm_open_settings),
                onClick = { Permissions.launchWithFallback(context, Permissions.notificationSettingsIntent(context)) },
            )
        }
        if (!exactAlarms) {
            WarningCard(
                text = stringResource(R.string.warn_exact_alarms),
                buttonLabel = stringResource(R.string.perm_open_settings),
                onClick = { Permissions.launchWithFallback(context, Permissions.exactAlarmSettingsIntent(context)) },
            )
        }
        if (!battery) {
            WarningCard(
                text = stringResource(R.string.warn_battery),
                buttonLabel = stringResource(R.string.perm_allow_background),
                onClick = { Permissions.launchWithFallback(context, Permissions.batteryIntent(context)) },
            )
        }
    }
}

@Composable
private fun WarningCard(text: String, buttonLabel: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(text, color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(onClick = onClick) { Text(buttonLabel) }
        }
    }
}

/** True si falta algún permiso relevante; se refresca al volver a la app. */
@Composable
fun rememberPermissionsMissing(): Boolean {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    return remember(refresh) {
        !Permissions.notificationsEnabled(context) ||
            !Permissions.canScheduleExactAlarms(context) ||
            !Permissions.isIgnoringBatteryOptimizations(context)
    }
}
