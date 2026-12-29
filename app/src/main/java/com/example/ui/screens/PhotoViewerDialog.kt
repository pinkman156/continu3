package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.PhotoStorage
import com.example.data.SlotEntity
import com.example.ui.components.OliveConsoleKey
import com.example.ui.components.PixelIconButton
import com.example.ui.components.PixelSprites
import com.example.ui.components.SandConsoleKey
import com.example.ui.theme.LocalLcdPalette

@Composable
fun PhotoViewerDialog(
    slot: SlotEntity,
    photoStorage: PhotoStorage,
    onReplacePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLcdPalette.current
    val bitmap by produceState<Bitmap?>(initialValue = null, slot.photoFileName) {
        value = photoStorage.loadBitmap(slot.photoFileName, maxEdgePx = 1280)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = palette.screen,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(2.dp, palette.ink),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${slot.title} PHOTO",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.ink
                        )
                        Text(
                            text = "Stored privately on device · excluded from JSON backup",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                    PixelIconButton(
                        sprite = PixelSprites.CLOSE,
                        contentDescription = "Close photo viewer",
                        onClick = onDismiss,
                        iconSize = 16.dp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 380.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.panelDeep)
                        .border(1.5.dp, palette.ink, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = "Full reference photo for ${slot.title}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Photo unavailable",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SandConsoleKey(
                        label = "REMOVE",
                        onClick = onRemovePhoto,
                        modifier = Modifier.weight(1f),
                        height = 48.dp
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    OliveConsoleKey(
                        label = "REPLACE",
                        icon = PixelSprites.PHOTO,
                        onClick = onReplacePhoto,
                        modifier = Modifier.weight(1f),
                        height = 48.dp
                    )
                }
            }
        }
    }
}
