@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.grades

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.R
import io.github.andru1001.centi.academic.CycleMath
import io.github.andru1001.centi.academic.GradeInput
import io.github.andru1001.centi.academic.GradeMath
import io.github.andru1001.centi.academic.GradeSimulation
import io.github.andru1001.centi.academic.PartsResult
import io.github.andru1001.centi.academic.SimEval
import io.github.andru1001.centi.data.ClassSession
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.GradePart
import io.github.andru1001.centi.data.PartsMode
import io.github.andru1001.centi.util.ValueOf
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.ui.components.AttachmentRow
import io.github.andru1001.centi.ui.components.TypeChip
import io.github.andru1001.centi.ui.schedule.CourseScheduleSection
import io.github.andru1001.centi.ui.schedule.SessionDialog
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.CourseColors
import io.github.andru1001.centi.ui.theme.LocalCentiColors
import io.github.andru1001.centi.util.ValueFormats
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun CourseDetailScreen(
    courseId: Long,
    onBack: () -> Unit,
    onEditEvent: (Long) -> Unit,
    onImportSchedule: () -> Unit = {},
    viewModel: CourseDetailViewModel = viewModel(
        key = "course-$courseId",
        factory = CourseDetailViewModel.factory(courseId),
    ),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var mergePicking by remember { mutableStateOf(false) }
    var mergeTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var adding by remember { mutableStateOf(false) }
    var sessionEditing by remember { mutableStateOf<ClassSession?>(null) }
    var sessionAdding by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val mergedMessage = stringResource(R.string.course_merge_done)
    val noAppMessage = stringResource(R.string.files_open_failed)
    val updatedMessage: (Int) -> String = { n -> context.resources.getQuantityString(R.plurals.schedule_dates_updated, n, n) }
    val pickSyllabus = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.attachSyllabus(uri) { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.flushPending() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.dropLive() }

    LaunchedEffect(ui.loaded, ui.course == null) {
        if (ui.loaded && ui.course == null) onBack()
    }
    val course = ui.course ?: return
    val dark = LocalCentiColors.current.dark
    val accent = CourseColors.of(course.colorIndex).accent(dark)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(course.shortName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { editing = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar curso")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.course_more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.course_merge)) },
                                enabled = ui.siblings.isNotEmpty(),
                                onClick = {
                                    menuOpen = false
                                    mergePicking = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.course_delete)) },
                                onClick = {
                                    menuOpen = false
                                    confirmDelete = true
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                val sim = ui.simulation
                if (sim == null) Summary(ui, accent) else SimulationCard(ui, sim, onClear = viewModel::clearSim, onExit = { viewModel.setSimulating(false) })
            }
            item {
                FilterChip(
                    selected = ui.simulation != null,
                    onClick = { viewModel.setSimulating(ui.simulation == null) },
                    label = { Text(stringResource(R.string.sim_chip)) },
                    enabled = ui.evaluations.isNotEmpty(),
                )
            }
            item {
                CourseScheduleSection(
                    sessions = ui.sessions,
                    recomputeCount = ui.recompute.size,
                    onAdd = { sessionAdding = true },
                    onEdit = { sessionEditing = it },
                    onDelete = { viewModel.deleteSession(it) },
                    onImport = onImportSchedule,
                    onRecompute = {
                        viewModel.applyRecompute { n ->
                            scope.launch { snackbarHostState.showSnackbar(updatedMessage(n)) }
                        }
                    },
                )
            }
            item {
                Text(
                    stringResource(R.string.syllabus_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp),
                )
                val syllabus = ui.syllabus
                if (syllabus != null) {
                    AttachmentRow(
                        displayName = syllabus.displayName,
                        mimeType = syllabus.mimeType,
                        sizeBytes = syllabus.sizeBytes,
                        file = viewModel.fileOf(syllabus),
                        onOpen = {
                            try {
                                context.startActivity(viewModel.openIntent(syllabus))
                            } catch (_: ActivityNotFoundException) {
                                scope.launch { snackbarHostState.showSnackbar(noAppMessage) }
                            }
                        },
                        onRemove = { viewModel.removeSyllabus(syllabus) },
                    )
                } else {
                    TextButton(onClick = { pickSyllabus.launch(arrayOf("application/pdf")) }) {
                        Text(stringResource(R.string.files_attach_syllabus))
                    }
                }
            }
            item {
                Text(
                    "Evaluaciones",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (ui.evaluations.isEmpty()) {
                item {
                    Text(
                        "Aún no hay evaluaciones con peso en %. Añade una o créalas desde Inicio con el botón +.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(ui.evaluations, key = { it.id }) { event ->
                EvaluationRow(
                    event = event,
                    week = event.week ?: ui.cycle?.let { CycleMath.weekOf(it.startEpochDay, it.weeks, event.dueDate) },
                    onOpen = { viewModel.flushPending { onEditEvent(event.id) } },
                    onWeight = { viewModel.typeWeight(event.id, it) },
                    onGrade = { viewModel.typeGrade(event.id, it) },
                    onClearGrade = { viewModel.clearGrade(event.id) },
                    simulating = ui.simulation != null,
                    simText = ui.simulation?.texts?.get(event.id).orEmpty(),
                    simError = ui.simulation?.errors?.contains(event.id) == true,
                    onSim = { viewModel.setSim(event.id, it) },
                    partResult = ui.partResults[event.id],
                )
                val simUi = ui.simulation
                if (simUi != null && ui.partResults.containsKey(event.id)) {
                    ui.parts[event.id].orEmpty().filter { it.score == null }.forEach { part ->
                        PartSimRow(
                            mode = event.partsMode,
                            part = part,
                            text = simUi.partTexts[part.id].orEmpty(),
                            error = simUi.partErrors.contains(part.id),
                            onChange = { viewModel.setSimPart(part.id, it) },
                        )
                    }
                }
                HorizontalDivider()
            }
            item {
                TextButton(onClick = { adding = true }, enabled = ui.cycle != null) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Añadir evaluación", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }

    if (sessionAdding) {
        SessionDialog(
            initialDay = 1, initialStart = 7 * 60, initialEnd = 9 * 60, initialRoom = "",
            title = stringResource(R.string.schedule_add_class),
            onDismiss = { sessionAdding = false },
            onSave = { day, start, end, room ->
                viewModel.saveSession(
                    ClassSession(courseId = course.id, dayOfWeek = day, startMinute = start, endMinute = end, room = room),
                )
                sessionAdding = false
            },
        )
    }
    sessionEditing?.let { s ->
        SessionDialog(
            initialDay = s.dayOfWeek, initialStart = s.startMinute, initialEnd = s.endMinute, initialRoom = s.room,
            title = stringResource(R.string.schedule_edit_class),
            onDismiss = { sessionEditing = null },
            onSave = { day, start, end, room ->
                viewModel.saveSession(s.copy(dayOfWeek = day, startMinute = start, endMinute = end, room = room))
                sessionEditing = null
            },
        )
    }

    if (editing) {
        CourseEditDialog(
            initial = course,
            cycleId = course.cycleId,
            suggestedColor = course.colorIndex,
            onDismiss = { editing = false },
            onSave = {
                viewModel.saveCourse(it)
                editing = false
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar el curso?") },
            text = { Text("Sus tareas quedarán sin curso.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteCourse(course) {}
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (mergePicking) {
        var picked by remember { mutableStateOf<Long?>(null) }
        AlertDialog(
            onDismissRequest = { mergePicking = false },
            title = { Text(stringResource(R.string.course_merge_pick)) },
            text = {
                Column {
                    ui.siblings.forEach { (c, n) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { picked = c.id }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = picked == c.id, onClick = { picked = c.id })
                            Column(Modifier.padding(start = 4.dp)) {
                                Text(c.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    pluralStringResource(R.plurals.course_n_tasks, n, n),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = picked != null,
                    onClick = {
                        val c = ui.siblings.firstOrNull { it.first.id == picked }?.first
                        if (c != null) mergeTarget = c.id to c.name
                        mergePicking = false
                    },
                ) { Text(stringResource(R.string.course_merge_action)) }
            },
            dismissButton = {
                TextButton(onClick = { mergePicking = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    mergeTarget?.let { (otherId, otherName) ->
        AlertDialog(
            onDismissRequest = { mergeTarget = null },
            title = { Text(stringResource(R.string.course_merge_confirm_title)) },
            text = { Text(stringResource(R.string.course_merge_confirm_text, otherName)) },
            confirmButton = {
                TextButton(onClick = {
                    mergeTarget = null
                    viewModel.merge(otherId) { n ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (n > 0) "$mergedMessage · ${updatedMessage(n)}" else mergedMessage,
                            )
                        }
                    }
                }) { Text(stringResource(R.string.course_merge_action)) }
            },
            dismissButton = {
                TextButton(onClick = { mergeTarget = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    val cycle = ui.cycle
    if (adding && cycle != null) {
        AddEvaluationDialog(
            weeks = cycle.weeks,
            defaultWeek = CycleMath.rawWeek(cycle.startEpochDay, ui.today).coerceIn(1, cycle.weeks),
            startEpochDay = cycle.startEpochDay,
            today = ui.today,
            onDismiss = { adding = false },
            onAdd = { type, title, week, weight, grade, done ->
                viewModel.addEvaluation(type, title, week, weight, grade, done)
                adding = false
            },
        )
    }
}

@Composable
private fun Summary(ui: CourseDetailUi, accent: androidx.compose.ui.graphics.Color) {
    val g = ui.grades ?: return
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        ui.course?.name.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${ui.course?.credits ?: 0} créditos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    if (g.evaluatedWeight > 0.0) GradeMath.format2(g.accumulated) else "–",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
            ui.line?.let {
                Text(boldPart(it), style = MaterialTheme.typography.bodyMedium)
            }
            val final = g.final
            val rounded = g.rounded
            if (final != null && rounded != null) {
                Text(
                    "${GradeMath.format2(final)} → $rounded · ${if (g.passed == true) "Aprobado" else "Desaprobado"}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            ui.warning?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SimulationCard(ui: CourseDetailUi, sim: SimulationUi, onClear: () -> Unit, onExit: () -> Unit) {
    val tertiary = MaterialTheme.colorScheme.tertiary
    val density = LocalDensity.current
    val g = sim.grades
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .drawBehind {
                val stroke = with(density) { 1.5.dp.toPx() }
                drawRoundRect(
                    color = tertiary,
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                )
            }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(R.string.sim_label),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
        Text(ui.course?.name.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        val final = g.final
        val rounded = g.rounded
        if (final != null && rounded != null) {
            val passed = g.passed == true
            Text(
                stringResource(
                    R.string.sim_final, GradeMath.format2(final), rounded,
                    stringResource(if (passed) R.string.sim_passed else R.string.sim_failed),
                ),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = if (passed) tertiary else MaterialTheme.colorScheme.error,
            )
        } else {
            Text(stringResource(R.string.sim_missing), style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            stringResource(R.string.sim_average, sim.average?.let { GradeMath.format2(it) } ?: "—"),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(R.string.sim_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onClear) { Text(stringResource(R.string.sim_clear)) }
            TextButton(onClick = onExit) { Text(stringResource(R.string.sim_exit)) }
        }
    }
}

@Composable
private fun LiveNumberField(
    fieldKey: String,
    initial: String,
    suffix: String?,
    placeholder: String?,
    allowBlank: Boolean,
    isValid: (String) -> Boolean,
    onType: (String) -> Unit,
    onCommit: (String) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable(fieldKey) { mutableStateOf(initial) }
    var focused by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    LaunchedEffect(initial) {
        if (!focused) {
            text = initial
            error = false
        }
    }
    fun commit() {
        when {
            text.isBlank() && allowBlank -> onCommit(text)
            text.isNotBlank() && isValid(text) -> onCommit(text)
            else -> text = initial
        }
        error = false
    }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            error = it.isNotBlank() && !isValid(it)
            onType(it)
        },
        isError = error,
        singleLine = true,
        suffix = suffix?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it) } },
        textStyle = MaterialTheme.typography.bodyMedium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = modifier
            .width(84.dp)
            .semantics { contentDescription = description }
            .onFocusChanged {
                if (focused && !it.isFocused) commit()
                focused = it.isFocused
            },
    )
}

@Composable
private fun EvaluationRow(
    event: Event,
    week: Int?,
    onOpen: () -> Unit,
    onWeight: (String) -> Unit,
    onGrade: (String) -> Unit,
    onClearGrade: () -> Unit,
    simulating: Boolean = false,
    simText: String = "",
    simError: Boolean = false,
    onSim: (String) -> Unit = {},
    partResult: PartsResult? = null,
) {
    val simRow = simulating && event.grade == null
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (simRow) Modifier.background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f), RoundedCornerShape(10.dp)) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f).clickable(onClick = onOpen), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TypeChip(event.type)
                Text(
                    event.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val sub = listOfNotNull(
                week?.let { "Sem. $it" },
                if (event.valueKind == ValueKind.PERCENT && !ValueOf.isTotal(event.valueOf)) ValueOf.normalize(event.valueOf) else null,
                if (event.isDone) null else "pendiente",
            ).joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (simulating) {

            Text(
                "${ValueFormats.number(event.value ?: 0.0)}%",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            if (event.grade != null) {
                Text(
                    ValueFormats.number(event.grade),
                    modifier = Modifier.width(84.dp).padding(start = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                )
            } else if (partResult != null) {
                PartsGradeCell(partResult, Modifier.width(96.dp).padding(start = 12.dp))
            } else {
                val tertiary = MaterialTheme.colorScheme.tertiary
                val simDescription = stringResource(R.string.sim_field_desc)
                OutlinedTextField(
                    value = simText,
                    onValueChange = onSim,
                    isError = simError,
                    singleLine = true,
                    prefix = { Text("≈", color = tertiary) },
                    placeholder = { Text("¿?") },
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tertiary,
                        unfocusedBorderColor = tertiary.copy(alpha = 0.6f),
                        cursorColor = tertiary,
                        focusedTextColor = tertiary,
                        unfocusedTextColor = tertiary,
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    modifier = Modifier.width(96.dp).semantics { contentDescription = simDescription },
                )
            }
        } else {
            LiveNumberField(
                fieldKey = "w${event.id}",
                initial = ValueFormats.number(event.value ?: 0.0),
                suffix = "%",
                placeholder = null,
                allowBlank = false,
                isValid = { GradeInput.parseWeight(it) != null },
                onType = onWeight,
                onCommit = onWeight,
                description = "Peso",
            )
            if (partResult != null) {
                PartsGradeCell(partResult, Modifier.width(84.dp))
            } else LiveNumberField(
                fieldKey = "g${event.id}",
                initial = event.grade?.let { ValueFormats.number(it) } ?: "",
                suffix = null,
                placeholder = "—",
                allowBlank = true,
                isValid = { GradeInput.parse(it) != null },
                onType = onGrade,
                onCommit = { t -> if (t.isBlank()) onClearGrade() else onGrade(t) },
                description = "Nota",
            )
        }
    }
}

@Composable
private fun PartsGradeCell(result: PartsResult, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            result.partial?.let { GradeMath.format1(it) } ?: "—",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
        )
        if (result.pending.isNotEmpty()) {
            Text(
                "${GradeMath.format1(result.fraction * 100)} %",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PartSimRow(
    mode: PartsMode,
    part: GradePart,
    text: String,
    error: Boolean,
    onChange: (String) -> Unit,
) {
    val tertiary = MaterialTheme.colorScheme.tertiary
    val description = stringResource(R.string.parts_sim_desc)
    val label = if (mode == PartsMode.POINTS) {
        "${part.name} (/${GradeMath.format1(part.weight)})"
    } else {
        "${part.name} (${GradeMath.format1(part.weight)} %)"
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = text,
            onValueChange = onChange,
            isError = error,
            singleLine = true,
            prefix = { Text("≈", color = tertiary) },
            placeholder = { Text("¿?") },
            textStyle = MaterialTheme.typography.bodyMedium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = tertiary,
                unfocusedBorderColor = tertiary.copy(alpha = 0.6f),
                cursorColor = tertiary,
                focusedTextColor = tertiary,
                unfocusedTextColor = tertiary,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            modifier = Modifier.width(96.dp).semantics { contentDescription = description },
        )
    }
}

@Composable
private fun AddEvaluationDialog(
    weeks: Int,
    defaultWeek: Int,
    startEpochDay: Long,
    today: LocalDate,
    onDismiss: () -> Unit,
    onAdd: (EventType, String, Int, Double, Double?, Boolean) -> Unit,
) {
    var type by remember { mutableStateOf(EventType.EE) }
    var title by remember { mutableStateOf("") }
    var weekText by remember { mutableStateOf(defaultWeek.toString()) }
    var weightText by remember { mutableStateOf("") }
    var gradeText by remember { mutableStateOf("") }
    var doneTouched by remember { mutableStateOf(false) }
    var doneChecked by remember { mutableStateOf(false) }

    val week = weekText.toIntOrNull()?.takeIf { it in 1..weeks }
    val weight = GradeInput.parseWeight(weightText)
    val gradeOk = gradeText.isBlank() || GradeInput.parse(gradeText) != null
    val past = week != null && CycleMath.fridayOfWeek(startEpochDay, week).isBefore(today)
    val done = if (doneTouched) doneChecked else past
    val valid = week != null && weight != null && gradeOk

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir evaluación") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EventType.academic.forEach { t ->
                        FilterChip(selected = t == type, onClick = { type = t }, label = { Text(t.abbr) })
                    }
                }
                Text(type.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    placeholder = { Text(type.label) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weekText,
                        onValueChange = { weekText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Semana") },
                        isError = week == null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it },
                        label = { Text("Peso") },
                        suffix = { Text("%") },
                        isError = weightText.isNotBlank() && weight == null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = gradeText,
                    onValueChange = { gradeText = it },
                    label = { Text("Nota (opcional)") },
                    isError = !gradeOk,
                    supportingText = { if (!gradeOk) Text(stringResource(R.string.grade_invalid)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth().clickable {
                        doneTouched = true
                        doneChecked = !done
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = done, onCheckedChange = {
                        doneTouched = true
                        doneChecked = it
                    })
                    Text("Ya pasó (marcar como hecha)")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onAdd(type, title.trim(), week!!, weight!!, if (gradeText.isBlank()) null else GradeInput.parse(gradeText), done)
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun previewEvent(id: Long, type: EventType, title: String, w: Double, g: Double?, done: Boolean) = Event(
    id = id, title = title, type = type, dueDateEpochDay = 20700L + id, dueMinuteOfDay = 0, notes = "",
    valueKind = ValueKind.PERCENT, value = w, valueOf = "de la nota", createdAt = 0L, week = id.toInt() * 3,
    status = if (done) io.github.andru1001.centi.data.EventStatus.DONE else io.github.andru1001.centi.data.EventStatus.PENDING,
    grade = g,
)

@Composable
private fun PreviewRows() {
    Column(Modifier.padding(16.dp)) {
        EvaluationRow(previewEvent(1, EventType.EE, "Examen escrito 1", 20.0, 14.5, true), 3, {}, {}, {}, {})
        EvaluationRow(previewEvent(2, EventType.PR, "Práctica en laboratorio 2", 5.0, null, false), 6, {}, {}, {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun RowsPreview() { CentiTheme { PreviewRows() } }

@Preview(showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun RowsDarkPreview() { CentiTheme(darkTheme = true) { PreviewRows() } }

@Composable
private fun PreviewSimulation() {
    val grades = GradeSimulation.course(listOf(SimEval(1, 40.0, 12.0, null), SimEval(2, 60.0, null, 15.0)))
    val sim = SimulationUi(grades, 14.5, 0, mapOf(2L to "15"), emptySet())
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SimulationCard(CourseDetailUi(loaded = true), sim, {}, {})
        EvaluationRow(previewEvent(2, EventType.EE, "Examen final", 60.0, null, false), 12, {}, {}, {}, {}, true, "15", false, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun SimulationPreview() { CentiTheme { PreviewSimulation() } }

@Preview(showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun SimulationDarkPreview() { CentiTheme(darkTheme = true) { PreviewSimulation() } }
