@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.andru1001.centi.R
import io.github.andru1001.centi.ui.calendar.CalendarScreen
import io.github.andru1001.centi.ui.edit.EditEventScreen
import io.github.andru1001.centi.ui.list.EventListScreen
import io.github.andru1001.centi.ui.settings.PermissionsScreen

object Routes {
    const val LIST = "lista"
    const val CALENDAR = "calendario"
    const val EDIT = "editar?eventId={eventId}"
    const val PERMISSIONS = "permisos"

    fun edit(eventId: Long = -1L) = "editar?eventId=$eventId"
}

@Composable
fun CentiNavHost(
    pendingEventId: Long?,
    onPendingEventConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isMainRoute = currentRoute == Routes.LIST || currentRoute == Routes.CALENDAR

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (isMainRoute) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.LIST,
                        onClick = { navigateToTab(navController, Routes.LIST) },
                        icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_upcoming)) },
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.CALENDAR,
                        onClick = { navigateToTab(navController, Routes.CALENDAR) },
                        icon = { Icon(painterResource(R.drawable.ic_notification), contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_calendar)) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (isMainRoute) {
                FloatingActionButton(onClick = { navController.navigate(Routes.edit()) }) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_event))
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.LIST,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.LIST) {
                EventListScreen(
                    onEditEvent = { navController.navigate(Routes.edit(it)) },
                    onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                )
            }
            composable(Routes.CALENDAR) {
                CalendarScreen(onEditEvent = { navController.navigate(Routes.edit(it)) })
            }
            composable(
                route = Routes.EDIT,
                arguments = listOf(
                    navArgument("eventId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                ),
            ) {
                EditEventScreen(onClose = { navController.popBackStack() })
            }
            composable(Routes.PERMISSIONS) {
                PermissionsScreen(onBack = { navController.popBackStack() })
            }
        }
    }

    LaunchedEffect(pendingEventId) {
        pendingEventId?.let {
            navController.navigate(Routes.edit(it))
            onPendingEventConsumed()
        }
    }
}

private fun navigateToTab(navController: androidx.navigation.NavController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
