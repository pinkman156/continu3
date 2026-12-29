package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.ContinueUiState
import com.example.ui.components.LcdPanel
import com.example.ui.components.OliveConsoleKey
import com.example.ui.components.PixelIcon
import com.example.ui.components.PixelIconButton
import com.example.ui.components.PixelRule
import com.example.ui.components.PixelSprites
import com.example.ui.components.SandConsoleKey
import com.example.ui.theme.LocalLcdPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    state: ContinueUiState,
    onUpdateGapDays: (Int) -> Unit,
    onSetNightAmberMode: (Boolean) -> Unit,
    onSetOnRampChimeEnabled: (Boolean) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = LocalLcdPalette.current
    val dayPresets = listOf(1, 2, 3, 5, 7, 14, 30)
    val exportDateFormatter = remember { SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()) }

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
                modifier = Modifier.testTag("settings_back_button")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SETTINGS & BACKUP",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.ink
                )
                Text(
                    text = "CONTINUE v1.1 · NO NETWORK PERMISSION",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
        }

        PixelRule(modifier = Modifier.padding(vertical = 6.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(modifier = Modifier.height(2.dp))

            // LCD Display & Sound
            LcdPanel(
                containerColor = palette.panel.copy(alpha = 0.65f),
                borderColor = palette.ink,
                borderWidth = 1.5.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "LCD DISPLAY",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isNight = state.settings.nightAmberMode
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                            .clickable(role = Role.Button) { onSetNightAmberMode(false) }
                            .testTag("theme_day_butter_button"),
                        color = if (!isNight) palette.oliveTop else palette.screenBright.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.5.dp, if (!isNight) palette.ink else palette.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "DAY BUTTER",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!isNight) palette.oliveInk else palette.ink
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                            .clickable(role = Role.Button) { onSetNightAmberMode(true) }
                            .testTag("theme_night_amber_button"),
                        color = if (isNight) palette.oliveTop else palette.screenBright.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.5.dp, if (isNight) palette.ink else palette.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            PixelIcon(
                                sprite = PixelSprites.MOON,
                                contentDescription = null,
                                size = 13.dp,
                                tint = if (isNight) palette.oliveInk else palette.ink
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "WARM AMBER",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isNight) palette.oliveInk else palette.ink
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "2:00 ON-RAMP CHIME",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.ink
                        )
                        Text(
                            text = "Soft retro beep + haptic pulse when 2 minutes finish.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSoft
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val chimeOn = state.settings.onRampChimeEnabled
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(role = Role.Button) { onSetOnRampChimeEnabled(!chimeOn) }
                            .testTag("toggle_chime_button"),
                        color = if (chimeOn) palette.oliveTop else palette.screenBright.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.5.dp, if (chimeOn) palette.ink else palette.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PixelIcon(
                                sprite = PixelSprites.SOUND,
                                contentDescription = null,
                                size = 14.dp,
                                tint = if (chimeOn) palette.oliveInk else palette.ink
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (chimeOn) "ON" else "MUTE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (chimeOn) palette.oliveInk else palette.ink
                            )
                        }
                    }
                }
            }

            // Configurable gap threshold (default 3 days)
            LcdPanel(
                containerColor = palette.panel.copy(alpha = 0.65f),
                borderColor = palette.ink,
                borderWidth = 1.5.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "RE-ENTRY GAP THRESHOLD",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "After ${state.settings.gapThresholdDays} day${if (state.settings.gapThresholdDays == 1) "" else "s"} without a save, show the easiest re-entry action first. No streaks, overdue labels, or resets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSoft
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(dayPresets) { days ->
                        val selected = state.settings.gapThresholdDays == days
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(role = Role.Button) { onUpdateGapDays(days) }
                                .testTag("gap_preset_${days}"),
                            color = if (selected) palette.oliveTop else palette.screenBright.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.5.dp, if (selected) palette.ink else palette.border)
                        ) {
                            Text(
                                text = "${days}d",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.oliveInk else palette.ink,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            // Versioned JSON export & duplicate-free import via Android document picker
            LcdPanel(
                containerColor = palette.panel.copy(alpha = 0.65f),
                borderColor = palette.ink,
                borderWidth = 1.5.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "VERSIONED JSON BACKUP (V1)",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                val lastBackupLabel = state.settings.lastExportedAtEpochMs?.let { ts ->
                    "Last exported: ${exportDateFormatter.format(Date(ts))}"
                } ?: "Last exported: never"
                Text(
                    text = lastBackupLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSoft,
                    modifier = Modifier.testTag("last_backup_date_text")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Text only — local reference photos are excluded from JSON backups and remain on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.accent,
                    modifier = Modifier.testTag("backup_excludes_photos_notice")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Re-importing the same file skips duplicate slots and history entries automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSoft
                )
                Spacer(modifier = Modifier.height(14.dp))
                OliveConsoleKey(
                    label = "EXPORT JSON BACKUP",
                    icon = PixelSprites.EXPORT,
                    onClick = onExportJson,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_json_button"),
                    height = 54.dp
                )
                Spacer(modifier = Modifier.height(10.dp))
                SandConsoleKey(
                    label = "IMPORT JSON BACKUP",
                    icon = PixelSprites.IMPORT,
                    onClick = onImportJson,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_json_button"),
                    height = 50.dp
                )

                val importMsg = state.lastImportMessage
                if (!importMsg.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = palette.screenBright.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(
                            1.dp,
                            if (state.lastImportIsError) palette.accent else palette.ink
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = importMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.ink,
                            modifier = Modifier
                                .padding(10.dp)
                                .testTag("import_status_text")
                        )
                    }
                }
            }

            // Local device storage summary
            LcdPanel(
                containerColor = palette.screen.copy(alpha = 0.50f),
                borderColor = palette.border,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "DEVICE STORAGE · CONTINUE v1.1",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSoft
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Slots: ${state.allSlots.size} (${state.archivedSlots.size} archived) · History records: ${state.allRecords.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.ink
                )
                val kb = (state.photoStats.totalBytes / 1024L).coerceAtLeast(0L)
                Text(
                    text = "Local photos: ${state.photoStats.fileCount} file${if (state.photoStats.fileCount == 1) "" else "s"} (${kb} KB) · private app storage",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Permissions requested: none. Photos use the system photo picker and backups use the system document picker.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
