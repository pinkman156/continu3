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

/** One set, saved as you change it. There is no draft to lose if the app is closed. */
@Composable
fun SetScreen(set: FutureSet, vm: ContinueViewModel, outside: Outside) {
    val palette = LocalLcdPalette.current
    var asking by remember { mutableStateOf(false) }
    BackHandler(onBack = vm::back)
    Page {
        Bar(if (set.parts.size > 1) "SET" else "CARD", vm::back, "Saved as you go") {
            StarButton(set, vm)
            PixelIconButton(PixelSprites.TRASH, "Delete", { asking = true }, Modifier.testTag("delete_set"))
        }
        LazyColumn(Modifier.weight(1f).testTag("parts"), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
            itemsIndexed(set.parts, key = { _, p -> p.id }) { i, part ->
                PartEditor(part, i, set.parts.size, vm, outside)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("MORE IMAGES", { outside.imagesForSet(set.id) }, Modifier.weight(1f), icon = PixelSprites.PHOTO)
                    Chip("MORE TEXT", { vm.addPart(set.id) }, Modifier.weight(1f).testTag("add_part"), icon = PixelSprites.PLUS)
                }
            }
            item {
                Text(
                    "With two parts or more, the last one is the ending. A star means you get it after a few days away.",
                    style = MaterialTheme.typography.bodyMedium, color = palette.inkMuted
                )
            }
        }
        PixelRule(Modifier.padding(top = 4.dp, bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SandConsoleKey("PREVIEW", { vm.preview(set) }, Modifier.weight(1f).testTag("preview"), height = 54.dp, enabled = set.filled.isNotEmpty())
            OliveConsoleKey("DONE", vm::back, Modifier.weight(1f).testTag("set_done"), icon = PixelSprites.CHECK, height = 54.dp)
        }
        Spacer(Modifier.height(10.dp))
    }
    if (asking) Confirm("Delete this?", "Its text and images go with it.", "DELETE", { asking = false; vm.deleteSet(set.id) }, { asking = false })
}

@Composable
private fun PartEditor(part: FuturePartEntity, index: Int, count: Int, vm: ContinueViewModel, outside: Outside) {
    val palette = LocalLcdPalette.current
    val isEnding = count > 1 && index == count - 1
    var text by rememberSaveable(part.id) { mutableStateOf(part.text) }
    var open by rememberSaveable(part.id) { mutableStateOf(part.isEmpty) }
    LcdPanel(contentPadding = PaddingValues(12.dp), borderColor = if (isEnding) palette.ink else palette.border) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(if (isEnding) "ENDING · LOCKED UNTIL DONE" else if (count > 1) "PART ${index + 1}" else "CARD", Modifier.weight(1f))
            if (count > 1) {
                PixelIconButton(PixelSprites.CHEVRON_UP, "Move up", { vm.movePart(part.id, -1) }, Modifier.testTag("up_$index"), enabled = index > 0, iconSize = 16.dp)
                PixelIconButton(PixelSprites.CHEVRON_DOWN, "Move down", { vm.movePart(part.id, 1) }, enabled = index < count - 1, iconSize = 16.dp)
                PixelIconButton(PixelSprites.CLOSE, "Remove part", { vm.removePart(part.id) }, iconSize = 14.dp)
            }
        }
        if (isEnding && !open) {
            Chip("HIDDEN. TAP TO SEE OR EDIT", { open = true }, Modifier.fillMaxWidth().testTag("peek"))
            return@LcdPanel
        }
        Row {
            if (part.imageFile != null) {
                Thumb(part.imageFile, vm.cards, Modifier.size(90.dp, 160.dp))
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(
                    text, { text = it; vm.setPartText(part.id, it) }, if (part.imageFile != null) "A line over it, if you want" else "One line, or a whole scene",
                    Modifier.testTag("text_$index"), minLines = 2
                )
                Chip(if (part.imageFile == null) "ADD IMAGE" else "CHANGE IMAGE", { outside.imageForPart(part.id) }, icon = PixelSprites.PHOTO)
                if (part.imageFile != null) Chip("REMOVE IMAGE", { vm.clearPartImage(part.id) })
            }
        }
    }
}

@Composable
fun PasteScreen(slotId: String?, state: ContinueUiState, vm: ContinueViewModel) {
    val palette = LocalLcdPalette.current
    var target by rememberSaveable { mutableStateOf(slotId ?: state.activeSlots.firstOrNull()?.id.orEmpty()) }
    val blocks = state.pasteBlocks
    BackHandler { if (blocks.isEmpty()) vm.back() else vm.clearPaste() }
    Page {
        Bar(
            if (blocks.isEmpty()) "PASTE" else "CHECK THE CARDS", { if (blocks.isEmpty()) vm.back() else vm.clearPaste() },
            if (blocks.isEmpty()) null else "Nothing is saved yet"
        )
        if (blocks.isEmpty()) {
            Field(
                state.pasteText, vm::setPasteText, "Paste everything here, in any format.\n\n--- between parts and === between stories always works.",
                Modifier.weight(1f).testTag("paste_field"), minLines = 8, maxLines = Int.MAX_VALUE
            )
            Spacer(Modifier.height(10.dp))
            OliveConsoleKey("SPLIT INTO CARDS", vm::readPaste, Modifier.fillMaxWidth().testTag("read_paste"), height = 56.dp, enabled = state.pasteText.isNotBlank())
        } else {
            var editing by remember { mutableStateOf(-1) }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                itemsIndexed(blocks) { i, block ->
                    if (i > 0) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip(if (block.startsSet) "JOIN AS NEXT PART" else "MAKE IT A NEW CARD", { vm.toggleSetStart(i) }, Modifier.weight(1f).testTag("toggle_$i"))
                        Chip("MERGE TEXT", { editing = -1; vm.mergeUp(i) })
                    }
                    if (block.startsSet || i == 0) Label("CARD ${blocks.take(i + 1).count { it.startsSet }}", Modifier.padding(top = 6.dp, bottom = 2.dp))
                    val lastOfSet = !block.startsSet && blocks.getOrNull(i + 1)?.startsSet != false
                    LcdPanel(contentPadding = PaddingValues(12.dp), borderColor = if (block.startsSet) palette.ink else palette.border) {
                        if (editing == i) Field(block.text, { vm.editBlock(i, it) }, "", maxLines = 12)
                        else Text(
                            if (lastOfSet) "Ending. Hidden so it stays a surprise." else block.text, style = MaterialTheme.typography.bodyMedium,
                            color = if (lastOfSet) palette.inkMuted else palette.ink, maxLines = 4, overflow = TextOverflow.Ellipsis
                        )
                        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip(if (editing == i) "OK" else "EDIT", { editing = if (editing == i) -1 else i })
                            if (Regex("\\n[ \\t]*\\n").containsMatchIn(block.text)) Chip("SPLIT", { editing = -1; vm.splitBlock(i) })
                            Spacer(Modifier.weight(1f))
                            PixelIconButton(PixelSprites.TRASH, "Bin", { editing = -1; vm.binBlock(i) })
                        }
                    }
                }
            }
            if (slotId == null) Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.activeSlots.take(4).forEach { Chip(it.title.uppercase(), { target = it.id }, selected = target == it.id) }
            }
            Spacer(Modifier.height(6.dp))
            val cards = PasteParser.sets(blocks).size
            OliveConsoleKey(
                if (cards == 1) "SAVE 1 CARD" else "SAVE $cards CARDS", { vm.savePaste(target) },
                Modifier.fillMaxWidth().testTag("save_paste"), icon = PixelSprites.CHECK, height = 56.dp, enabled = target.isNotEmpty()
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun ShareScreen(images: List<String>, state: ContinueUiState, vm: ContinueViewModel) {
    val palette = LocalLcdPalette.current
    BackHandler(onBack = vm::back)
    Page {
        Bar("WHERE DOES IT GO?", vm::back, if (images.size == 1) "1 image" else "${images.size} images, in this order")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(images) { Thumb(it, vm.cards, Modifier.size(72.dp, 128.dp)) } }
            }
            items(state.activeSlots, key = { it.id }) { slot ->
                OliveConsoleKey("NEW FOR ${slot.title.uppercase()}", { vm.shareToSlot(slot.id) }, Modifier.fillMaxWidth().testTag("share_${slot.id}"), height = 54.dp)
            }
            val sets = state.sets.filter { s -> state.activeSlots.any { it.id == s.set.slotId } }
            if (sets.isNotEmpty()) item { Label("OR ADD TO A CARD", Modifier.padding(top = 8.dp)) }
            items(sets, key = { it.id }) { set ->
                LcdPanel(Modifier.clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button) { vm.shareToSet(set) }.testTag("share_set_${set.id}"), contentPadding = PaddingValues(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val first = set.filled.firstOrNull()
                        if (first?.imageFile != null) { Thumb(first.imageFile, vm.cards, Modifier.size(42.dp, 56.dp)); Spacer(Modifier.width(10.dp)) }
                        Column {
                            Text(state.slot(set.set.slotId)?.title.orEmpty(), style = MaterialTheme.typography.labelMedium, color = palette.inkSoft)
                            Text(first?.text?.ifBlank { null } ?: "${set.filled.size} images", style = MaterialTheme.typography.bodyMedium, color = palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
