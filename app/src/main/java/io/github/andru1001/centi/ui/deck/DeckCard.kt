@file:OptIn(ExperimentalFoundationApi::class)

package io.github.andru1001.centi.ui.deck

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andru1001.centi.R
import io.github.andru1001.centi.academic.CycleMath
import io.github.andru1001.centi.academic.StartPlan
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.Cycle
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.data.SubtaskCount
import io.github.andru1001.centi.data.ValueKind
import io.github.andru1001.centi.schedule.ScheduleFormats
import io.github.andru1001.centi.ui.components.accentFor
import io.github.andru1001.centi.ui.components.corner
import io.github.andru1001.centi.ui.components.shortValue
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.LocalCentiColors
import io.github.andru1001.centi.util.DateFormats
import java.time.LocalDate

private val CardShape = RoundedCornerShape(20.dp)

/** Altura de la banda visible de cada tarjeta que está detrás. */
val STRIPE_HEIGHT = 34.dp

/** Tinte del color del curso por profundidad (1..4) en las franjas traseras. */
private val BACK_TINT = floatArrayOf(0.14f, 0.20f, 0.26f, 0.32f)

/**
 * Cara de la tarjeta: cabecera (curso y valor), insignia y título con autoajuste, y un bloque inferior
 * (fecha y cuenta atrás) que se mide primero y nunca se recorta.
 */
@Composable
fun DeckCardFace(
    event: Event,
    course: Course?,
    today: LocalDate,
    cycle: Cycle?,
    modifier: Modifier = Modifier,
    steps: SubtaskCount? = null,
    onConfirmCoords: ((LayoutCoordinates) -> Unit)? = null,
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
    val onSurface = MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = modifier,
        shape = CardShape,
        color = centi.cardFace,
        border = BorderStroke(2.dp, accent),
        shadowElevation = 8.dp,
    ) {
        Box(Modifier.fillMaxSize().padding(10.dp)) {
            Column(
                Modifier
                    .fillMaxSize()
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(16.dp),
            ) {
                // Cabecera: curso a la izquierda, valor a la derecha.
                Row(verticalAlignment = Alignment.Top) {
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(accent))
                        Text(
                            text = courseLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    CornerValue(big, small, accent, Modifier.widthIn(min = 64.dp))
                }
                Spacer(Modifier.height(12.dp))

                // Grupo que se encoge: insignia + título.
                Column(Modifier.weight(1f)) {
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
                    Spacer(Modifier.height(8.dp))
                    BasicText(
                        text = event.title,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = onSurface,
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 28.sp, stepSize = 1.sp),
                    )
                }
                Spacer(Modifier.height(8.dp))

                // Bloque inferior: nunca se recorta.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = DateFormats.cardDate(event.dueDate) + (week?.let { " · Semana $it" } ?: "") +
                            (if (event.dueMinuteOfDay != 23 * 60 + 59) " · ${ScheduleFormats.time(event.dueMinuteOfDay)}" else ""),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                    if (event.dateEstimated) {
                        ConfirmDateButton(
                            accent = accent,
                            modifier = if (onConfirmCoords != null) Modifier.onGloballyPositioned { onConfirmCoords(it) } else Modifier,
                        )
                    }
                    val startNow = event.type.isAcademic && !event.isDone && event.valueKind == ValueKind.PERCENT &&
                        StartPlan.inWindow(event.dueDate, event.value, today)
                    if (startNow || (steps != null && steps.total > 0)) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (startNow) {
                        Text(
                            text = stringResource(R.string.start_today_chip),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (centi.dark) Color(0xFF1D1B20) else Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (steps != null && steps.total > 0) {
                        Text(
                            text = stringResource(R.string.steps_progress_chip, steps.done, steps.total),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (steps.done == steps.total) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .border(1.dp, if (steps.done == steps.total) accent else MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    }
                    BasicText(
                        text = DateFormats.relativeDue(event.dueDate, today),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (overdue) MaterialTheme.colorScheme.error else accent,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 22.sp, stepSize = 1.sp),
                    )
                }
            }
        }
    }
}

/** Botón visual; el toque lo resuelve la capa de gestos del mazo por posición. */
@Composable
private fun ConfirmDateButton(accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent),
        modifier = modifier.height(36.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Default.DateRange, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(
                stringResource(R.string.confirm_date),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CornerValue(big: String, small: String, accent: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(
            text = big,
            fontSize = 36.sp,
            lineHeight = 36.sp,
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

/**
 * Franja de una tarea que está detrás en la pila: tono del color del curso escalonado por profundidad,
 * borde y sombra propios, y arriba punto + nombre corto + título + valor (y "+N" si quedan más).
 */
@Composable
fun DeckStripe(
    event: Event,
    course: Course?,
    depth: Int,
    hiddenCount: Int,
    modifier: Modifier = Modifier,
) {
    val centi = LocalCentiColors.current
    val accent = accentFor(event, course)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val tint = BACK_TINT[(depth - 1).coerceIn(0, BACK_TINT.lastIndex)]
    val short = when {
        course != null -> course.shortName
        event.type.isAcademic -> "Sin curso"
        else -> "★ Evento"
    }
    val right = if (event.type.isAcademic) event.shortValue() else DateFormats.weekdayShort(event.dueDate)
    Surface(
        modifier = modifier,
        shape = CardShape,
        color = lerp(centi.cardFace, accent, tint),
        border = BorderStroke(1.dp, accent.copy(alpha = if (centi.dark) 0.5f else 0.6f)),
        shadowElevation = 3.dp,
    ) {
        // El Row no puede ser hijo directo del Surface: heredaría el tamaño mínimo y se estiraría.
        Box(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(STRIPE_HEIGHT)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
                Spacer(Modifier.size(8.dp))
                Text(
                    text = short,
                    modifier = Modifier.widthIn(max = 110.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = " · ${event.title}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.size(8.dp))
                if (right.isNotEmpty()) {
                    Text(
                        text = right,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = onSurface,
                        maxLines = 1,
                    )
                }
                if (hiddenCount > 0) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = "+$hiddenCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = onSurface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(onSurface.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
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
            DeckStripe(previewEvent.copy(title = "Práctica lab 2"), previewCourse, 1, 0, Modifier.fillMaxWidth().height(STRIPE_HEIGHT))
            DeckStripe(previewEvent.copy(title = "Informe final"), previewCourse, 4, 3, Modifier.fillMaxWidth().height(STRIPE_HEIGHT))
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
            DeckStripe(previewEvent.copy(title = "Práctica lab 2"), previewCourse, 1, 0, Modifier.fillMaxWidth().height(STRIPE_HEIGHT))
            DeckStripe(previewEvent.copy(title = "Informe final"), previewCourse, 4, 3, Modifier.fillMaxWidth().height(STRIPE_HEIGHT))
            DeckCardFace(
                previewEvent, previewCourse, LocalDate.of(2026, 10, 6), previewCycle,
                Modifier.fillMaxWidth().height(440.dp),
            )
        }
    }
}
