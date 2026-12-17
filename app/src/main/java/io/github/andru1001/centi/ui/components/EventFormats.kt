package io.github.andru1001.centi.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.andru1001.centi.data.Course
import io.github.andru1001.centi.data.Event
import io.github.andru1001.centi.util.ValueFormats
import io.github.andru1001.centi.ui.theme.CourseColors
import io.github.andru1001.centi.ui.theme.LocalCentiColors

@Composable
fun accentFor(event: Event, course: Course?): Color {
    val centi = LocalCentiColors.current
    return when {
        course != null -> CourseColors.of(course.colorIndex).accent(centi.dark)
        event.type.isAcademic -> MaterialTheme.colorScheme.primary
        else -> centi.eventAccent
    }
}

fun Event.corner(): Pair<String, String> =
    ValueFormats.corner(valueKind, value, valueOf, type.isAcademic, type.abbr)

fun Event.shortValue(): String = ValueFormats.short(valueKind, value)
