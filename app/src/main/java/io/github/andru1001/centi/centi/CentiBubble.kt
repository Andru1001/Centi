@file:OptIn(ExperimentalFoundationApi::class)

package io.github.andru1001.centi.centi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.LocalCentiColors

/** Globo de texto de Centi. Toque = siguiente mensaje; pulsación larga = ocultar hasta mañana. */
@Composable
fun CentiBubble(
    message: CentiMessage,
    onNext: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCentiColors.current
    val text: AnnotatedString = buildAnnotatedString {
        val hl = message.highlight
        val i = if (hl.isNullOrEmpty()) -1 else message.text.indexOf(hl)
        if (i < 0) {
            append(message.text)
        } else {
            append(message.text.substring(0, i))
            withStyle(SpanStyle(color = colors.highlight, fontWeight = FontWeight.SemiBold)) { append(hl) }
            append(message.text.substring(i + hl!!.length))
        }
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.bubbleBg,
        border = BorderStroke(1.dp, colors.bubbleBorder),
        modifier = modifier.combinedClickable(onClick = onNext, onLongClick = onHide),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.bubbleText,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 300)
@Composable
private fun CentiBubblePreviewLight() {
    CentiTheme(darkTheme = false) {
        CentiBubble(
            CentiMessage("WEEK", "¿Qué haremos hoy, jefe? Esta semana toca «Avance del TI». ¡Vale 5%!", "Avance del TI"),
            onNext = {}, onHide = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 300, backgroundColor = 0xFF141218)
@Composable
private fun CentiBubblePreviewDark() {
    CentiTheme(darkTheme = true) {
        CentiBubble(CentiMessage("EMPTY", "Nada pendiente. ¿Un descanso, jefe?"), onNext = {}, onHide = {})
    }
}
