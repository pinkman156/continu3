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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.data.GapCalculator
import com.example.data.SessionRecordEntity
import com.example.data.SlotEntity
import com.example.ui.ContinueUiState
import com.example.ui.components.LcdPanel
import com.example.ui.components.PixelIcon
import com.example.ui.components.PixelIconButton
import com.example.ui.components.PixelRule
import com.example.ui.components.PixelSprites
import com.example.ui.theme.LocalLcdPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    state: ContinueUiState,
    onSelectFilter: (String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = LocalLcdPalette.current
    val slotsById = remember(state.allSlots) { state.allSlots.associateBy { it.id } }
    val records = state.filteredHistoryRecords
    val dateFormatter = remember { SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()) }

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
                contentDescription = "Back to save slot",
                onClick = onBack,
                modifier = Modifier.testTag("history_back_button")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "HISTORY",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink
                )
                Text(
                    text = "${records.size} saved record${if (records.size == 1) "" else "s"} · nothing resets",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
        }

        PixelRule(modifier = Modifier.padding(vertical = 6.dp))

        // Filter chips per activity (including archived slots so records stay browsable)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            item {
                FilterChipLcd(
                    label = "ALL",
                    selected = state.historyFilterSlotId == null,
                    onClick = { onSelectFilter(null) }
                )
            }
            items(state.allSlots, key = { it.id }) { slot ->
                FilterChipLcd(
                    label = if (slot.isArchived) "${slot.title} (arch)" else slot.title,
                    selected = state.historyFilterSlotId == slot.id,
                    onClick = { onSelectFilter(slot.id) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (records.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PixelIcon(
                        sprite = PixelSprites.HISTORY,
                        contentDescription = null,
                        size = 36.dp,
                        tint = palette.inkMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No saved entries yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkSoft
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Every Save & Leave stays here permanently.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("history_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
            ) {
                items(records, key = { it.id }) { record ->
                    HistoryRecordCard(
                        record = record,
                        slot = slotsById[record.slotId],
                        formattedDate = dateFormatter.format(Date(record.recordedAtEpochMs))
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipLcd(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLcdPalette.current
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick),
        color = if (selected) palette.oliveTop else palette.panel.copy(alpha = 0.6f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.5.dp, if (selected) palette.ink else palette.border)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.oliveInk else palette.ink,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun HistoryRecordCard(
    record: SessionRecordEntity,
    slot: SlotEntity?,
    formattedDate: String
) {
    val palette = LocalLcdPalette.current
    LcdPanel(
        containerColor = palette.panel.copy(alpha = 0.60f),
        borderColor = palette.border,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (slot != null) {
                    PixelIcon(
                        sprite = PixelSprites.activitySprite(slot.iconKey),
                        contentDescription = null,
                        size = 16.dp,
                        tint = palette.ink
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = slot.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.ink
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (record.wasReentryAfterGap) {
                    Box(
                        modifier = Modifier
                            .background(palette.reentrySurface, RoundedCornerShape(3.dp))
                            .border(1.dp, palette.accent, RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "RETURNED AFTER ${record.gapDaysBeforeSession}D",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }
                if (record.usedTimer && record.durationSeconds > 0L) {
                    Text(
                        text = GapCalculator.formatDurationMmSs(record.durationSeconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSoft
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = formattedDate,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkMuted
        )

        if (record.whatIDid.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = record.whatIDid,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.ink
            )
        }

        if (record.nextMoveSet.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "NEXT: ${record.nextMoveSet}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSoft
            )
        }
    }
}
