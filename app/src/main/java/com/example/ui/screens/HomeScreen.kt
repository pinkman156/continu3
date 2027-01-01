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

@Composable
fun HomeScreen(state: ContinueUiState, vm: ContinueViewModel) {
    val palette = LocalLcdPalette.current
    Page {
        Bar("CONTINUE", onBack = null) {
            PixelIconButton(PixelSprites.SLOTS, "Slots", { vm.open(Screen.Slots) }, Modifier.testTag("nav_slots"))
            PixelIconButton(PixelSprites.SETTINGS, "Settings", { vm.open(Screen.Settings) }, Modifier.testTag("nav_settings"))
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
            items(state.activeSlots, key = { it.id }) { slot ->
                HomeSlot(slot, state, vm)
            }
            item {
                Chip("NEW SLOT", { vm.editSlot(null) }, Modifier.fillMaxWidth().testTag("new_slot"), icon = PixelSprites.PLUS)
            }
        }
    }
}

@Composable
private fun HomeSlot(slot: SlotEntity, state: ContinueUiState, vm: ContinueViewModel) {
    val palette = LocalLcdPalette.current
    val waiting = FutureRules.isWaiting(slot, state.now)
    val locked = waiting && state.sets.any { it.id == slot.goSetId && it.hasEnding }
    LcdPanel(
        Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button) { vm.open(Screen.Slot(slot.id)) }.testTag("slot_${slot.id}"),
        containerColor = if (waiting) palette.reentrySurface else palette.panel.copy(alpha = 0.68f),
        borderColor = if (waiting) palette.ink else palette.border
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SlotIcon(slot, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(slot.title, style = MaterialTheme.typography.titleLarge, color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    state.move(slot).ifBlank { "No first move yet." }, style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            if (!waiting) {
                Spacer(Modifier.width(8.dp))
                PixelIconButton(
                    PixelSprites.PLAY, "Show me ${slot.title}", { vm.showFuture(slot.id) },
                    Modifier.background(palette.oliveTop, RoundedCornerShape(6.dp))
                        .border(1.5.dp, palette.oliveShadow, RoundedCornerShape(6.dp)).testTag("play_${slot.id}"),
                    iconSize = 18.dp, tint = palette.oliveInk
                )
            }
        }
        if (waiting) {
            Spacer(Modifier.height(12.dp))
            if (locked) {
                Text("The ending is waiting for you.", style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OliveConsoleKey("I DID IT", { vm.didIt(slot.id) }, Modifier.weight(1f).testTag("did_${slot.id}"), height = 50.dp)
                SandConsoleKey("SHOW ME", { vm.showFuture(slot.id) }, Modifier.weight(1f), height = 50.dp)
            }
        }
    }
}

@Composable
fun SlotIcon(slot: SlotEntity, size: Dp) {
    val palette = LocalLcdPalette.current
    Box(
        Modifier.size(size).background(palette.panelDeep, RoundedCornerShape(6.dp)).border(1.5.dp, palette.ink, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) { PixelIcon(PixelSprites.activitySprite(slot.iconKey), contentDescription = null, size = size * 0.58f, tint = palette.ink) }
}

@Composable
fun SlotScreen(slot: SlotEntity, state: ContinueUiState, vm: ContinueViewModel, outside: Outside) {
    val palette = LocalLcdPalette.current
    val sets = state.setsFor(slot.id)
    BackHandler(onBack = vm::back)
    Page {
        Bar(slot.title.uppercase(), vm::back) {
            PixelIconButton(PixelSprites.HISTORY, "History", { vm.setHistoryFilter(slot.id); vm.open(Screen.History) })
            PixelIconButton(PixelSprites.EDIT, "Edit ${slot.title}", { vm.editSlot(slot) }, Modifier.testTag("edit_slot"))
        }
        LazyColumn(Modifier.weight(1f).testTag("slot_list"), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
            item {
                LcdPanel(borderColor = palette.ink) {
                    Label("FIRST MOVE")
                    Spacer(Modifier.height(4.dp))
                    Text(state.move(slot).ifBlank { "Tap the pencil to set one." }, style = MaterialTheme.typography.titleLarge, color = palette.ink)
                    if (slot.lastDid.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Label("WHERE I STOPPED")
                        Spacer(Modifier.height(2.dp))
                        Text(slot.lastDid, style = MaterialTheme.typography.bodyMedium, color = palette.inkSoft)
                    }
                }
            }
            item { Spacer(Modifier.height(6.dp)); Label("CARDS") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("IMAGES", { outside.imagesForSlot(slot.id) }, Modifier.weight(1f).testTag("add_images"), icon = PixelSprites.PHOTO)
                    Chip("PASTE", { vm.openPaste(slot.id) }, Modifier.weight(1f).testTag("add_paste"), icon = PixelSprites.IMPORT)
                    Chip("WRITE", { vm.newSet(slot.id) }, Modifier.weight(1f).testTag("add_write"), icon = PixelSprites.EDIT)
                }
            }
            if (sets.isEmpty()) item {
                Text(
                    "Pick a few images in order and they become one set. The last one stays locked until you've done it.",
                    style = MaterialTheme.typography.bodyMedium, color = palette.inkSoft
                )
            }
            items(sets, key = { it.id }) { set -> SetRow(set, vm) }
            item { Spacer(Modifier.height(6.dp)); Label("REMINDERS") }
            if (!state.notificationsOn && state.reminders.any { it.slotId == slot.id }) item {
                LcdPanel(containerColor = palette.reentrySurface, borderColor = palette.ink) {
                    Text("Notifications are off, so these can't reach you.", style = MaterialTheme.typography.bodyMedium, color = palette.ink)
                    Spacer(Modifier.height(8.dp))
                    Chip("TURN ON", outside.notificationSettings, selected = true)
                }
            }
            items(state.reminders.filter { it.slotId == slot.id }, key = { it.id }) { ReminderRow(it, vm) }
            item {
                val context = LocalContext.current
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("ADD A TIME", {
                        if (!state.notificationsOn) outside.askForNotifications()
                        pickTime(context, 18 * 60) { vm.addReminder(slot.id, it) }
                    }, Modifier.weight(1f).testTag("add_reminder"), icon = PixelSprites.BELL)
                    Chip("TRY ONE NOW", {
                        if (!state.notificationsOn) outside.askForNotifications() else vm.testReminder(slot.id)
                    }, Modifier.weight(1f).testTag("test_reminder"))
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                if (slot.photoFileName != null) SlotPhotoPreview(slot.photoFileName, vm.photos, "Photo for ${slot.title}", { vm.viewPhoto(slot.id) })
                else Chip("ADD A PHOTO OF YOUR REAL ${slot.title.uppercase()}", { outside.photoForSlot(slot.id) }, Modifier.fillMaxWidth(), icon = PixelSprites.CAMERA)
            }
        }
        PixelRule(Modifier.padding(top = 4.dp, bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OliveConsoleKey("SHOW ME", { vm.showFuture(slot.id) }, Modifier.weight(1f).testTag("show_me"), icon = PixelSprites.PLAY, height = 56.dp)
            SandConsoleKey("I DID IT", { vm.didIt(slot.id) }, Modifier.weight(1f).testTag("did_it"), height = 56.dp)
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun SetRow(set: FutureSet, vm: ContinueViewModel) {
    val palette = LocalLcdPalette.current
    val first = set.filled.firstOrNull()
    LcdPanel(
        Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button) { vm.open(Screen.EditSet(set.id)) }.testTag("set_${set.id}"),
        contentPadding = PaddingValues(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (first?.imageFile != null) {
                Thumb(first.imageFile, vm.cards, Modifier.size(54.dp, 72.dp))
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                val line = first?.text.orEmpty()
                if (line.isNotBlank()) Text(line, style = MaterialTheme.typography.bodyMedium, color = palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (set.hasEnding) "${set.filled.size} PARTS · ENDING LOCKED" else "SINGLE",
                    style = MaterialTheme.typography.labelSmall, color = palette.inkMuted
                )
            }
            StarButton(set, vm)
        }
    }
}

@Composable
fun StarButton(set: FutureSet, vm: ContinueViewModel) = PixelIconButton(
    if (set.set.starred) PixelSprites.STAR else PixelSprites.STAR_EMPTY,
    if (set.set.starred) "Starred" else "Star",
    { vm.star(set.id, !set.set.starred) }, Modifier.testTag("star_${set.id}")
)

private fun pickTime(context: android.content.Context, minute: Int, onPick: (Int) -> Unit) =
    android.app.TimePickerDialog(context, { _, h, m -> onPick(h * 60 + m) }, minute / 60, minute % 60, true).show()

@Composable
private fun ReminderRow(reminder: ReminderEntity, vm: ContinueViewModel) {
    val palette = LocalLcdPalette.current
    val context = LocalContext.current
    LcdPanel(contentPadding = PaddingValues(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 10.dp), modifier = Modifier.testTag("reminder")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                ReminderRules.clock(reminder.minuteOfDay), style = MaterialTheme.typography.headlineMedium,
                color = if (reminder.enabled) palette.ink else palette.inkMuted,
                modifier = Modifier.weight(1f).clickable { pickTime(context, reminder.minuteOfDay) { vm.putReminder(reminder.copy(minuteOfDay = it)) } }.padding(vertical = 8.dp)
            )
            Chip(if (reminder.enabled) "ON" else "OFF", { vm.putReminder(reminder.copy(enabled = !reminder.enabled)) }, selected = reminder.enabled)
            PixelIconButton(PixelSprites.TRASH, "Delete reminder", { vm.removeReminder(reminder.id) })
        }
        Row(Modifier.padding(end = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            java.time.DayOfWeek.entries.forEach { day ->
                val on = ReminderRules.isOn(reminder.daysMask, day)
                val bit = 1 shl (day.value - 1)
                Box(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(5.dp))
                        .background(if (on) palette.panelDeep else Color.Transparent)
                        .border(1.dp, if (on) palette.ink else palette.border, RoundedCornerShape(5.dp))
                        .clickable { vm.putReminder(reminder.copy(daysMask = reminder.daysMask xor bit)) },
                    contentAlignment = Alignment.Center
                ) { Text(day.name.take(2), style = MaterialTheme.typography.labelSmall, color = if (on) palette.ink else palette.inkMuted) }
            }
        }
    }
}
