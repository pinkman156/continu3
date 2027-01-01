package com.example.ui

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
import com.example.ui.components.*
import com.example.ui.theme.LocalLcdPalette
import com.example.ui.screens.*

/** Doors to other apps. MainActivity opens them. */
class Outside(
    val imagesForSlot: (String) -> Unit = {},
    val imagesForSet: (String) -> Unit = {},
    val imageForPart: (String) -> Unit = {},
    val photoForSlot: (String) -> Unit = {},
    val export: () -> Unit = {},
    val import: () -> Unit = {},
    val askForNotifications: () -> Unit = {},
    val notificationSettings: () -> Unit = {}
)

@Composable
fun ContinueApp(state: ContinueUiState, vm: ContinueViewModel, outside: Outside) {
    val palette = LocalLcdPalette.current
    val snackbars = remember { SnackbarHostState() }
    var deletingSlot by remember { mutableStateOf<SlotEntity?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let { snackbars.showSnackbar(it); vm.say(null) }
    }

    LcdScreenSurface {
        if (state.ready) key(state.screen::class, state.stack.size) {
            when (val screen = state.screen) {
                Screen.Home -> HomeScreen(state, vm)
                is Screen.Slot -> state.slot(screen.slotId)?.let { SlotScreen(it, state, vm, outside) }
                is Screen.EditSet -> state.sets.firstOrNull { it.id == screen.setId }?.let { SetScreen(it, vm, outside) }
                is Screen.Paste -> PasteScreen(screen.slotId, state, vm)
                is Screen.Viewer -> state.slot(screen.slotId)?.let { ViewerScreen(screen, it, state, vm) }
                is Screen.Done -> state.slot(screen.slotId)?.let { DoneScreen(screen, it, vm) }
                is Screen.Share -> ShareScreen(screen.images, state, vm)
                Screen.Settings -> SettingsScreen(state, vm, outside)
                Screen.History -> Inset { HistoryScreen(state, vm::setHistoryFilter, vm::back) }
                Screen.Slots -> Inset {
                    SlotsScreen(
                        state,
                        onSelectSlot = { vm.open(Screen.Slot(it)) },
                        onCreateSlot = { vm.editSlot(null) },
                        onEditSlot = vm::editSlot,
                        onMoveUp = { vm.moveSlot(it, -1) },
                        onMoveDown = { vm.moveSlot(it, 1) },
                        onArchiveSlot = { vm.setArchived(it, true) },
                        onRestoreSlot = { vm.setArchived(it, false) },
                        onDeleteSlot = { deletingSlot = it },
                        onBack = vm::back
                    )
                }
            }
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.BottomCenter) {
            SnackbarHost(snackbars, Modifier.padding(16.dp)) { data ->
                Text(
                    data.visuals.message, style = MaterialTheme.typography.bodyMedium, color = palette.screenBright,
                    modifier = Modifier.fillMaxWidth().background(palette.ink, RoundedCornerShape(6.dp)).padding(14.dp)
                )
            }
        }
    }

    deletingSlot?.let { slot ->
        Confirm(
            "Delete ${slot.title}?", "Its cards, images, reminders and history go too.", "DELETE",
            { deletingSlot = null; vm.deleteSlot(slot.id) }, { deletingSlot = null }
        )
    }
    state.editor?.let { SlotEditorDialog(it, vm::closeEditor, vm::saveEditor) }
    state.slot(state.photoViewerSlotId)?.takeIf { it.photoFileName != null }?.let { slot ->
        PhotoViewerDialog(slot, vm.photos, { outside.photoForSlot(slot.id) }, { vm.removeSlotPhoto(slot.id) }, { vm.viewPhoto(null) })
    }
}

@Composable
private fun Inset(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) { content() }
