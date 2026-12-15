package io.github.andru1001.centi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.data.EventType
import io.github.andru1001.centi.ui.theme.LocalCentiColors
import io.github.andru1001.centi.ui.theme.TypeColors

/** Chip de tipo: claro = fondo del color y texto blanco; oscuro = fondo claro del tipo y texto `#1D1B20`. */
@Composable
fun TypeChip(type: EventType, modifier: Modifier = Modifier, text: String = type.abbr.ifEmpty { type.label }) {
    val dark = LocalCentiColors.current.dark
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (dark) Color(0xFF1D1B20) else Color.White,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(TypeColors.of(type, dark))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
