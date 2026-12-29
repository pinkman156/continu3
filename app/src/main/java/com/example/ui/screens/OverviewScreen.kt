package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.data.OverviewSortMode
import com.example.data.SessionPhase
import com.example.data.SlotEntity
import com.example.ui.ConsoleScreen
import com.example.ui.ContinueUiState
import com.example.ui.components.LcdPanel
import com.example.ui.components.OliveConsoleKey
import com.example.ui.components.PixelIcon
import com.example.ui.components.PixelIconButton
import com.example.ui.components.PixelRule
import com.example.ui.components.PixelSprites
import com.example.ui.components.SandConsoleKey
import com.example.ui.theme.LocalLcdPalette

@Composable
fun OverviewScreen(
    state: ContinueUiState,
    onOpenSlot: (String) -> Unit,
    onQuickResume: (String) -> Unit,
    onReturnToActiveTimer: () -> Unit,
    onSetSortMode: (String) -> Unit,
    onCreateSlot: () -> Unit,
    onNavigate: (ConsoleScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLcdPalette.current
    val slots = state.sortedActiveSlots
    val activeSession = state.activeSession
    val activeSlot = activeSession?.let { sess ->
        state.allSlots.firstOrNull { it.id == sess.slotId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Handheld console top status bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CONTINUE",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink
                )
                Text(
                    text = "%02d SLOT%s · v1.1 · OFFLINE".format(
                        slots.size,
                        if (slots.size == 1) "" else "S"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    modifier = Modifier.testTag("overview_subtitle_text")
                )
            }
            PixelIconButton(
                sprite = PixelSprites.HISTORY,
                contentDescription = "Open all history",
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

        // Live return strip shown only if user backed out while a timer is still running
        if (activeSession != null && activeSlot != null) {
            ActiveTimerReturnBanner(
                slot = activeSlot,
                session = activeSession,
                state = state,
                onClick = onReturnToActiveTimer
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (slots.isEmpty()) {
            OverviewEmptyState(
                onCreateSlot = onCreateSlot,
                onOpenArchive = { onNavigate(ConsoleScreen.SLOTS) },
                modifier = Modifier.weight(1f)
            )
        } else {
            // Discreet overview sort strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "SORT",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(end = 2.dp)
                )
                SortChip(
                    label = "MANUAL",
                    selected = state.settings.overviewSortMode == OverviewSortMode.MANUAL,
                    onClick = { onSetSortMode(OverviewSortMode.MANUAL) },
                    testTag = "sort_manual_chip"
                )
                SortChip(
                    label = "RECENT",
                    selected = state.settings.overviewSortMode == OverviewSortMode.RECENT,
                    onClick = { onSetSortMode(OverviewSortMode.RECENT) },
                    testTag = "sort_recent_chip"
                )
                SortChip(
                    label = "QUIET",
                    selected = state.settings.overviewSortMode == OverviewSortMode.QUIET,
                    onClick = { onSetSortMode(OverviewSortMode.QUIET) },
                    testTag = "sort_quiet_chip"
                )
            }

            // Adaptive 1-column handheld stack / 2-column grid on tablets & foldables
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val columns = if (maxWidth >= 560.dp) 2 else 1
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("overview_slots_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(slots, key = { it.id }) { slot ->
                        val gapDays = GapCalculator.fullDaysElapsed(slot.lastSavedAtEpochMs, state.nowEpochMs)
                        val isGapReentry = GapCalculator.isGapReentry(
                            lastSavedAtEpochMs = slot.lastSavedAtEpochMs,
                            nowEpochMs = state.nowEpochMs,
                            thresholdDays = state.settings.gapThresholdDays
                        )
                        val isRunning = activeSession?.slotId == slot.id
                        OverviewSlotCard(
                            slot = slot,
                            gapDays = gapDays,
                            isGapReentry = isGapReentry,
                            isRunningTimer = isRunning,
                            onOpen = { onOpenSlot(slot.id) },
                            onQuickResume = { onQuickResume(slot.id) }
                        )
                    }
                }
            }
        }

        PixelRule(modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        OliveConsoleKey(
            label = "NEW SAVE SLOT",
            icon = PixelSprites.PLUS,
            onClick = onCreateSlot,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("overview_new_slot_button"),
            height = 56.dp
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ActiveTimerReturnBanner(
    slot: SlotEntity,
    session: ActiveSessionEntity,
    state: ContinueUiState,
    onClick: () -> Unit
) {
    val palette = LocalLcdPalette.current
    val clockText = if (session.phase == SessionPhase.ON_RAMP) {
        if (state.activeSessionOnRampDone) "00:00 DONE"
        else GapCalculator.formatDurationMmSs(state.activeSessionRemainingSeconds)
    } else {
        GapCalculator.formatDurationMmSs(state.activeSessionElapsedSeconds)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("active_timer_banner"),
        color = palette.oliveTop,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.5.dp, palette.ink)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                PixelIcon(
                    sprite = PixelSprites.PLAY,
                    contentDescription = null,
                    size = 14.dp,
                    tint = palette.oliveInk
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${slot.title.uppercase()} · $clockText",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.oliveInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "RETURN",
                style = MaterialTheme.typography.labelSmall,
                color = palette.oliveInk.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun SortChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalLcdPalette.current
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(5.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        color = if (selected) palette.panelDeep else palette.screen.copy(alpha = 0.4f),
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.ink else palette.border
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.ink else palette.inkMuted,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun OverviewSlotCard(
    slot: SlotEntity,
    gapDays: Int?,
    isGapReentry: Boolean,
    isRunningTimer: Boolean,
    onOpen: () -> Unit,
    onQuickResume: () -> Unit
) {
    val palette = LocalLcdPalette.current
    val cueText = if (isGapReentry && slot.easiestAction.isNotBlank()) {
        slot.easiestAction
    } else {
        slot.nextMove.ifBlank { slot.easiestAction.ifBlank { "Tap to set a next physical move." } }
    }
    val hasPhoto = !slot.photoFileName.isNullOrBlank()

    LcdPanel(
        containerColor = if (isGapReentry) palette.reentrySurface else palette.panel.copy(alpha = 0.68f),
        borderColor = if (isRunningTimer || isGapReentry) palette.ink else palette.border,
        borderWidth = if (isRunningTimer || isGapReentry) 2.dp else 1.5.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onOpen)
            .testTag("overview_card_${slot.id}")
    ) {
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
                    size = 22.dp,
                    tint = palette.ink
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val gapText = when {
                        isRunningTimer -> "RUNNING"
                        gapDays == null -> "NEW"
                        gapDays == 0 -> "TODAY"
                        else -> "${gapDays}d"
                    }
                    Text(
                        text = gapText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isGapReentry || isRunningTimer) palette.accent else palette.inkSoft
                    )
                    if (isGapReentry && !isRunningTimer) {
                        Text(
                            text = "· EASY START",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            modifier = Modifier.testTag("overview_easy_badge_${slot.id}")
                        )
                    }
                    if (hasPhoto) {
                        Box(
                            modifier = Modifier
                                .background(palette.screenBright.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(3.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("overview_photo_badge_${slot.id}")
                        ) {
                            PixelIcon(
                                sprite = PixelSprites.PHOTO,
                                contentDescription = "Has local photo",
                                size = 11.dp,
                                tint = palette.inkSoft
                            )
                        }
                    }
                }
            }
            // One-thumb quick resume key (48.dp touch target)
            PixelIconButton(
                sprite = PixelSprites.PLAY,
                contentDescription = "Resume ${slot.title} for 2 minutes",
                onClick = onQuickResume,
                iconSize = 16.dp,
                tint = palette.oliveInk,
                modifier = Modifier
                    .background(palette.oliveTop, RoundedCornerShape(6.dp))
                    .border(1.5.dp, palette.oliveShadow, RoundedCornerShape(6.dp))
                    .testTag("overview_resume_${slot.id}")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = cueText,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OverviewEmptyState(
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
            text = "No active save slots",
            style = MaterialTheme.typography.titleLarge,
            color = palette.ink
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Create a slot or restore an archived cartridge.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkSoft
        )
        Spacer(modifier = Modifier.height(20.dp))
        SandConsoleKey(
            label = "VIEW ARCHIVED SLOTS",
            icon = PixelSprites.RESTORE,
            onClick = onOpenArchive,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
