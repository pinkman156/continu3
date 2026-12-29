package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GapCalculator
import com.example.data.SlotEntity
import com.example.ui.ContinueUiState
import com.example.ui.components.LcdPanel
import com.example.ui.components.OliveConsoleKey
import com.example.ui.components.PixelIcon
import com.example.ui.components.PixelIconButton
import com.example.ui.components.PixelRule
import com.example.ui.components.PixelSprites
import com.example.ui.theme.LocalLcdPalette

@Composable
fun SlotsScreen(
    state: ContinueUiState,
    onSelectSlot: (String) -> Unit,
    onCreateSlot: () -> Unit,
    onEditSlot: (SlotEntity) -> Unit,
    onMoveUp: (String) -> Unit,
    onMoveDown: (String) -> Unit,
    onArchiveSlot: (String) -> Unit,
    onRestoreSlot: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = LocalLcdPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelIconButton(
                sprite = PixelSprites.CHEVRON_LEFT,
                contentDescription = "Back to overview",
                onClick = onBack,
                modifier = Modifier.testTag("slots_back_button")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SAVE SLOTS",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink
                )
                Text(
                    text = "${state.activeSlots.size} active · ${state.archivedSlots.size} archived",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
            PixelIconButton(
                sprite = PixelSprites.PLUS,
                contentDescription = "Create new save slot",
                onClick = onCreateSlot,
                modifier = Modifier.testTag("create_slot_top_button")
            )
        }

        PixelRule(modifier = Modifier.padding(vertical = 6.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)
        ) {
            if (state.activeSlots.isNotEmpty()) {
                item {
                    Text(
                        text = "ACTIVE CARTRIDGES · USE ARROWS TO REORDER",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                itemsIndexed(state.activeSlots, key = { _, slot -> slot.id }) { index, slot ->
                    val isSelected = state.selectedSlot?.id == slot.id
                    val gapDays = GapCalculator.fullDaysElapsed(slot.lastSavedAtEpochMs, state.nowEpochMs)
                    ActiveSlotRowCard(
                        slot = slot,
                        isSelected = isSelected,
                        gapDays = gapDays,
                        isGapReentry = GapCalculator.isGapReentry(
                            slot.lastSavedAtEpochMs,
                            state.nowEpochMs,
                            state.settings.gapThresholdDays
                        ),
                        canMoveUp = index > 0,
                        canMoveDown = index < state.activeSlots.lastIndex,
                        onOpen = { onSelectSlot(slot.id) },
                        onMoveUp = { onMoveUp(slot.id) },
                        onMoveDown = { onMoveDown(slot.id) },
                        onEdit = { onEditSlot(slot) },
                        onArchive = { onArchiveSlot(slot.id) }
                    )
                }
            }

            if (state.archivedSlots.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "ARCHIVED (HISTORY KEPT)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                items(state.archivedSlots, key = { it.id }) { slot ->
                    ArchivedSlotRowCard(
                        slot = slot,
                        onRestore = { onRestoreSlot(slot.id) },
                        onEdit = { onEditSlot(slot) }
                    )
                }
            }
        }

        PixelRule(modifier = Modifier.padding(vertical = 8.dp))
        OliveConsoleKey(
            label = "NEW SAVE SLOT",
            icon = PixelSprites.PLUS,
            onClick = onCreateSlot,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("new_slot_bottom_button"),
            height = 56.dp
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ActiveSlotRowCard(
    slot: SlotEntity,
    isSelected: Boolean,
    gapDays: Int?,
    isGapReentry: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onOpen: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit
) {
    val palette = LocalLcdPalette.current
    LcdPanel(
        containerColor = if (isSelected) palette.reentrySurface else palette.panel.copy(alpha = 0.62f),
        borderColor = if (isSelected) palette.ink else palette.border,
        borderWidth = if (isSelected) 2.dp else 1.5.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onOpen)
            .testTag("slot_row_${slot.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .background(palette.panelDeep, RoundedCornerShape(5.dp))
                    .border(1.dp, palette.ink, RoundedCornerShape(5.dp))
                    .padding(8.dp)
            ) {
                PixelIcon(
                    sprite = PixelSprites.activitySprite(slot.iconKey),
                    contentDescription = null,
                    size = 22.dp,
                    tint = palette.ink
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = slot.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!slot.photoFileName.isNullOrBlank()) {
                        PixelIcon(
                            sprite = PixelSprites.PHOTO,
                            contentDescription = "Has photo",
                            size = 13.dp,
                            tint = palette.inkMuted
                        )
                    }
                }
                val meta = buildString {
                    append(
                        when (gapDays) {
                            null -> "new"
                            0 -> "today"
                            else -> "${gapDays}d ago"
                        }
                    )
                    if (isGapReentry) append(" · easy start")
                    append(" · ${slot.totalSessions} saved")
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = slot.nextMove.ifBlank { "No move set yet." },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelIconButton(
                    sprite = PixelSprites.CHEVRON_UP,
                    contentDescription = "Move ${slot.title} up",
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    iconSize = 18.dp,
                    modifier = Modifier.testTag("move_up_${slot.id}")
                )
                PixelIconButton(
                    sprite = PixelSprites.CHEVRON_DOWN,
                    contentDescription = "Move ${slot.title} down",
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    iconSize = 18.dp,
                    modifier = Modifier.testTag("move_down_${slot.id}")
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelIconButton(
                    sprite = PixelSprites.EDIT,
                    contentDescription = "Edit ${slot.title}",
                    onClick = onEdit,
                    iconSize = 18.dp
                )
                PixelIconButton(
                    sprite = PixelSprites.ARCHIVE,
                    contentDescription = "Archive ${slot.title}",
                    onClick = onArchive,
                    iconSize = 18.dp,
                    modifier = Modifier.testTag("archive_slot_${slot.id}")
                )
            }
        }
    }
}

@Composable
private fun ArchivedSlotRowCard(
    slot: SlotEntity,
    onRestore: () -> Unit,
    onEdit: () -> Unit
) {
    val palette = LocalLcdPalette.current
    LcdPanel(
        containerColor = palette.screen.copy(alpha = 0.45f),
        borderColor = palette.border,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PixelIcon(
                sprite = PixelSprites.activitySprite(slot.iconKey),
                contentDescription = null,
                size = 20.dp,
                tint = palette.inkMuted
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkSoft
                )
                Text(
                    text = "${slot.totalSessions} session${if (slot.totalSessions == 1) "" else "s"} preserved",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
            PixelIconButton(
                sprite = PixelSprites.EDIT,
                contentDescription = "Edit ${slot.title}",
                onClick = onEdit,
                iconSize = 16.dp,
                tint = palette.inkMuted
            )
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(role = Role.Button, onClick = onRestore)
                    .testTag("restore_slot_${slot.id}"),
                color = palette.sandTop,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.5.dp, palette.ink)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PixelIcon(
                        sprite = PixelSprites.RESTORE,
                        contentDescription = null,
                        size = 14.dp,
                        tint = palette.ink
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "RESTORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.ink
                    )
                }
            }
        }
    }
}
