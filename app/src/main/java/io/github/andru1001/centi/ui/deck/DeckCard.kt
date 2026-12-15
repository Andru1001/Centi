package io.github.andru1001.centi.ui.deck

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andru1001.centi.academic.CycleMath
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.ui.components.accentFor
import io.github.andru1001.centi.ui.components.corner
import io.github.andru1001.centi.ui.components.shortValue
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.CourseColors
import io.github.andru1001.centi.ui.theme.LocalCentiColors
import io.github.andru1001.centi.util.DateFormats
import java.time.LocalDate

private val CardShape = RoundedCornerShape(20.dp)

/** Cara de la carta, estilo carta de casino: valor en dos esquinas opuestas y marco interior del color del curso. */
@Composable
fun DeckCardFace(
    event: Event,
    course: Course?,
    today: LocalDate,
    cycle: Cycle?,
    modifier: Modifier = Modifier,
) {
    val centi = LocalCentiColors.current
    val accent = accentFor(event, course)
    val overdue = event.dueDate.isBefore(today)
    val (big, small) = event.corner()
    val week = cycle?.let { CycleMath.weekOf(it.startEpochDay, it.weeks, event.dueDate) }
    val courseLabel = when {
        course != null -> course.name
        event.type.isAcademic -> "Sin curso"
        else -> "Evento"
    }

    Surface(
        modifier = modifier,
        shape = CardShape,
        color = centi.cardFace,
        border = BorderStroke(2.dp, accent),
        shadowElevation = 8.dp,
    ) {
        Box(Modifier.fillMaxSize().padding(10.dp)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(18.dp),
            ) {
                // Arriba a la izquierda: curso.
                Row(
                    Modifier.align(Alignment.TopStart).fillMaxWidth(0.62f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(accent))
                    Text(
                        text = courseLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Esquina superior derecha y la misma girada 180° abajo a la izquierda, como una baraja.
                CornerValue(big, small, accent, Modifier.align(Alignment.TopEnd))
                CornerValue(big, small, accent, Modifier.align(Alignment.BottomStart).rotate(180f))

                // Centro.
                Column(
                    Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxWidth()
                        .padding(vertical = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        text = event.type.badgeText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        color = if (centi.dark) Color(0xFF1D1B20) else Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = DateFormats.cardDate(event.dueDate) + (week?.let { " · Semana $it" } ?: ""),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (event.dateEstimated) {
                        Text(
                            text = "Fecha estimada",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = DateFormats.relativeDue(event.dueDate, today),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (overdue) MaterialTheme.colorScheme.error else accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun CornerValue(big: String, small: String, accent: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(
            text = big,
            fontSize = 40.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
        Text(
            text = small,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = accent,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

/** Franja de una carta que está detrás en el mazo: color del curso, "Corto · título" y valor. */
@Composable
fun DeckStripe(event: Event, course: Course?, modifier: Modifier = Modifier) {
    val centi = LocalCentiColors.current
    val (container, onContainer) = when {
        course != null -> CourseColors.of(course.colorIndex).let { it.stripe(centi.dark) to it.onStripe(centi.dark) }
        event.type.isAcademic -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        else -> centi.eventStripe to centi.onEventStripe
    }
    val short = when {
        course != null -> course.shortName
        event.type.isAcademic -> "Sin curso"
        else -> "★ Evento"
    }
    val right = if (event.type.isAcademic) event.shortValue() else DateFormats.weekdayShort(event.dueDate)
    Surface(modifier = modifier, shape = CardShape, color = container, shadowElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().height(28.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$short · ${event.title}",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = onContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(8.dp))
            Text(text = right, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = onContainer, maxLines = 1)
        }
    }
}

private val previewCourse = Course(
    id = 1, cycleId = 1, name = "Tecnología de los materiales", shortName = "Tec. materiales",
    code = "710090", credits = 3, colorIndex = 0, createdAt = 0,
)
private val previewEvent = Event(
    id = 1, title = "Avance del trabajo de investigación", type = EventType.TI,
    dueDateEpochDay = LocalDate.of(2026, 10, 9).toEpochDay(), dueMinuteOfDay = 9 * 60, notes = "",
    valueKind = ValueKind.PERCENT, value = 5.0, valueOf = "de la nota EVC", createdAt = 0,
    courseId = 1, dateEstimated = true,
)
private val previewCycle = Cycle(1, "2026-2", LocalDate.of(2026, 8, 24).toEpochDay(), 16, true)

@Preview(widthDp = 340, heightDp = 560, showBackground = true, backgroundColor = 0xFFFEF7FF)
@Composable
private fun DeckCardFacePreviewLight() {
    CentiTheme(darkTheme = false) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DeckStripe(previewEvent.copy(title = "Práctica lab 2"), previewCourse, Modifier.fillMaxWidth().height(28.dp))
            DeckCardFace(
                previewEvent, previewCourse, LocalDate.of(2026, 10, 6), previewCycle,
                Modifier.fillMaxWidth().height(440.dp),
            )
        }
    }
}

@Preview(widthDp = 340, heightDp = 560, showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun DeckCardFacePreviewDark() {
    CentiTheme(darkTheme = true) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DeckStripe(previewEvent.copy(title = "Práctica lab 2"), previewCourse, Modifier.fillMaxWidth().height(28.dp))
            DeckCardFace(
                previewEvent, previewCourse, LocalDate.of(2026, 10, 6), previewCycle,
                Modifier.fillMaxWidth().height(440.dp),
            )
        }
    }
}
