@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.andru1001.centi.ui.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.R
import io.github.andru1001.centi.centi.CentiBubble
import io.github.andru1001.centi.centi.CentiMessage
import io.github.andru1001.centi.centi.AnimatedCenti
import io.github.andru1001.centi.centi.CentiMode
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.ui.components.ColorPicker
import io.github.andru1001.centi.ui.components.LocalTaskCompletion
import io.github.andru1001.centi.ui.components.TypeChip
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.CourseColors
import io.github.andru1001.centi.ui.theme.LocalCentiColors
import io.github.andru1001.centi.schedule.ScheduleFormats
import io.github.andru1001.centi.util.DateFormats
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class ImportActions(
    val onBack: () -> Unit = {},
    val onOcr: () -> Unit = {},
    val onManual: () -> Unit = {},
    val onCourseName: (String) -> Unit = {},
    val onShortName: (String) -> Unit = {},
    val onCredits: (Int) -> Unit = {},
    val onColor: (Int) -> Unit = {},
    val onCycle: (Long) -> Unit = {},
    val onTarget: (Long?) -> Unit = {},
    val onInclude: (Int, Boolean) -> Unit = { _, _ -> },
    val onEditRow: (Int, String, EventType, Int?, Double) -> Unit = { _, _, _, _, _ -> },
    val onDate: (Int, LocalDate) -> Unit = { _, _ -> },
    val onCreate: () -> Unit = {},
)

@Composable
fun ImportSyllabusScreen(
    onClose: () -> Unit,
    onManual: () -> Unit,
    onDone: (Int, Boolean) -> Unit,
    viewModel: ImportSyllabusViewModel = viewModel(factory = ImportSyllabusViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) onClose() else viewModel.onPicked(uri)
    }
    LaunchedEffect(Unit) {
        if (viewModel.shouldLaunchPicker()) launcher.launch(arrayOf("application/pdf"))
    }

    ImportSyllabusContent(
        ui = ui,
        actions = ImportActions(
            onBack = onClose,
            onOcr = viewModel::retryWithOcr,
            onManual = onManual,
            onCourseName = viewModel::setCourseName,
            onShortName = viewModel::setShortName,
            onCredits = viewModel::setCredits,
            onColor = viewModel::setColor,
            onCycle = viewModel::selectCycle,
            onTarget = viewModel::selectTarget,
            onInclude = viewModel::setInclude,
            onEditRow = viewModel::editRow,
            onDate = viewModel::setDate,
            onCreate = { viewModel.create(onDone) },
        ),
    )
}

@Composable
fun ImportSyllabusContent(ui: ImportUi, actions: ImportActions) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
        bottomBar = {
            if (ui.status == ImportStatus.REVIEW) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Button(
                        onClick = actions.onCreate,
                        enabled = ui.canCreate,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        Text(
                            if (ui.createCount == 1) "Crear 1 tarea" else "Crear ${ui.createCount} tareas",
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (ui.status) {
                ImportStatus.PICKING -> Unit
                ImportStatus.READING -> Message(
                    baseMode = CentiMode.WALK,
                    title = "Leyendo el sílabo…",
                    text = if (ui.usedOcr) "Estoy usando OCR, puede tardar un poco." else "",
                ) {}
                ImportStatus.NO_TABLE -> Message(
                    title = "No encontré la tabla de evaluación en este PDF.",
                    text = "",
                ) {
                    if (!ui.usedOcr) {
                        Button(onClick = actions.onOcr) { Text("Intentar con OCR") }
                    }
                    OutlinedButton(onClick = actions.onManual) { Text("Crear tareas a mano") }
                }
                ImportStatus.ERROR -> Message(title = ui.errorMessage, text = "") {
                    if (!ui.usedOcr && ui.errorMessage.startsWith("No pude")) {
                        Button(onClick = actions.onOcr) { Text("Intentar con OCR") }
                    }
                    OutlinedButton(onClick = actions.onBack) { Text(stringResource(R.string.back)) }
                }
                ImportStatus.REVIEW -> Review(ui, actions)
            }
        }
    }
}

@Composable
private fun Message(baseMode: CentiMode = CentiMode.IDLE, title: String, text: String, buttons: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedCenti(width = 160.dp, baseMode = baseMode)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (text.isNotEmpty()) {
            Text(
                text, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
        }
        buttons()
    }
}

private fun weightText(w: Double): String =
    if (w % 1.0 == 0.0) "${w.toInt()}%" else "${"%.1f".format(java.util.Locale.ROOT, w).replace('.', ',')}%"

@Composable
private fun Review(ui: ImportUi, actions: ImportActions) {
    var editing by remember { mutableStateOf<Int?>(null) }
    var pickingDate by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = if (ui.rows.size == 1) "Encontré 1 evaluación" else "Encontré ${ui.rows.size} evaluaciones",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (ui.code.isNotEmpty()) "Sílabo ${ui.code} · revisa y crea las tareas de una vez"
                    else "Revisa y crea las tareas de una vez",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (ui.cycles.size > 1) CycleSelector(ui, actions.onCycle)
                Gap(12)
                CourseCard(ui, actions)
                if (ui.duplicates > 0) {
                    Gap(12)
                    Text(
                        text = "Este curso ya tiene ${ui.duplicates} " +
                            (if (ui.duplicates == 1) "tarea" else "tareas") +
                            " de este sílabo. Las dejé desmarcadas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(12.dp),
                    )
                }
                if (kotlin.math.abs(ui.weightSum - 100.0) > 0.001) {
                    Gap(12)
                    Text(
                        text = "Los pesos suman ${weightText(ui.weightSum)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Gap(8)
            }
        }
        itemsIndexed(ui.rows) { index, row ->
            RowItem(
                row = row,
                dark = LocalCentiColors.current.dark,
                accent = CourseColors.of(ui.colorIndex).accent(LocalCentiColors.current.dark),
                onInclude = { actions.onInclude(index, it) },
                onClick = { editing = index },
                onPickDate = { pickingDate = index },
            )
            HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedCenti(width = 64.dp)
                CentiBubble(
                    message = CentiMessage(
                        "IMPORT",
                        if (ui.hasSchedule) {
                            "Las fechas son la 1.ª clase de cada semana según tu horario. Si el profe confirma el día, lo cambias en la tarea."
                        } else {
                            "Las fechas son el viernes de cada semana. Importa tu horario para afinarlas, o confirma el día en cada tarea."
                        },
                    ),
                    onNext = {},
                    onHide = {},
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    editing?.let { index ->
        ui.rows.getOrNull(index)?.let { row ->
            RowEditDialog(
                row = row,
                onDismiss = { editing = null },
                onSave = { title, type, week, weight ->
                    actions.onEditRow(index, title, type, week, weight)
                    editing = null
                },
                onPickDate = {
                    editing = null
                    pickingDate = index
                },
            )
        }
    }
    pickingDate?.let { index ->
        val current = ui.rows.getOrNull(index)?.date ?: LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = current.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        actions.onDate(index, Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    pickingDate = null
                }) { Text(stringResource(R.string.action_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun Gap(dp: Int) = androidx.compose.foundation.layout.Spacer(Modifier.size(dp.dp))

@Composable
private fun CycleSelector(ui: ImportUi, onCycle: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text("Ciclo ${ui.cycle?.name.orEmpty()} ▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ui.cycles.forEach { c ->
                DropdownMenuItem(
                    text = { Text(c.name) },
                    onClick = {
                        open = false
                        onCycle(c.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun TargetSelector(ui: ImportUi, onTarget: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = ui.courses.firstOrNull { it.id == ui.existingCourseId }
    val ordered = ui.courses.sortedByDescending { it.id == ui.suggestedCourseId }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = current?.name ?: stringResource(R.string.import_target_new),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.import_target)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.import_target_new)) },
                onClick = {
                    open = false
                    onTarget(null)
                },
            )
            ordered.forEach { c ->
                DropdownMenuItem(
                    text = {
                        Text(
                            if (c.id == ui.suggestedCourseId) stringResource(R.string.import_target_suggested, c.name) else c.name,
                        )
                    },
                    onClick = {
                        open = false
                        onTarget(c.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun CourseCard(ui: ImportUi, actions: ImportActions) {
    val dark = LocalCentiColors.current.dark
    val accent = CourseColors.of(ui.colorIndex).accent(dark)
    val isNew = ui.existingCourseId == null
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(16.dp).clip(CircleShape).background(accent))
                OutlinedTextField(
                    value = ui.courseName,
                    onValueChange = actions.onCourseName,
                    label = { Text(stringResource(R.string.course_name)) },
                    isError = ui.courseName.isBlank(),
                    modifier = Modifier.weight(1f),
                )
            }
            TargetSelector(ui, actions.onTarget)
            Text(
                text = stringResource(if (isNew) R.string.import_target_new_hint else R.string.import_target_existing_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ColorPicker(selected = ui.colorIndex, onSelect = actions.onColor)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = ui.shortName,
                    onValueChange = actions.onShortName,
                    label = { Text(stringResource(R.string.course_short)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.course_credits), style = MaterialTheme.typography.labelSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { actions.onCredits(ui.credits - 1) }, enabled = ui.credits > 1) { Text("−") }
                        Text("${ui.credits}", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { actions.onCredits(ui.credits + 1) }, enabled = ui.credits < 10) { Text("+") }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowItem(
    row: ImportRow,
    dark: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onInclude: (Boolean) -> Unit,
    onClick: () -> Unit,
    onPickDate: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = row.include, onCheckedChange = onInclude, enabled = row.date != null)
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    row.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TypeChip(row.type, text = row.type.badge)
            }
            val date = row.date
            if (date == null) {
                Text(
                    "Sin semana: elige la fecha",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onPickDate),
                )
            } else {
                val parts = listOfNotNull(
                    row.week?.let { "Sem. $it" },
                    DateFormats.chipDate(date),
                    row.modality.ifBlank { null },
                )
                Text(
                    parts.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (row.duplicate) {
                Text(
                    "Ya existe",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Text(
            weightText(row.weight),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp),
        )
    }
}

@Composable
private fun RowEditDialog(
    row: ImportRow,
    onDismiss: () -> Unit,
    onSave: (String, EventType, Int?, Double) -> Unit,
    onPickDate: () -> Unit,
) {
    var title by remember { mutableStateOf(row.title) }
    var type by remember { mutableStateOf(row.type) }
    var weekText by remember { mutableStateOf(row.week?.toString().orEmpty()) }
    var weightText by remember { mutableStateOf(weightField(row.weight)) }
    val week = weekText.toIntOrNull()?.takeIf { it in 1..40 }
    val weight = weightText.replace(',', '.').toDoubleOrNull()
    val valid = title.isNotBlank() && weight != null && weight in 0.0..100.0 && (weekText.isEmpty() || week != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar evaluación") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it }, singleLine = true,
                    label = { Text("Título") }, modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EventType.academic.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.abbr) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = weekText,
                        onValueChange = { weekText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Semana") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) },
                        label = { Text("Peso %") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                row.date?.let {
                    Text(
                        "Fecha: ${DateFormats.chipDate(it)}" +
                            (if (row.minute != 23 * 60 + 59) " · ${ScheduleFormats.time(row.minute)}" else "") +
                            if (row.estimated) " (estimada)" else "",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TextButton(onClick = onPickDate) { Text("Elegir otra fecha") }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(title, type, week, weight ?: row.weight) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun weightField(w: Double): String =
    if (w % 1.0 == 0.0) w.toInt().toString() else w.toString()

private val previewUi = ImportUi(
    status = ImportStatus.REVIEW,
    code = "710090",
    courseName = "Tecnología de los materiales",
    shortName = "Tec. materiales",
    credits = 3,
    colorIndex = 0,
    cycleId = 1,
    cycles = listOf(Cycle(1, "2026-2", 20689, 16, true)),
    rows = listOf(
        ImportRow(true, 1, "Práctica en laboratorio 1", EventType.LB, 3, LocalDate.of(2026, 9, 11), 5.0, "grupal", false),
        ImportRow(true, 2, "Examen Escrito 1", EventType.EE, 6, LocalDate.of(2026, 10, 2), 20.0, "individual", false),
        ImportRow(false, 3, "Trabajo de investigación", EventType.TI, null, null, 20.0, "grupal", false),
        ImportRow(false, 4, "Examen Escrito 2", EventType.EE, 11, LocalDate.of(2026, 11, 6), 20.0, "individual", true),
    ),
    duplicates = 1,
)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun ImportReviewPreviewLight() {
    CentiTheme(darkTheme = false) { ImportSyllabusContent(previewUi, actions = ImportActions()) }
}

@Preview(showBackground = true, heightDp = 900, backgroundColor = 0xFF141218)
@Composable
private fun ImportReviewPreviewDark() {
    CentiTheme(darkTheme = true) { ImportSyllabusContent(previewUi, actions = ImportActions()) }
}

@Preview(showBackground = true)
@Composable
private fun ImportNoTablePreview() {
    CentiTheme { ImportSyllabusContent(ImportUi(status = ImportStatus.NO_TABLE), actions = ImportActions()) }
}
