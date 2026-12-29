package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ConsoleScreen
import com.example.ui.ContinueViewModel
import com.example.ui.components.LcdScreenSurface
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PhotoViewerDialog
import com.example.ui.screens.SaveSessionSheet
import com.example.ui.screens.SaveSlotScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SlotEditorDialog
import com.example.ui.screens.SlotsScreen
import com.example.ui.theme.ContinueTheme
import com.example.ui.theme.LocalLcdPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: ContinueViewModel by viewModels {
        ContinueViewModel.Factory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.Transparent.toArgb(),
                Color.Transparent.toArgb()
            ),
            navigationBarStyle = SystemBarStyle.light(
                Color.Transparent.toArgb(),
                Color.Transparent.toArgb()
            )
        )
        setContent {
            ContinueTheme {
                ContinueApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshClock()
    }
}

@Composable
private fun ContinueApp(viewModel: ContinueViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalLcdPalette.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingPhotoSlotId by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android system Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slotId = pendingPhotoSlotId
        pendingPhotoSlotId = null
        if (uri != null && slotId != null) {
            viewModel.attachPickedPhoto(slotId, uri)
        }
    }

    // Zero-permission SAF document picker for JSON export
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }

    // Zero-permission SAF document picker for JSON import
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUri(uri)
        }
    }

    val launchPhotoPicker: (String) -> Unit = { slotId ->
        pendingPhotoSlotId = slotId
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        viewModel.consumeStatusMessage()
    }

    LcdScreenSurface {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = state.currentScreen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "console_screen_switch",
                modifier = Modifier.fillMaxSize()
            ) { screen ->
                when (screen) {
                    ConsoleScreen.HOME -> SaveSlotScreen(
                        state = state,
                        photoStorage = viewModel.photoStorage,
                        onResume = viewModel::startResumeOnRamp,
                        onKeepGoing = viewModel::keepGoing,
                        onTogglePause = viewModel::togglePauseTimer,
                        onCancelTimer = viewModel::cancelActiveTimer,
                        onSaveAndLeave = { viewModel.openSaveSheet() },
                        onPrevSlot = { viewModel.selectAdjacentSlot(-1) },
                        onNextSlot = { viewModel.selectAdjacentSlot(1) },
                        onPickPhoto = launchPhotoPicker,
                        onOpenPhotoViewer = viewModel::openPhotoViewer,
                        onNavigate = viewModel::navigateTo,
                        onCreateSlot = viewModel::openCreateSlotEditor,
                        onEditSlot = viewModel::openEditSlotEditor
                    )

                    ConsoleScreen.HISTORY -> HistoryScreen(
                        state = state,
                        onSelectFilter = viewModel::setHistoryFilter,
                        onBack = viewModel::navigateHome
                    )

                    ConsoleScreen.SLOTS -> SlotsScreen(
                        state = state,
                        onSelectSlot = viewModel::selectSlot,
                        onCreateSlot = viewModel::openCreateSlotEditor,
                        onEditSlot = viewModel::openEditSlotEditor,
                        onArchiveSlot = viewModel::archiveSlot,
                        onRestoreSlot = viewModel::restoreSlot,
                        onBack = viewModel::navigateHome
                    )

                    ConsoleScreen.SETTINGS -> SettingsScreen(
                        state = state,
                        onUpdateGapDays = viewModel::updateGapThresholdDays,
                        onExportJson = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exportLauncher.launch("continue-backup-$stamp.json")
                        },
                        onImportJson = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onBack = viewModel::navigateHome
                    )
                }
            }

            // Calm toast/snackbar anchored cleanly inside safe area
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) { data ->
                Snackbar(
                    containerColor = palette.ink,
                    contentColor = palette.oliveInk,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = data.visuals.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.oliveInk
                    )
                }
            }
        }
    }

    // 10-second Save & Leave sheet
    if (state.isSaveSheetVisible) {
        val saveSlot = state.allSlots.firstOrNull { it.id == state.saveSheetSlotId }
            ?: state.selectedSlot
        if (saveSlot != null) {
            val timedSecs = state.activeSession
                ?.takeIf { it.slotId == saveSlot.id }
                ?.let { it.elapsedActiveMs(state.nowEpochMs) / 1000L }
            SaveSessionSheet(
                slot = saveSlot,
                elapsedSecondsIfTimed = timedSecs,
                onDismiss = viewModel::closeSaveSheet,
                onPickPhoto = { launchPhotoPicker(saveSlot.id) },
                onSave = { whatIDid, nextMove, easiest ->
                    viewModel.commitSaveSession(
                        slotId = saveSlot.id,
                        whatIDid = whatIDid,
                        nextMove = nextMove,
                        easiestAction = easiest
                    )
                }
            )
        }
    }

    // Create / edit save slot dialog
    state.editorState?.let { editor ->
        SlotEditorDialog(
            initial = editor,
            onDismiss = viewModel::closeSlotEditor,
            onSave = viewModel::saveSlotEditor
        )
    }

    // Local photo viewer dialog
    state.photoViewerSlotId?.let { slotId ->
        val slot = state.allSlots.firstOrNull { it.id == slotId }
        if (slot != null && !slot.photoFileName.isNullOrBlank()) {
            PhotoViewerDialog(
                slot = slot,
                photoStorage = viewModel.photoStorage,
                onReplacePhoto = { launchPhotoPicker(slot.id) },
                onRemovePhoto = { viewModel.removeSlotPhoto(slot.id) },
                onDismiss = viewModel::closePhotoViewer
            )
        } else {
            viewModel.closePhotoViewer()
        }
    }
}
