package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionEntity
import com.example.data.GapCalculator
import com.example.data.PhotoStorage
import com.example.data.SessionPhase
import com.example.data.SlotEntity
import com.example.ui.ConsoleScreen
import com.example.ui.ContinueUiState
import com.example.ui.components.LcdPanel
import com.example.ui.components.LcdPixelProgressBar
import com.example.ui.components.OliveConsoleKey
import com.example.ui.components.PixelIcon
import com.example.ui.components.PixelIconButton
import com.example.ui.components.PixelRule
import com.example.ui.components.PixelSprites
import com.example.ui.components.SandConsoleKey
import com.example.ui.components.SlotPhotoPreview
import com.example.ui.theme.LocalLcdPalette

@Composable
fun SaveSlotScreen(
    state: ContinueUiState,
    photoStorage: PhotoStorage,
    onResume: () -> Unit,
    onKeepGoing: () -> Unit,
    onTogglePause: () -> Unit,
    onCancelTimer: () -> Unit,
    onSaveAndLeave: () -> Unit,
    onPrevSlot: () -> Unit,
    onNextSlot: () -> Unit,
    onPickPhoto: (String) -> Unit,
    onOpenPhotoViewer: (String) -> Unit,
    onNavigate: (ConsoleScreen) -> Unit,
    onCreateSlot: () -> Unit,
    onEditSlot: (SlotEntity) -> Unit,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = LocalLcdPalette.current
    val slot = state.selectedSlot
    val activeSession = state.activeSession?.takeIf { slot != null && it.slotId == slot.id }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Compact handheld console top status bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelIconButton(
                sprite = PixelSprites.CHEVRON_LEFT,
                contentDescription = "Back to all slots",
                onClick = onBack,
                modifier = Modifier.testTag("detail_back_button")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CONTINUE",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink
                )
                val slotIndicator = if (slot != null && state.activeSlots.isNotEmpty()) {
                    val idx = (state.selectedSlotIndex + 1).coerceAtLeast(1)
                    "SLOT %02d/%02d · v1.1".format(idx, state.activeSlots.size)
                } else {
                    "v1.1 · OFFLINE"
                }
                Text(
                    text = slotIndicator,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
            PixelIconButton(
                sprite = PixelSprites.HISTORY,
                contentDescription = "Open history",
                onClick = { onNavigate(ConsoleScreen.HISTORY) },
                modifier = Modifier.testTag("nav_history_button")
            )
            PixelIconButton(
                sprite = PixelSprites.SLOTS,
                contentDescription = "Manage save slots",
                onClick = { onNavigate(ConsoleScreen.SLOTS) },
                modifier = Modifier.testTag("nav_slots_button")
            )
            PixelIconButton(
                sprite = PixelSprites.SETTINGS,
                contentDescription = "Open settings and backup",
                onClick = { onNavigate(ConsoleScreen.SETTINGS) },
                modifier = Modifier.testTag("nav_settings_button")
            )
        }

        PixelRule(modifier = Modifier.padding(vertical = 6.dp))

        if (slot == null) {
            EmptySlotsState(
                onCreateSlot = onCreateSlot,
                onOpenArchive = { onNavigate(ConsoleScreen.SLOTS) },
                modifier = Modifier.weight(1f)
            )
        } else {
            // Scrollable viewport above the anchored thumb deck
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(modifier = Modifier.height(2.dp))

                // Compact cartridge header + edit trigger
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(palette.panelDeep, RoundedCornerShape(6.dp))
                            .border(1.5.dp, palette.ink, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                    ) {
                        PixelIcon(
                            sprite = PixelSprites.activitySprite(slot.iconKey),
                            contentDescription = slot.title,
                            size = 24.dp,
                            tint = palette.ink
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slot.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("slot_title_text")
                        )
                        val sessionLabel = when (slot.totalSessions) {
                            0 -> "No saved logs yet"
                            1 -> "1 session saved"
                            else -> "${slot.totalSessions} sessions saved"
                        }
                        Text(
                            text = sessionLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted
                        )
                    }
                    PixelIconButton(
                        sprite = PixelSprites.EDIT,
                        contentDescription = "Edit ${slot.title} slot",
                        onClick = { onEditSlot(slot) },
                        modifier = Modifier.testTag("edit_current_slot_button")
                    )
                }

                AnimatedContent(
                    targetState = activeSession?.phase,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "slot_lcd_phase"
                ) { phase ->
                    if (phase == null) {
                        RestingSlotLcdBody(
                            slot = slot,
                            gapDays = state.selectedSlotGapDays,
                            isGapReentry = state.isSelectedSlotGapReentry,
                            gapThresholdDays = state.settings.gapThresholdDays,
                            photoStorage = photoStorage,
                            onPickPhoto = { onPickPhoto(slot.id) },
                            onOpenPhotoViewer = { onOpenPhotoViewer(slot.id) }
                        )
                    } else {
                        ActiveTimerLcdBody(
                            slot = slot,
                            session = activeSession!!,
                            state = state,
                            isGapReentry = state.isSelectedSlotGapReentry,
                            onTogglePause = onTogglePause,
                            onCancelTimer = onCancelTimer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // Anchored one-thumb physical control deck
            PixelRule(modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))

            if (activeSession == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.activeSlots.size > 1) {
                        PixelIconButton(
                            sprite = PixelSprites.CHEVRON_LEFT,
                            contentDescription = "Previous save slot",
                            onClick = onPrevSlot,
                            modifier = Modifier
                                .border(1.5.dp, palette.border, RoundedCornerShape(6.dp))
                                .testTag("prev_slot_button")
                        )
                    }
                    OliveConsoleKey(
                        label = "RESUME",
                        subLabel = "2:00",
                        icon = PixelSprites.PLAY,
                        onClick = onResume,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("resume_button"),
                        height = 60.dp
                    )
                    if (state.activeSlots.size > 1) {
                        PixelIconButton(
                            sprite = PixelSprites.CHEVRON_RIGHT,
                            contentDescription = "Next save slot",
                            onClick = onNextSlot,
                            modifier = Modifier
                                .border(1.5.dp, palette.border, RoundedCornerShape(6.dp))
                                .testTag("next_slot_button")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                SandConsoleKey(
                    label = "SAVE & LEAVE",
                    icon = PixelSprites.SAVE,
                    onClick = onSaveAndLeave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("idle_save_leave_button"),
                    height = 48.dp
                )
            } else if (activeSession.phase == SessionPhase.ON_RAMP) {
                OliveConsoleKey(
                    label = "KEEP GOING",
                    icon = PixelSprites.PLAY,
                    onClick = onKeepGoing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("keep_going_button"),
                    height = 60.dp
                )
                Spacer(modifier = Modifier.height(8.dp))
                SandConsoleKey(
                    label = "SAVE & LEAVE",
                    icon = PixelSprites.SAVE,
                    onClick = onSaveAndLeave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onramp_save_leave_button"),
                    height = 50.dp
                )
            } else {
                OliveConsoleKey(
                    label = "SAVE & LEAVE",
                    icon = PixelSprites.SAVE,
                    onClick = onSaveAndLeave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("keepgoing_save_leave_button"),
                    height = 62.dp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun RestingSlotLcdBody(
    slot: SlotEntity,
    gapDays: Int?,
    isGapReentry: Boolean,
    gapThresholdDays: Int,
    photoStorage: PhotoStorage,
    onPickPhoto: () -> Unit,
    onOpenPhotoViewer: () -> Unit
) {
    val palette = LocalLcdPalette.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Oversized dark LCD digits showing calm elapsed time since last save
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                val bigReadout = when {
                    gapDays == null -> "--"
                    gapDays == 0 -> "0d"
                    else -> "${gapDays}d"
                }
                Text(
                    text = bigReadout,
                    style = MaterialTheme.typography.displayMedium,
                    color = palette.ink,
                    modifier = Modifier.testTag("lcd_gap_digits")
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.padding(bottom = 6.dp)) {
                    Text(
                        text = when {
                            gapDays == null -> "NEW SLOT"
                            gapDays == 0 -> "SAVED TODAY"
                            gapDays == 1 -> "SINCE LAST SAVE"
                            else -> "DAYS SINCE SAVE"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSoft
                    )
                    if (isGapReentry) {
                        Text(
                            text = "EASY START FIRST",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            modifier = Modifier.testTag("gap_reentry_badge")
                        )
                    } else {
                        Text(
                            text = "GAP RULE: ${gapThresholdDays}D",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                }
            }
        }

        // After configurable gap (default 3 days), surface the easiest saved re-entry action FIRST
        if (isGapReentry && slot.easiestAction.isNotBlank()) {
            LcdPanel(
                containerColor = palette.reentrySurface,
                borderColor = palette.ink,
                borderWidth = 2.dp,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.testTag("reentry_card")
            ) {
                Text(
                    text = "EASIEST RE-ENTRY",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = slot.easiestAction,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                    modifier = Modifier.testTag("easiest_action_primary_text")
                )
            }

            LcdPanel(
                containerColor = palette.panel.copy(alpha = 0.50f),
                borderColor = palette.border,
                contentPadding = PaddingValues(12.dp)
            ) {
                Text(
                    text = "NEXT PHYSICAL MOVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = slot.nextMove.ifBlank { "No move saved yet." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.ink,
                    modifier = Modifier.testTag("next_move_text")
                )
            }
        } else {
            LcdPanel(
                containerColor = palette.panel.copy(alpha = 0.78f),
                borderColor = palette.ink,
                borderWidth = 2.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.testTag("next_move_card")
            ) {
                Text(
                    text = "NEXT PHYSICAL MOVE",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSoft
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = slot.nextMove.ifBlank { "Set one tiny physical move to begin." },
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                    modifier = Modifier.testTag("next_move_text")
                )
            }
        }

        // Last thing done
        if (slot.lastDid.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
            ) {
                Text(
                    text = "LAST TIME",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = slot.lastDid,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSoft,
                    modifier = Modifier.testTag("last_did_text")
                )
            }
        }

        // Optional local reference photo (copied to private storage via Photo Picker)
        if (!slot.photoFileName.isNullOrBlank()) {
            SlotPhotoPreview(
                photoFileName = slot.photoFileName,
                photoStorage = photoStorage,
                contentDescription = "Reference photo for ${slot.title}",
                onClick = onOpenPhotoViewer,
                height = 128.dp,
                modifier = Modifier.testTag("slot_photo_preview")
            )
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(role = Role.Button, onClick = onPickPhoto)
                    .testTag("add_photo_button"),
                color = palette.screen.copy(alpha = 0.35f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, palette.border)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    PixelIcon(
                        sprite = PixelSprites.PHOTO,
                        contentDescription = null,
                        size = 16.dp,
                        tint = palette.inkSoft
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add local reference photo (optional)",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSoft
                    )
                }
            }
        }

        if (!isGapReentry && slot.easiestAction.isNotBlank()) {
            Text(
                text = "Easy start after ${gapThresholdDays}d: ${slot.easiestAction}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
private fun ActiveTimerLcdBody(
    slot: SlotEntity,
    session: ActiveSessionEntity,
    state: ContinueUiState,
    isGapReentry: Boolean,
    onTogglePause: () -> Unit,
    onCancelTimer: () -> Unit
) {
    val palette = LocalLcdPalette.current
    val isOnRamp = session.phase == SessionPhase.ON_RAMP
    val onRampDone = state.activeSessionOnRampDone
    val formattedDigits = if (isOnRamp) {
        if (onRampDone) {
            "00:00"
        } else {
            GapCalculator.formatDurationMmSs(state.activeSessionRemainingSeconds)
        }
    } else {
        GapCalculator.formatDurationMmSs(state.activeSessionElapsedSeconds)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LcdPanel(
            containerColor = palette.panel.copy(alpha = 0.72f),
            borderColor = palette.ink,
            borderWidth = 2.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        session.isPaused() -> "PAUSED"
                        isOnRamp && onRampDone -> "ON-RAMP DONE"
                        isOnRamp -> "2-MIN ON-RAMP"
                        else -> "KEEPING GOING"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSoft,
                    modifier = Modifier.testTag("timer_phase_label")
                )
                Text(
                    text = "OPTIONAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = formattedDigits,
                style = MaterialTheme.typography.displayLarge,
                color = palette.ink,
                modifier = Modifier.testTag("timer_digits_text")
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (isOnRamp) {
                LcdPixelProgressBar(progress = state.activeSessionOnRampProgress)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (onRampDone) {
                        "Two minutes done. Keep going or save and leave."
                    } else {
                        "Just start the first move. Stop whenever you like."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSoft
                )
            } else {
                Text(
                    text = "Elapsed time saves with your note when you stop.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSoft
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button, onClick = onTogglePause)
                        .testTag("pause_timer_button"),
                    color = palette.screen.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelIcon(
                            sprite = if (session.isPaused()) PixelSprites.PLAY else PixelSprites.PAUSE,
                            contentDescription = null,
                            size = 14.dp,
                            tint = palette.ink
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (session.isPaused()) "UNPAUSE" else "PAUSE",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.ink
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button, onClick = onCancelTimer)
                        .testTag("clear_timer_button"),
                    color = palette.screen.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Text(
                        text = "DISMISS TIMER",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Keep the move visible while timer runs
        LcdPanel(
            containerColor = palette.screen.copy(alpha = 0.50f),
            borderColor = palette.border,
            contentPadding = PaddingValues(14.dp)
        ) {
            Text(
                text = if (isGapReentry) "EASIEST RE-ENTRY" else "NEXT PHYSICAL MOVE",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isGapReentry && slot.easiestAction.isNotBlank()) {
                    slot.easiestAction
                } else {
                    slot.nextMove
                },
                style = MaterialTheme.typography.bodyLarge,
                color = palette.ink
            )
        }
    }
}

@Composable
private fun EmptySlotsState(
    onCreateSlot: () -> Unit,
    onOpenArchive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLcdPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PixelIcon(
            sprite = PixelSprites.BOX,
            contentDescription = null,
            size = 44.dp,
            tint = palette.inkSoft
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "No active save slot",
            style = MaterialTheme.typography.titleLarge,
            color = palette.ink
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Create a slot or restore an archived one.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSoft
        )
        Spacer(modifier = Modifier.height(20.dp))
        OliveConsoleKey(
            label = "CREATE SLOT",
            icon = PixelSprites.PLUS,
            onClick = onCreateSlot,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("empty_create_slot_button")
        )
        Spacer(modifier = Modifier.height(10.dp))
        SandConsoleKey(
            label = "VIEW ARCHIVED SLOTS",
            icon = PixelSprites.RESTORE,
            onClick = onOpenArchive,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
