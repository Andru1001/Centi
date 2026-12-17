@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.andru1001.centi.ui.schedule

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.R
import io.github.andru1001.centi.centi.AnimatedCenti
import io.github.andru1001.centi.centi.CentiMode
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.schedule.ScheduleFormats
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.CourseColors
import io.github.andru1001.centi.ui.theme.LocalCentiColors

class ScheduleActions(
    val onBack: () -> Unit,
    val onPickOther: () -> Unit,
    val onManual: () -> Unit,
    val onTarget: (Int, Target) -> Unit,
    val onNewName: (Int, String) -> Unit,
    val onEditSession: (Int, Int, SessionDraft) -> Unit,
    val onRemoveSession: (Int, Int) -> Unit,
    val onRecompute: (Boolean) -> Unit,
    val onSave: () -> Unit,
)

@Composable
fun ImportScheduleScreen(
    onClose: () -> Unit,
    onManual: () -> Unit,
    onDone: (updated: Int) -> Unit,
    viewModel: ImportScheduleViewModel = viewModel(factory = ImportScheduleViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) onClose() else viewModel.onPicked(uri)
    }
    LaunchedEffect(Unit) {
        if (viewModel.shouldLaunchPicker()) launcher.launch(arrayOf("image/*", "application/pdf"))
    }
    ImportScheduleContent(
        ui = ui,
        actions = ScheduleActions(
            onBack = onClose,
            onPickOther = {
                viewModel.pickAgain()
                launcher.launch(arrayOf("image/*", "application/pdf"))
            },
            onManual = onManual,
            onTarget = viewModel::setTarget,
            onNewName = viewModel::setNewName,
            onEditSession = viewModel::editSession,
            onRemoveSession = viewModel::removeSession,
            onRecompute = viewModel::setRecompute,
            onSave = { viewModel.save(onDone) },
        ),
    )
}

@Composable
fun ImportScheduleContent(ui: ScheduleImportUi, actions: ScheduleActions) {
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
            if (ui.status == ScheduleStatus.REVIEW) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        if (ui.recomputeCount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = ui.recompute, onCheckedChange = actions.onRecompute)
                                Text(
                                    pluralStringResource(R.plurals.schedule_recompute_check, ui.recomputeCount, ui.recomputeCount),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        Button(onClick = actions.onSave, enabled = ui.canSave, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.schedule_save), modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (ui.status) {
                ScheduleStatus.PICKING -> Unit
                ScheduleStatus.READING -> Message(
                    title = stringResource(R.string.schedule_reading),
                    baseMode = CentiMode.WALK,
                ) {}
                ScheduleStatus.NO_HEADER -> Message(stringResource(R.string.schedule_no_header)) { Buttons(actions) }
                ScheduleStatus.NO_BLOCKS -> Message(stringResource(R.string.schedule_no_blocks)) { Buttons(actions) }
                ScheduleStatus.ERROR -> Message(stringResource(R.string.schedule_error)) { Buttons(actions) }
                ScheduleStatus.REVIEW -> Review(ui, actions)
            }
        }
    }
}

@Composable
private fun Buttons(actions: ScheduleActions) {
    Button(onClick = actions.onPickOther) { Text(stringResource(R.string.schedule_pick_other)) }
    OutlinedButton(onClick = actions.onManual) { Text(stringResource(R.string.schedule_add_manual)) }
}

@Composable
private fun Message(title: String, baseMode: CentiMode = CentiMode.IDLE, buttons: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedCenti(width = 160.dp, baseMode = baseMode)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        buttons()
    }
}

@Composable
private fun Review(ui: ScheduleImportUi, actions: ScheduleActions) {
    var editing by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(
                    stringResource(
                        R.string.schedule_found,
                        pluralStringResource(R.plurals.schedule_n_classes, ui.classCount, ui.classCount),
                        pluralStringResource(R.plurals.schedule_n_courses, ui.courseCount, ui.courseCount),
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.schedule_review_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(ui.groups, key = { i, g -> "$i-${g.key}" }) { index, group ->
            GroupCard(
                group = group,
                courses = ui.courses,
                onTarget = { actions.onTarget(index, it) },
                onNewName = { actions.onNewName(index, it) },
                onSession = { editing = index to it },
            )
        }
    }

    editing?.let { (gi, si) ->
        val s = ui.groups.getOrNull(gi)?.sessions?.getOrNull(si)
        if (s != null) {
            SessionDialog(
                initialDay = s.dayOfWeek, initialStart = s.start, initialEnd = s.end, initialRoom = s.room,
                title = stringResource(R.string.schedule_edit_class),
                onDismiss = { editing = null },
                onSave = { day, start, end, room ->
                    actions.onEditSession(gi, si, SessionDraft(day, start, end, room, timeEstimated = false))
                    editing = null
                },
                onDelete = {
                    actions.onRemoveSession(gi, si)
                    editing = null
                },
            )
        }
    }
}

@Composable
private fun GroupCard(
    group: GroupUi,
    courses: List<Course>,
    onTarget: (Target) -> Unit,
    onNewName: (String) -> Unit,
    onSession: (Int) -> Unit,
) {
    val dark = LocalCentiColors.current.dark
    var menu by remember { mutableStateOf(false) }
    val target = group.target
    val selected = (target as? Target.Existing)?.let { t -> courses.firstOrNull { it.id == t.courseId } }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                group.rawName.ifBlank { stringResource(R.string.schedule_no_name) },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box {
                OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                    if (selected != null) {
                        Box(
                            Modifier.size(10.dp).background(CourseColors.of(selected.colorIndex).accent(dark), CircleShape),
                        )
                        Text(
                            selected.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                    } else {
                        Text(
                            stringResource(
                                if (target == Target.Skip) R.string.schedule_skip else R.string.schedule_new_course,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    courses.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Box(Modifier.size(10.dp).background(CourseColors.of(c.colorIndex).accent(dark), CircleShape))
                            },
                            onClick = {
                                menu = false
                                onTarget(Target.Existing(c.id))
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.schedule_new_course)) },
                        onClick = {
                            menu = false
                            onTarget(Target.New)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.schedule_skip)) },
                        onClick = {
                            menu = false
                            onTarget(Target.Skip)
                        },
                    )
                }
            }
            if (target == Target.New) {
                OutlinedTextField(
                    value = group.newName,
                    onValueChange = onNewName,
                    label = { Text(stringResource(R.string.course_name)) },
                    isError = group.newName.isBlank(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (target != Target.Skip) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    group.sessions.forEachIndexed { i, s ->
                        SuggestionChip(
                            onClick = { onSession(i) },
                            label = {
                                Text(ScheduleFormats.session(s.dayOfWeek, s.start, s.end, s.room))
                            },
                        )
                        if (s.timeEstimated) {
                            Text(
                                stringResource(R.string.schedule_time_approx),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                        }
                    }
                }
                if (group.replacing > 0) {
                    Text(
                        pluralStringResource(R.plurals.schedule_replaces, group.replacing, group.replacing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun previewUi() = ScheduleImportUi(
    status = ScheduleStatus.REVIEW,
    groups = listOf(
        GroupUi(
            "TECDEMATERIALES", "TEC. DE MATERIALES",
            listOf(SessionDraft(3, 540, 660, "O2-203", false), SessionDraft(4, 540, 660, "Virtual 59", true)),
            Target.New, "Tec. de materiales", 0,
        ),
        GroupUi(
            "DINAMICA", "DINÁMICA", listOf(SessionDraft(6, 660, 840, "O2-701", false)),
            Target.Existing(1), "", 2,
        ),
    ),
    courses = listOf(Course(1, 1, "Dinámica", "Dinámica", "", 3, 1, 0L)),
    recomputeCount = 3,
)

private val noActions = ScheduleActions({}, {}, {}, { _, _ -> }, { _, _ -> }, { _, _, _ -> }, { _, _ -> }, {}, {})

@Preview(showBackground = true)
@Composable
private fun ImportSchedulePreview() { CentiTheme { ImportScheduleContent(previewUi(), noActions) } }

@Preview(showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun ImportScheduleDarkPreview() { CentiTheme(darkTheme = true) { ImportScheduleContent(previewUi(), noActions) } }
