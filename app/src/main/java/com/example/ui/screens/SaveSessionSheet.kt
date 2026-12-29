package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.data.GapCalculator
import com.example.data.SlotEntity
import com.example.ui.components.OliveConsoleKey
import com.example.ui.components.PixelIcon
import com.example.ui.components.PixelSprites
import com.example.ui.theme.LocalLcdPalette
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveSessionSheet(
    slot: SlotEntity,
    elapsedSecondsIfTimed: Long?,
    onDismiss: () -> Unit,
    onPickPhoto: () -> Unit,
    onSave: (whatIDid: String, nextMove: String, easiestAction: String?) -> Unit
) {
    val palette = LocalLcdPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nextMoveFocusRequester = remember { FocusRequester() }

    // Prefill previous next move and highlight it so typing one sentence immediately replaces it.
    var nextMoveValue by remember(slot.id, slot.nextMove) {
        mutableStateOf(
            TextFieldValue(
                text = slot.nextMove,
                selection = TextRange(0, slot.nextMove.length)
            )
        )
    }
    var whatIDid by remember(slot.id) { mutableStateOf("") }
    var showEasiestField by remember(slot.id) { mutableStateOf(false) }
    var easiestAction by remember(slot.id, slot.easiestAction) { mutableStateOf(slot.easiestAction) }

    LaunchedEffect(slot.id) {
        delay(120L)
        runCatching { nextMoveFocusRequester.requestFocus() }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.ink,
        unfocusedBorderColor = palette.border,
        focusedTextColor = palette.ink,
        unfocusedTextColor = palette.ink,
        cursorColor = palette.oliveTop,
        focusedContainerColor = palette.screenBright.copy(alpha = 0.7f),
        unfocusedContainerColor = palette.screenBright.copy(alpha = 0.45f)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.screen,
        contentColor = palette.ink,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "SAVE & LEAVE",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.ink
                    )
                    Text(
                        text = if (elapsedSecondsIfTimed != null && elapsedSecondsIfTimed > 0L) {
                            "${slot.title} · ${GapCalculator.formatDurationMmSs(elapsedSecondsIfTimed)} timed"
                        } else {
                            "${slot.title} · untimed check-in"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted
                    )
                }
                PixelIcon(
                    sprite = PixelSprites.SAVE,
                    contentDescription = null,
                    size = 20.dp,
                    tint = palette.inkSoft
                )
            }

            // Primary 10-second field: auto-focused & prefilled with quick Keep/Clear chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "NEXT PHYSICAL MOVE",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSoft,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    nextMoveValue = TextFieldValue(
                                        text = slot.nextMove,
                                        selection = TextRange(slot.nextMove.length)
                                    )
                                }
                            )
                            .testTag("keep_same_move_button"),
                        color = palette.panel,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Text(
                            text = "KEEP",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    nextMoveValue = TextFieldValue("")
                                    runCatching { nextMoveFocusRequester.requestFocus() }
                                }
                            )
                            .testTag("clear_next_move_button"),
                        color = palette.panel,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border)
                    ) {
                        Text(
                            text = "CLEAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.ink,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = nextMoveValue,
                onValueChange = { nextMoveValue = it },
                placeholder = {
                    Text(
                        text = "One sentence: exact move to start next time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                minLines = 2,
                maxLines = 3,
                colors = textFieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(nextMoveFocusRequester)
                    .testTag("save_next_move_input")
            )

            Text(
                text = "WHAT I DID (OPTIONAL)",
                style = MaterialTheme.typography.labelMedium,
                color = palette.inkSoft
            )
            OutlinedTextField(
                value = whatIDid,
                onValueChange = { whatIDid = it },
                placeholder = {
                    Text(
                        text = "Leave blank for a quick check-in.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkMuted
                    )
                },
                textStyle = MaterialTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = true,
                colors = textFieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_what_i_did_input")
            )

            // Secondary optional controls stay compact so saving stays 10 seconds
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .weight(1f)
                        .clickable(role = Role.Button, onClick = onPickPhoto)
                        .testTag("save_sheet_photo_button"),
                    color = palette.panel.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        PixelIcon(
                            sprite = PixelSprites.PHOTO,
                            contentDescription = null,
                            size = 15.dp,
                            tint = palette.ink
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (slot.photoFileName.isNullOrBlank()) "PHOTO" else "REPLACE PHOTO",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.ink
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .weight(1f)
                        .clickable(
                            role = Role.Button,
                            onClick = { showEasiestField = !showEasiestField }
                        )
                        .testTag("toggle_easiest_input_button"),
                    color = palette.panel.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        PixelIcon(
                            sprite = PixelSprites.EDIT,
                            contentDescription = null,
                            size = 15.dp,
                            tint = palette.ink
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (showEasiestField) "HIDE EASY START" else "EASY START",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.ink
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showEasiestField) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "EASIEST RE-ENTRY AFTER A GAP",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    OutlinedTextField(
                        value = easiestAction,
                        onValueChange = { easiestAction = it },
                        textStyle = MaterialTheme.typography.bodyMedium,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        minLines = 1,
                        maxLines = 2,
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_easiest_action_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            OliveConsoleKey(
                label = "SAVE",
                icon = PixelSprites.CHECK,
                onClick = {
                    onSave(
                        whatIDid,
                        nextMoveValue.text,
                        if (showEasiestField) easiestAction else null
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_save_button"),
                height = 60.dp
            )
        }
    }
}
