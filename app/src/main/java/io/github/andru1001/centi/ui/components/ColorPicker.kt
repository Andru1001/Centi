package io.github.andru1001.centi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.CourseColors
import io.github.andru1001.centi.ui.theme.LocalCentiColors

/** Paleta de 8 colores de curso: círculos de 32 dp con anillo de 3 dp en el seleccionado. */
@Composable
fun ColorPicker(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val dark = LocalCentiColors.current.dark
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CourseColors.palette.withIndex().chunked(4).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEach { (index, color) ->
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(color.accent(dark))
                            .let {
                                if (index == selected) {
                                    it.border(BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface), CircleShape)
                                } else it
                            }
                            .semantics { contentDescription = color.name }
                            .clickable { onSelect(index) },
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ColorPickerPreview() {
    CentiTheme { ColorPicker(selected = 2, onSelect = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun ColorPickerDarkPreview() {
    CentiTheme(darkTheme = true) { ColorPicker(selected = 0, onSelect = {}) }
}
