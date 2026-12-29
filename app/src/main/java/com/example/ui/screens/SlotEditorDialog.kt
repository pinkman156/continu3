package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.SlotEditorState
import com.example.ui.components.OliveConsoleKey
import com.example.ui.components.PixelIcon
import com.example.ui.components.PixelIconButton
import com.example.ui.components.PixelSprites
import com.example.ui.components.SandConsoleKey
import com.example.ui.theme.LocalLcdPalette

@Composable
fun SlotEditorDialog(
    initial: SlotEditorState,
    onDismiss: () -> Unit,
    onSave: (
        editingSlotId: String?,
        title: String,
        iconKey: String,
        nextMove: String,
        easiestAction: String,
        lastDid: String
    ) -> Unit
) {
    val palette = LocalLcdPalette.current
    var title by remember(initial) { mutableStateOf(initial.title) }
    var iconKey by remember(initial) { mutableStateOf(initial.iconKey) }
    var nextMove by remember(initial) { mutableStateOf(initial.nextMove) }
    var easiestAction by remember(initial) { mutableStateOf(initial.easiestAction) }
    var lastDid by remember(initial) { mutableStateOf(initial.lastDid) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.ink,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.ink,
        unfocusedTextColor = palette.ink,
        cursorColor = palette.oliveTop,
        focusedContainerColor = palette.screenBright.copy(alpha = 0.7f),
        unfocusedContainerColor = palette.screenBright.copy(alpha = 0.4f)
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = palette.screen,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(2.dp, palette.ink),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (initial.editingSlotId == null) "NEW SAVE SLOT" else "EDIT SAVE SLOT",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink
                    )
                    PixelIconButton(
                        sprite = PixelSprites.CLOSE,
                        contentDescription = "Close editor",
                        onClick = onDismiss,
                        iconSize = 16.dp
                    )
                }

                Text(
                    text = "ACTIVITY NAME",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSoft
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("e.g. Piano, Sketchbook, Running", color = palette.inkMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_title_input")
                )

                Text(
                    text = "1-BIT ICON",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSoft
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(PixelSprites.activityOptions) { option ->
                        val selected = iconKey == option.key
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) palette.oliveTop else palette.panel.copy(alpha = 0.5f))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) palette.ink else palette.border,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable(role = Role.Button) { iconKey = option.key },
                            contentAlignment = Alignment.Center
                        ) {
                            PixelIcon(
                                sprite = PixelSprites.activitySprite(option.key),
                                contentDescription = option.label,
                                size = 20.dp,
                                tint = if (selected) palette.oliveInk else palette.ink
                            )
                        }
                    }
                }

                Text(
                    text = "NEXT PHYSICAL MOVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSoft
                )
                OutlinedTextField(
                    value = nextMove,
                    onValueChange = { nextMove = it },
                    placeholder = {
                        Text(
                            "Open the blue notebook. Read the two lines above the fold.",
                            color = palette.inkMuted
                        )
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 2,
                    maxLines = 3,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_next_move_input")
                )

                Text(
                    text = "EASIEST RE-ENTRY ACTION (AFTER GAP)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSoft
                )
                OutlinedTextField(
                    value = easiestAction,
                    onValueChange = { easiestAction = it },
                    placeholder = {
                        Text(
                            "Smallest friction-free step when coming back.",
                            color = palette.inkMuted
                        )
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 1,
                    maxLines = 2,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_easiest_input")
                )

                Text(
                    text = "LAST THING DONE (OPTIONAL)",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSoft
                )
                OutlinedTextField(
                    value = lastDid,
                    onValueChange = { lastDid = it },
                    placeholder = { Text("Optional context note", color = palette.inkMuted) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_last_did_input")
                )

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SandConsoleKey(
                        label = "CANCEL",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        height = 48.dp
                    )
                    OliveConsoleKey(
                        label = "SAVE",
                        onClick = {
                            onSave(
                                initial.editingSlotId,
                                title,
                                iconKey,
                                nextMove,
                                easiestAction,
                                lastDid
                            )
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_save_button"),
                        height = 48.dp
                    )
                }
            }
        }
    }
}
