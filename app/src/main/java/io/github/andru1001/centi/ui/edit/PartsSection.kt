package io.github.andru1001.centi.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.R
import io.github.andru1001.centi.academic.PartsMath
import io.github.andru1001.centi.academic.PartsMessages
import io.github.andru1001.centi.academic.PartsSummary
import io.github.andru1001.centi.data.PartDraft
import io.github.andru1001.centi.data.PartsMode
import io.github.andru1001.centi.ocr.PartGroup
import io.github.andru1001.centi.ocr.PartSuggestion
import io.github.andru1001.centi.ocr.PartSuggestions
import io.github.andru1001.centi.ui.theme.CentiTheme

@Composable
fun PartsSection(
    on: Boolean,
    mode: PartsMode,
    parts: List<PartDraft>,
    summary: PartsSummary,
    error: Boolean,
    groups: List<PartGroup>,
    onToggle: (Boolean) -> Unit,
    onMode: (PartsMode) -> Unit,
    onAdd: () -> Unit,
    onName: (Long, String) -> Unit,
    onAmount: (Long, String) -> Unit,
    onScore: (Long, String) -> Unit,
    onMove: (Long, Int) -> Unit,
    onRemove: (Long) -> Unit,
    onUse: (PartGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SuggestionChipsRow(
            groups.map { g ->
                ChipItem(stringResource(R.string.parts_use, PartSuggestions.label(g)), false) { onUse(g) }
            },
        )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.parts_switch), style = MaterialTheme.typography.titleSmall)
            Switch(checked = on, onCheckedChange = onToggle)
        }
        if (on) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == PartsMode.PERCENT,
                    onClick = { onMode(PartsMode.PERCENT) },
                    label = { Text(stringResource(R.string.parts_mode_percent)) },
                )
                FilterChip(
                    selected = mode == PartsMode.POINTS,
                    onClick = { onMode(PartsMode.POINTS) },
                    label = { Text(stringResource(R.string.parts_mode_points)) },
                )
            }
            parts.forEachIndexed { index, d ->
                PartRow(
                    index = index,
                    last = index == parts.lastIndex,
                    d = d,
                    mode = mode,
                    error = error,
                    onName = { onName(d.key, it) },
                    onAmount = { onAmount(d.key, it) },
                    onScore = { onScore(d.key, it) },
                    onMove = { onMove(d.key, it) },
                    onRemove = { onRemove(d.key) },
                )
            }
            TextButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text(stringResource(R.string.parts_add), modifier = Modifier.padding(start = 8.dp))
            }
            if (error) {
                Text(
                    stringResource(R.string.parts_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            SummaryCard(summary)
            Text(
                stringResource(R.string.parts_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PartRow(
    index: Int,
    last: Boolean,
    d: PartDraft,
    mode: PartsMode,
    error: Boolean,
    onName: (String) -> Unit,
    onAmount: (String) -> Unit,
    onScore: (String) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val blank = d.name.isBlank() && d.amountText.isBlank() && d.scoreText.isBlank()
    val amount = PartsMath.parseAmount(mode, d.amountText)
    val amountBad = error && !blank && amount == null
    val scoreBad = error && d.scoreText.isNotBlank() && PartsMath.parseScore(mode, amount, d.scoreText) == null
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = d.name,
                onValueChange = onName,
                placeholder = { Text(stringResource(R.string.parts_name_hint, index + 1)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = d.amountText,
                onValueChange = onAmount,
                suffix = { Text(if (mode == PartsMode.POINTS) "p" else "%") },
                isError = amountBad,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(88.dp),
            )
            OutlinedTextField(
                value = d.scoreText,
                onValueChange = onScore,
                placeholder = {
                    Text(stringResource(if (mode == PartsMode.POINTS) R.string.parts_points_hint else R.string.parts_score_hint))
                },
                isError = scoreBad,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.width(88.dp),
            )
            Column {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.parts_more))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (index > 0) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.steps_move_up)) },
                            leadingIcon = { Icon(Icons.Default.KeyboardArrowUp, contentDescription = null) },
                            onClick = {
                                menu = false
                                onMove(-1)
                            },
                        )
                    }
                    if (!last) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.steps_move_down)) },
                            leadingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null) },
                            onClick = {
                                menu = false
                                onMove(1)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete)) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                        onClick = {
                            menu = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun PartsSummaryText(summary: PartsSummary, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val bold = summary.bold
        val at = if (bold == null) -1 else summary.line.indexOf(bold)
        if (bold != null && at >= 0) {
            Text(
                buildAnnotatedString {
                    append(summary.line.substring(0, at))
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
                    append(summary.line.substring(at + bold.length))
                },
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            Text(summary.line, style = MaterialTheme.typography.bodyLarge)
        }
        if (summary.detail.isNotEmpty()) {
            Text(summary.detail, style = MaterialTheme.typography.bodyMedium)
        }
        summary.warning?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun SummaryCard(summary: PartsSummary) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        PartsSummaryText(summary, Modifier.padding(12.dp))
    }
}

private val previewParts = listOf(
    PartDraft(1, "Informe", "40", "15"),
    PartDraft(2, "Avance", "20", "17"),
    PartDraft(3, "Exposición", "40", ""),
)

@Composable
private fun PreviewParts() {
    val inputs = previewParts.map {
        io.github.andru1001.centi.academic.PartInput(
            it.name,
            PartsMath.parseAmount(PartsMode.PERCENT, it.amountText) ?: 0.0,
            PartsMath.parseScore(PartsMode.PERCENT, null, it.scoreText),
        )
    }
    PartsSection(
        on = true, mode = PartsMode.PERCENT, parts = previewParts,
        summary = PartsMessages.summary(PartsMath.result(PartsMode.PERCENT, inputs)),
        error = false,
        groups = listOf(PartGroup("Entrega final", listOf(PartSuggestion("Póster", 8.0, "Entrega final")))),
        onToggle = {}, onMode = {}, onAdd = {}, onName = { _, _ -> }, onAmount = { _, _ -> }, onScore = { _, _ -> },
        onMove = { _, _ -> }, onRemove = {}, onUse = {}, modifier = Modifier.padding(16.dp),
    )
}

@Preview(showBackground = true, widthDp = 380, backgroundColor = 0xFFFEF7FF)
@Composable
private fun PartsSectionPreviewLight() { CentiTheme(darkTheme = false) { PreviewParts() } }

@Preview(showBackground = true, widthDp = 380, backgroundColor = 0xFF141218)
@Composable
private fun PartsSectionPreviewDark() { CentiTheme(darkTheme = true) { PreviewParts() } }
