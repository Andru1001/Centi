package io.github.andru1001.centi.ui.edit

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.R

/** Botones para elegir foto, tomar foto o elegir PDF, con miniatura y estado de la lectura. */
@Composable
fun PhotoSuggestionsSection(
    photo: PhotoUi,
    suggestionCount: Int,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickPdf: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onPickPhoto) {
                Icon(painterResource(R.drawable.ic_image), contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.photo_pick), modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onClick = onTakePhoto) {
                Icon(
                    painterResource(R.drawable.ic_photo_camera),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(stringResource(R.string.photo_take), modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onClick = onPickPdf) { Text(stringResource(R.string.photo_pick_pdf)) }
        }
        if (photo.status != PhotoStatus.NONE) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val thumb = photo.thumbnail
                if (thumb != null) {
                    Image(
                        bitmap = thumb.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)),
                    )
                }
                if (photo.status == PhotoStatus.READING) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
                Text(
                    text = when (photo.status) {
                        PhotoStatus.READING -> stringResource(R.string.photo_reading)
                        PhotoStatus.DONE -> stringResource(R.string.photo_suggestions, suggestionCount)
                        PhotoStatus.EMPTY -> stringResource(R.string.photo_no_text)
                        else -> stringResource(R.string.photo_error)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.photo_remove))
                }
            }
        }
    }
}

private fun Modifier.padding(start = 8.dp): Modifier = this.then(Modifier.padding(start = 8.dp))
