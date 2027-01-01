package com.example.ui.components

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
import com.example.ui.theme.LocalLcdPalette

/** The top line of every page but the viewer. */
@Composable
fun Bar(title: String, onBack: (() -> Unit)?, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val palette = LocalLcdPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) PixelIconButton(PixelSprites.CHEVRON_LEFT, "Back", onBack, Modifier.testTag("back"))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.inkMuted)
        }
        actions()
    }
    PixelRule(Modifier.padding(vertical = 6.dp))
}

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).widthIn(max = 600.dp).padding(horizontal = 16.dp),
        content = content
    )
}

@Composable
fun Chip(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false,
    icon: List<String>? = null, enabled: Boolean = true
) {
    val palette = LocalLcdPalette.current
    val ink = if (selected) palette.oliveInk else palette.ink
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) palette.oliveTop else palette.screenBright.copy(alpha = 0.5f))
            .border(1.5.dp, if (selected) palette.oliveShadow else palette.border, RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            PixelIcon(icon, contentDescription = null, size = 14.dp, tint = ink)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = ink.copy(alpha = if (enabled) 1f else 0.4f), maxLines = 1)
    }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.labelMedium, color = LocalLcdPalette.current.inkSoft)

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    minLines: Int = 1, maxLines: Int = 8
) {
    val palette = LocalLcdPalette.current
    OutlinedTextField(
        value = value, onValueChange = onChange, modifier = modifier.fillMaxWidth(),
        placeholder = { Text(hint, style = MaterialTheme.typography.bodyMedium, color = palette.inkMuted) },
        textStyle = MaterialTheme.typography.bodyMedium, minLines = minLines, maxLines = maxLines,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.ink, unfocusedBorderColor = palette.border,
            focusedTextColor = palette.ink, unfocusedTextColor = palette.ink, cursorColor = palette.oliveTop,
            focusedContainerColor = palette.screenBright.copy(alpha = 0.7f),
            unfocusedContainerColor = palette.screenBright.copy(alpha = 0.45f)
        )
    )
}

@Composable
fun rememberPicture(name: String?, storage: PhotoStorage, maxEdge: Int): android.graphics.Bitmap? {
    val bitmap by produceState<android.graphics.Bitmap?>(null, name) {
        value = null
        value = storage.loadBitmap(name, maxEdge)
    }
    return bitmap
}

@Composable
fun Thumb(name: String?, storage: PhotoStorage, modifier: Modifier) {
    val palette = LocalLcdPalette.current
    val picture = rememberPicture(name, storage, 360)
    Box(
        modifier.clip(RoundedCornerShape(6.dp)).background(palette.panelDeep).border(1.5.dp, palette.ink, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (picture != null) Image(picture.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Asks before something that can't be undone. */
@Composable
fun Confirm(title: String, detail: String, action: String, onYes: () -> Unit, onNo: () -> Unit) {
    val palette = LocalLcdPalette.current
    androidx.compose.ui.window.Dialog(onDismissRequest = onNo) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.screen)
                .border(2.dp, palette.ink, RoundedCornerShape(10.dp)).padding(18.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = palette.ink)
            Spacer(Modifier.height(6.dp))
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = palette.inkSoft)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SandConsoleKey("KEEP", onNo, Modifier.weight(1f), height = 48.dp)
                OliveConsoleKey(action, onYes, Modifier.weight(1f).testTag("confirm"), height = 48.dp)
            }
        }
    }
}
