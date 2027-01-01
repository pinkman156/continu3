package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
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

private val Cream = Color(0xFFF8F2D2)
private val Night = Color(0xFF14160F)

/** A picture or words filling the whole screen, with a deck of controls at the bottom. */
@Composable
private fun FullCard(part: FuturePartEntity?, vm: ContinueViewModel, top: @Composable () -> Unit, deck: @Composable ColumnScope.(Color) -> Unit) {
    val palette = LocalLcdPalette.current
    val picture = rememberPicture(part?.imageFile, vm.cards, PhotoStorage.CARDS_MAX_EDGE_PX)
    val onPicture = part?.imageFile != null
    val ink = if (onPicture) Cream else palette.ink
    Box(Modifier.fillMaxSize().then(if (onPicture) Modifier.background(Night) else Modifier)) {
        if (picture != null) {
            // Tall pictures fill the screen. Wide ones are shown whole, near the top.
            val tall = picture.height > picture.width * 1.3f
            Image(
                picture.asImageBitmap(), null,
                if (tall) Modifier.fillMaxSize() else Modifier.fillMaxWidth().padding(top = 110.dp).heightIn(max = 560.dp),
                contentScale = if (tall) ContentScale.Crop else ContentScale.Fit
            )
        }
        if (onPicture) {
            Box(Modifier.fillMaxWidth().height(130.dp).background(Brush.verticalGradient(listOf(Night.copy(alpha = 0.6f), Color.Transparent))))
            Box(
                Modifier.fillMaxWidth().fillMaxHeight(0.46f).align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(0f to Color.Transparent, 0.5f to Night.copy(alpha = 0.66f), 1f to Night.copy(alpha = 0.95f)))
            )
        }
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp)) {
            top()
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = if (onPicture) Alignment.BottomStart else Alignment.CenterStart) {
                val words = part?.text.orEmpty()
                if (words.isNotBlank()) {
                    val size = when { words.length <= 70 -> 34; words.length <= 180 -> 25; words.length <= 450 -> 20; else -> 17 }
                    val scroll = remember(part?.id) { ScrollState(0) }
                    Column(Modifier.then(if (onPicture) Modifier.heightIn(max = 240.dp) else Modifier).verticalScroll(scroll).padding(vertical = 12.dp)) {
                        Text(
                            words, color = ink, modifier = Modifier.testTag("card_text"),
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = (if (onPicture) minOf(size, 26) else size).sp, lineHeight = (size * 1.3f).sp)
                        )
                    }
                }
            }
            deck(ink)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun ViewerScreen(viewer: Screen.Viewer, slot: SlotEntity, state: ContinueUiState, vm: ContinueViewModel) {
    val step = viewer.steps.getOrNull(viewer.index)
    val set = state.sets.firstOrNull { it.id == step?.setId }
    var asking by remember { mutableStateOf(false) }
    val last = viewer.index >= viewer.steps.lastIndex
    BackHandler(onBack = vm::back)
    FullCard(step?.part, vm, top = {
        val ink = if (step?.part?.imageFile != null) Cream else LocalLcdPalette.current.ink
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    viewer.preview -> "PREVIEW ${viewer.index + 1}/${viewer.steps.size}"
                    viewer.index == 0 -> slot.title.uppercase()
                    viewer.index == 1 -> "YOU SURE YOU DON'T WANT THIS?"
                    else -> "REALLY?"
                },
                style = MaterialTheme.typography.labelLarge, color = ink, modifier = Modifier.weight(1f).testTag("viewer_title")
            )
            if (!viewer.preview && set != null) {
                PixelIconButton(
                    if (set.set.starred) PixelSprites.STAR else PixelSprites.STAR_EMPTY, "Star",
                    { vm.star(set.id, !set.set.starred) }, tint = ink, iconSize = 18.dp
                )
                PixelIconButton(PixelSprites.TRASH, "Kill this card", { asking = true }, tint = ink, iconSize = 18.dp)
            }
        }
    }) { ink ->
        if (viewer.preview) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SandConsoleKey("CLOSE", vm::back, Modifier.weight(1f).testTag("close_preview"))
                OliveConsoleKey(if (last) "DONE" else "NEXT", vm::notYet, Modifier.weight(1f))
            }
        } else {
            if (last && set?.hasEnding == true) {
                Text("The ending unlocks when you've done it.", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.8f))
                Spacer(Modifier.height(12.dp))
            }
            Text(state.move(slot).ifBlank { slot.title }, style = MaterialTheme.typography.titleLarge, color = ink, modifier = Modifier.testTag("viewer_move"))
            Spacer(Modifier.height(10.dp))
            OliveConsoleKey("LET'S GO", vm::letsGo, Modifier.fillMaxWidth().testTag("lets_go"), icon = PixelSprites.PLAY, height = 62.dp)
            Box(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = vm::notYet).testTag("not_yet"),
                contentAlignment = Alignment.Center
            ) { Text(if (last) "NOT TODAY" else "NOT FEELING IT", style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.85f)) }
        }
    }
    if (asking) Confirm("Kill this card?", "It's deleted for good.", "KILL IT", { asking = false; vm.dropShownSet() }, { asking = false })
}

@Composable
fun DoneScreen(done: Screen.Done, slot: SlotEntity, vm: ContinueViewModel) {
    val palette = LocalLcdPalette.current
    var noting by rememberSaveable { mutableStateOf(false) }
    var stopped by rememberSaveable { mutableStateOf("") }
    var next by rememberSaveable { mutableStateOf("") }
    BackHandler { vm.finishDone("", "") }
    if (!noting) {
        FullCard(done.ending ?: FuturePartEntity("", "", 0, "Good."), vm, top = { Spacer(Modifier.height(56.dp)) }) { ink ->
            OliveConsoleKey("CLOSE", { vm.finishDone("", "") }, Modifier.fillMaxWidth().testTag("done_close"), height = 58.dp)
            Box(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { noting = true }.testTag("note"),
                contentAlignment = Alignment.Center
            ) { Text("NOTE WHERE I STOPPED", style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = 0.85f)) }
        }
    } else Page {
        Bar(slot.title.uppercase(), { noting = false }, "Both are optional")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Label("WHERE I STOPPED")
            Field(stopped, { stopped = it }, slot.lastDid.ifBlank { "Page 40, second verse" }, Modifier.testTag("stopped"))
            Label("FIRST MOVE NEXT TIME", Modifier.padding(top = 8.dp))
            Field(next, { next = it }, slot.nextMove.ifBlank { "The first thing your hands do" }, Modifier.testTag("next"))
            Text("Leave it empty to keep what's there.", style = MaterialTheme.typography.bodyMedium, color = palette.inkMuted)
        }
        OliveConsoleKey("SAVE", { vm.finishDone(stopped, next) }, Modifier.fillMaxWidth().testTag("save_note"), icon = PixelSprites.CHECK, height = 56.dp)
        Spacer(Modifier.height(10.dp))
    }
}
