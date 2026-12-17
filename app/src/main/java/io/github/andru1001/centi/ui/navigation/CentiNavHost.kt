@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.R
import io.github.andru1001.centi.ui.all.AllTasksScreen
import io.github.andru1001.centi.ui.calendar.CalendarScreen
import io.github.andru1001.centi.ui.edit.EditEventScreen
import io.github.andru1001.centi.ui.components.LocalTaskCompletion
import io.github.andru1001.centi.ui.components.TaskCompletionHost
import io.github.andru1001.centi.ui.deck.DeckScreen
import io.github.andru1001.centi.ui.grades.CourseDetailScreen
import io.github.andru1001.centi.ui.importer.ImportSyllabusScreen
import io.github.andru1001.centi.ui.schedule.ImportScheduleScreen
import io.github.andru1001.centi.ui.grades.GradesScreen
import io.github.andru1001.centi.ui.components.GradeDialog
import io.github.andru1001.centi.ui.components.PartsGradeDialog
import io.github.andru1001.centi.ui.settings.SettingsScreen
import io.github.andru1001.centi.ui.tasks.CompletionViewModel

object Routes {
    const val DECK = "inicio"
    const val ALL = "todas"
    const val CALENDAR = "calendario"
    const val GRADES = "notas"
    const val COURSE = "curso/{courseId}"
    const val IMPORT = "importar"
    const val IMPORT_SCHEDULE = "horario/importar"
    const val EDIT = "editar?eventId={eventId}&pick={pick}"
    const val SETTINGS = "ajustes"

    fun course(courseId: Long) = "curso/$courseId"
    fun edit(eventId: Long = -1L, pick: String = "") = "editar?eventId=$eventId&pick=$pick"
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
    val isMainRoute = currentRoute == Routes.DECK || currentRoute == Routes.ALL ||
        currentRoute == Routes.CALENDAR || currentRoute == Routes.GRADES

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val completionVm: CompletionViewModel = viewModel(factory = CompletionViewModel.Factory)
    val completionHost = remember(snackbarHostState, scope, completionVm) {
        TaskCompletionHost(snackbarHostState, scope, completionVm)
    }
    val gradePrompt by completionVm.gradePrompt.collectAsStateWithLifecycle()

    CompositionLocalProvider(LocalTaskCompletion provides completionHost) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (isMainRoute) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.DECK,
                        onClick = { navigateToTab(navController, Routes.DECK) },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_deck)) },
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.ALL,
                        onClick = { navigateToTab(navController, Routes.ALL) },
                        icon = { Icon(painterResource(R.drawable.ic_grid), contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_all)) },
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.CALENDAR,
                        onClick = { navigateToTab(navController, Routes.CALENDAR) },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_calendar)) },
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.GRADES,
                        onClick = { navigateToTab(navController, Routes.GRADES) },
                        icon = { Icon(painterResource(R.drawable.ic_grades), contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_grades)) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (isMainRoute) {
                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    FloatingActionButton(
                        onClick = { menuOpen = true },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_event))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fab_new)) },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                navController.navigate(Routes.edit())
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fab_import)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_syllabus), contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                navController.navigate(Routes.IMPORT)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fab_schedule)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_schedule), contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                navController.navigate(Routes.IMPORT_SCHEDULE)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fab_photo)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_image), contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                navController.navigate(Routes.edit(pick = "photo"))
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DECK,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.DECK) {
                DeckScreen(
                    onEditEvent = { navController.navigate(Routes.edit(it)) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }
            composable(Routes.ALL) {
                AllTasksScreen(onEditEvent = { navController.navigate(Routes.edit(it)) })
            }
            composable(Routes.CALENDAR) {
                CalendarScreen(onEditEvent = { navController.navigate(Routes.edit(it)) })
            }
            composable(Routes.GRADES) {
                GradesScreen(onOpenCourse = { navController.navigate(Routes.course(it)) })
            }
            composable(
                route = Routes.COURSE,
                arguments = listOf(navArgument("courseId") { type = NavType.LongType }),
            ) { entry ->
                CourseDetailScreen(
                    courseId = entry.arguments?.getLong("courseId") ?: -1L,
                    onBack = { navController.popBackStack() },
                    onEditEvent = { navController.navigate(Routes.edit(it)) },
                    onImportSchedule = { navController.navigate(Routes.IMPORT_SCHEDULE) },
                )
            }
            composable(Routes.IMPORT_SCHEDULE) {
                ImportScheduleScreen(
                    onClose = { navController.popBackStack() },
                    onManual = {
                        navController.popBackStack()
                        navigateToTab(navController, Routes.GRADES)
                    },
                    onDone = { updated ->
                        navController.popBackStack()
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                if (updated > 0) {
                                    context.resources.getQuantityString(R.plurals.schedule_saved_updated, updated, updated)
                                } else {
                                    context.getString(R.string.schedule_saved)
                                },
                            )
                        }
                    },
                )
            }
            composable(Routes.IMPORT) {
                ImportSyllabusScreen(
                    onClose = { navController.popBackStack() },
                    onManual = {
                        navController.popBackStack()
                        navController.navigate(Routes.edit())
                    },
                    onDone = { count, pdfSaved ->
                        navController.popBackStack()
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val created = if (count == 1) "1 tarea creada" else "$count tareas creadas"
                            snackbarHostState.showSnackbar(
                                if (pdfSaved) created else context.getString(R.string.tasks_created_no_pdf, created),
                            )
                        }
                    },
                )
            }
            composable(
                route = Routes.EDIT,
                arguments = listOf(
                    navArgument("eventId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("pick") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) {
                EditEventScreen(
                    onClose = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
    }

    gradePrompt?.let { event ->
        val parts by remember(event.id) { completionVm.parts(event.id) }.collectAsStateWithLifecycle(initialValue = null)
        val loadedParts = parts
        if (loadedParts != null) {
            if (loadedParts.isEmpty()) {
                GradeDialog(
                    event = event,
                    onSave = { grade ->
                        completionVm.setGrade(event.id, grade)
                        completionVm.gradePrompt.value = null
                    },
                    onLater = { completionVm.gradePrompt.value = null },
                )
            } else {
                PartsGradeDialog(
                    event = event,
                    parts = loadedParts,
                    onSave = { scores ->
                        completionVm.setPartScores(event.id, scores)
                        completionVm.gradePrompt.value = null
                    },
                    onLater = { completionVm.gradePrompt.value = null },
                )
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
