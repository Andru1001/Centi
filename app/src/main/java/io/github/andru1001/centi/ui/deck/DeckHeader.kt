package io.github.andru1001.centi.ui.deck

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andru1001.centi.R
import io.github.andru1001.centi.academic.CycleMath
import io.github.andru1001.centi.academic.CycleStatus
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.CourseColors
import io.github.andru1001.centi.ui.theme.LocalCentiColors
import java.time.LocalDate

/** Marca "centi" y acceso a Ajustes (con aviso rojo si falta algún permiso). */
@Composable
fun DeckHeader(permissionsMissing: Boolean, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "centi",
            fontSize = 34.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1).sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onOpenSettings) {
            if (permissionsMissing) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = stringResource(R.string.open_permissions),
                    tint = MaterialTheme.colorScheme.error,
                )
            } else {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** "Semana 7 de 16 · ciclo 2026-2", "carta 1 de 9" y barra de progreso del ciclo. */
@Composable
fun DeckCycleLine(cycle: Cycle?, today: LocalDate, cardText: String?, modifier: Modifier = Modifier) {
    val status = cycle?.let { CycleMath.status(it.startEpochDay, it.weeks, today) }
    val progress = when (status) {
        is CycleStatus.During -> status.progress
        CycleStatus.After -> 1f
        else -> 0f
    }
    val text = buildAnnotatedString {
        if (cycle == null || status == null) {
            append("Configura tu ciclo en Ajustes")
        } else {
            when (status) {
                is CycleStatus.During -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Semana ${status.week}") }
                    append(" de ${cycle.weeks} · ciclo ${cycle.name}")
                }
                is CycleStatus.Before -> {
                    val d = status.daysUntil
                    append("El ciclo ${cycle.name} empieza en $d ${if (d == 1) "día" else "días"}")
                }
                CycleStatus.After -> append("Ciclo ${cycle.name} terminado")
            }
        }
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            if (cardText != null) {
                Text(
                    text = cardText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

/** Chips: Todos, uno por curso con pendientes y "★ Eventos". */
@Composable
fun DeckFilterChips(
    courses: List<Course>,
    hasEvents: Boolean,
    selected: DeckFilter,
    onSelect: (DeckFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalCentiColors.current.dark
    val primary = MaterialTheme.colorScheme.primary
    val eventAccent = LocalCentiColors.current.eventAccent
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") {
            FilterPill("Todos", primary, selected == DeckFilter.All, dot = true) { onSelect(DeckFilter.All) }
        }
        items(courses, key = { "course-${it.id}" }) { course ->
            val accent = CourseColors.of(course.colorIndex).accent(dark)
            FilterPill(course.shortName, accent, selected == DeckFilter.Course(course.id), dot = true) {
                onSelect(DeckFilter.Course(course.id))
            }
        }
        if (hasEvents) {
            item(key = "events") {
                FilterPill("★ Eventos", eventAccent, selected == DeckFilter.Events, dot = false) {
                    onSelect(DeckFilter.Events)
                }
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, accent: Color, selected: Boolean, dot: Boolean, onClick: () -> Unit) {
    val border = if (selected) BorderStroke(1.5.dp, accent) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = border,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (dot) Box(Modifier.size(10.dp).clip(CircleShape).background(accent))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Preview(widthDp = 360, showBackground = true, backgroundColor = 0xFFFEF7FF)
@Composable
private fun DeckHeaderPreviewLight() = HeaderPreview(false)

@Preview(widthDp = 360, showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun DeckHeaderPreviewDark() = HeaderPreview(true)

@Composable
private fun HeaderPreview(dark: Boolean) {
    val cycle = Cycle(1, "2026-2", LocalDate.of(2026, 8, 24).toEpochDay(), 16, true)
    val courses = listOf(
        Course(1, 1, "Tecnología de los materiales", "Tec. materiales", "", 3, 0, 0),
        Course(2, 1, "Planeamiento", "Planeamiento", "", 3, 2, 0),
    )
    CentiTheme(darkTheme = dark) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DeckHeader(permissionsMissing = false, onOpenSettings = {})
            DeckCycleLine(cycle, LocalDate.of(2026, 10, 6), "carta 1 de 9")
            DeckFilterChips(courses, hasEvents = true, selected = DeckFilter.All, onSelect = {})
        }
    }
}
