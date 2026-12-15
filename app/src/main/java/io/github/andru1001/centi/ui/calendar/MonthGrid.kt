package io.github.andru1001.centi.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.ui.components.accentFor
import java.time.LocalDate
import java.time.YearMonth

private val WEEKDAYS = listOf("L", "M", "X", "J", "V", "S", "D")

@Composable
fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    eventsByDay: Map<LocalDate, List<Event>>,
    courses: Map<Long, Course>,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val start = gridStart(month)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            WEEKDAYS.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        for (week in 0 until 6) {
            Row(Modifier.fillMaxWidth()) {
                for (dayIndex in 0 until 7) {
                    val date = start.plusDays((week * 7 + dayIndex).toLong())
                    DayCell(
                        date = date,
                        inMonth = YearMonth.from(date) == month,
                        isSelected = date == selected,
                        isToday = date == today,
                        events = eventsByDay[date].orEmpty(),
                        courses = courses,
                        onClick = { onSelect(date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isSelected: Boolean,
    isToday: Boolean,
    events: List<Event>,
    courses: Map<Long, Course>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .height(52.dp)
            .alpha(if (inMonth) 1f else 0.4f)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val numberModifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .let { if (isSelected) it.background(scheme.primary) else it }
            .let { if (isToday && !isSelected) it.border(BorderStroke(1.5.dp, scheme.primary), CircleShape) else it }
        Box(numberModifier, contentAlignment = Alignment.Center) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (isSelected) scheme.onPrimary else scheme.onSurface,
            )
        }
        Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            val colors = events.map { accentFor(it, it.courseId?.let { id -> courses[id] }) }
            colors.distinct().take(3).forEach { color ->
                Box(Modifier.size(5.dp).clip(CircleShape).background(color))
            }
        }
    }
}
