@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.andru1001.centi.ui.grades

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andru1001.centi.academic.CourseGrades
import io.github.andru1001.centi.academic.CourseLine
import io.github.andru1001.centi.academic.GradeMath
import io.github.andru1001.centi.centi.CentiView
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.ui.components.LocalTaskCompletion
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.CourseColors
import io.github.andru1001.centi.ui.theme.LocalCentiColors

@Composable
fun GradesScreen(
    onOpenCourse: (Long) -> Unit,
    viewModel: GradesViewModel = viewModel(factory = GradesViewModel.Factory),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val celebration by LocalTaskCompletion.current.vm.celebration.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    GradesContent(
        ui = ui,
        celebrateKey = celebration?.eventId ?: 0L,
        onOpenCourse = onOpenCourse,
        onAddCourse = { creating = true },
    )

    val cycle = ui.cycle
    if (creating && cycle != null) {
        CourseEditDialog(
            initial = null,
            cycleId = cycle.id,
            suggestedColor = viewModel.suggestedColor(),
            onDismiss = { creating = false },
            onSave = {
                viewModel.createCourse(it)
                creating = false
            },
        )
    }
}

@Composable
fun GradesContent(
    ui: GradesUi,
    celebrateKey: Long,
    onOpenCourse: (Long) -> Unit,
    onAddCourse: () -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Notas", fontWeight = FontWeight.Bold)
                        ui.cycle?.let {
                            Text(
                                "ciclo ${it.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (ui.cycle != null) {
                        IconButton(onClick = onAddCourse) {
                            Icon(Icons.Default.Add, contentDescription = "Nuevo curso")
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // Espacio inferior para que el botón + no tape la última tarjeta.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { GradesHeader(ui, celebrateKey) }
            if (ui.loaded && ui.cards.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            if (ui.cycle == null) "Aún no hay un ciclo actual. Créalo en Ajustes."
                            else "Aún no hay cursos. Importa un sílabo o toca + para crear uno.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(ui.cards, key = { it.course.id }) { card ->
                CourseCard(card, onClick = { onOpenCourse(card.course.id) })
            }
        }
    }
}

@Composable
private fun GradesHeader(ui: GradesUi, celebrateKey: Long) {
    val colors = LocalCentiColors.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.headerStart),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .background(Brush.linearGradient(listOf(colors.headerStart, colors.headerEnd)))
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CentiView(
                    legs = ui.legs,
                    modifier = Modifier.size(132.dp, 96.dp),
                    bodyColor = colors.onHeader,
                    celebrateKey = celebrateKey,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (ui.legs > 100) "100+" else "${ui.legs} / 100",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black,
                        color = colors.onHeader,
                    )
                    if (ui.legs > 100) {
                        Text("¡${ui.legs} patas!", style = MaterialTheme.typography.titleSmall, color = colors.onHeader)
                    }
                    Text(
                        "patas de Centi este ciclo. Cada carta hecha le da una pata.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onHeader,
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = colors.onHeader.copy(alpha = 0.2f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Promedio ponderado",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onHeader,
                    )
                    if (ui.average == null) {
                        Text(
                            "Aparece cuando un curso tenga todas sus notas",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onHeader.copy(alpha = 0.85f),
                        )
                    }
                }
                Text(
                    text = ui.average?.let { GradeMath.format2(it) } ?: "—",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onHeader,
                )
            }
        }
    }
}

/** Texto con la parte `bold` en negrita. */
fun boldPart(line: CourseLine): AnnotatedString = buildAnnotatedString {
    val b = line.bold
    val i = if (b == null) -1 else line.text.indexOf(b)
    if (b == null || i < 0) {
        append(line.text)
    } else {
        append(line.text.substring(0, i))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(b) }
        append(line.text.substring(i + b.length))
    }
}

@Composable
private fun CourseCard(card: CourseCardUi, onClick: () -> Unit) {
    val dark = LocalCentiColors.current.dark
    val accent = CourseColors.of(card.course.colorIndex).accent(dark)
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(accent))
            Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            card.course.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${card.course.credits} cr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = if (card.grades.evaluatedWeight > 0.0) GradeMath.format2(card.grades.accumulated) else "–",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                }
                LinearProgressIndicator(
                    progress = { card.progress },
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                )
                Text(
                    boldPart(card.line),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                card.warning?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private fun previewCard(id: Long, name: String, color: Int, g: CourseGrades, line: CourseLine, warn: String? = null) =
    CourseCardUi(
        course = Course(id, 1, name, name, "", 3, color, 0L),
        grades = g, line = line, warning = warn, pendingCards = 2,
        progress = (g.evaluatedWeight / maxOf(g.totalWeight, 100.0)).toFloat(),
    )

private fun previewUi(): GradesUi {
    val g1 = io.github.andru1001.centi.academic.GradeMath.course(
        listOf(
            io.github.andru1001.centi.academic.Eval(40.0, 12.0),
            io.github.andru1001.centi.academic.Eval(55.0, null),
        ),
    )
    val g2 = io.github.andru1001.centi.academic.GradeMath.course(
        listOf(
            io.github.andru1001.centi.academic.Eval(40.0, 12.0),
            io.github.andru1001.centi.academic.Eval(60.0, 15.0),
        ),
    )
    val g3 = io.github.andru1001.centi.academic.GradeMath.course(emptyList())
    return GradesUi(
        loaded = true,
        cycle = Cycle(1, "2026-2", 20689, 16, true),
        cards = listOf(
            previewCard(1, "Curso A", 0, g1, io.github.andru1001.centi.academic.GradeMessages.courseLine(g1, 1), "Los pesos suman 95%"),
            previewCard(2, "Curso B", 2, g2, io.github.andru1001.centi.academic.GradeMessages.courseLine(g2, 0)),
            previewCard(3, "Curso C", 3, g3, io.github.andru1001.centi.academic.GradeMessages.courseLine(g3, 5)),
        ),
        average = 14.05,
        averageCount = 1,
        legs = 34,
    )
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun GradesPreview() {
    CentiTheme { GradesContent(previewUi(), 0L, {}, {}) }
}

@Preview(showBackground = true, heightDp = 800, backgroundColor = 0xFF141218)
@Composable
private fun GradesDarkPreview() {
    CentiTheme(darkTheme = true) { GradesContent(previewUi(), 0L, {}, {}) }
}
