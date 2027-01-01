package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.*
import com.example.ui.components.*
import com.example.ui.theme.LocalLcdPalette
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(state: ContinueUiState, vm: ContinueViewModel, outside: Outside) {
    val palette = LocalLcdPalette.current
    BackHandler(onBack = vm::back)
    Page {
        Bar("SETTINGS", vm::back, "Continue ${com.example.BuildConfig.VERSION_NAME} · no internet permission")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LcdPanel {
                Label("SCREEN")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("YELLOW", { vm.setNight(false) }, Modifier.weight(1f), selected = !state.settings.nightAmberMode)
                    Chip("DARK AMBER", { vm.setNight(true) }, Modifier.weight(1f).testTag("night"), selected = state.settings.nightAmberMode)
                }
            }
            LcdPanel {
                Label("AFTER A BREAK")
                Text("After this many days you get the easier move, and a starred card if there is one.", style = MaterialTheme.typography.bodyMedium, color = palette.inkSoft)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 3, 5, 7, 14).forEach { Chip("$it", { vm.setGapDays(it) }, Modifier.weight(1f), selected = state.settings.gapThresholdDays == it) }
                }
            }
            LcdPanel {
                Label("PRIVATE BACKUP")
                Text(
                    "Nothing here goes to Google's backup. Lose the phone and it's gone, unless you save this file. Anyone who has the file can open it.",
                    style = MaterialTheme.typography.bodyMedium, color = palette.inkSoft
                )
                Spacer(Modifier.height(8.dp))
                OliveConsoleKey("SAVE EVERYTHING", outside.export, Modifier.fillMaxWidth(), icon = PixelSprites.EXPORT, height = 50.dp)
                Spacer(Modifier.height(6.dp))
                SandConsoleKey("RESTORE FROM A FILE", outside.import, Modifier.fillMaxWidth(), icon = PixelSprites.IMPORT, height = 50.dp)
                Spacer(Modifier.height(6.dp))
                val last = state.settings.lastExportedAtEpochMs
                Text(
                    if (last == null) "Never saved." else "Last saved ${DateFormat.getDateInstance().format(Date(last))}.",
                    style = MaterialTheme.typography.bodySmall, color = palette.inkMuted
                )
            }
            Chip("HISTORY", { vm.setHistoryFilter(null); vm.open(Screen.History) }, Modifier.fillMaxWidth(), icon = PixelSprites.HISTORY)
            Chip("NOTIFICATION SETTINGS", outside.notificationSettings, Modifier.fillMaxWidth(), icon = PixelSprites.BELL)
            Spacer(Modifier.height(10.dp))
        }
    }
}
