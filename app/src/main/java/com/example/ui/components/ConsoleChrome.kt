package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.PhotoStorage
import com.example.ui.theme.LocalLcdPalette

@Composable
fun LcdScreenSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalLcdPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.screenBright, palette.screen, palette.panel)
                )
            )
            .drawBehind {
                // Subtle authentic handheld dot-matrix LCD texture
                val step = 10.dp.toPx()
                val dotSize = 1.1.dp.toPx()
                var y = step / 2f
                while (y < size.height) {
                    var x = step / 2f
                    while (x < size.width) {
                        drawRect(
                            color = palette.dotGhost.copy(alpha = 0.20f),
                            topLeft = Offset(x, y),
                            size = Size(dotSize, dotSize)
                        )
                        x += step
                    }
                    y += step
                }
            }
    ) {
        content()
    }
}

@Composable
fun LcdPanel(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalLcdPalette.current.panel.copy(alpha = 0.58f),
    borderColor: Color = LocalLcdPalette.current.border,
    borderWidth: Dp = 1.5.dp,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun OliveConsoleKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: List<String>? = null,
    subLabel: String? = null,
    height: Dp = 62.dp,
    enabled: Boolean = true
) {
    val palette = LocalLcdPalette.current
    TactileConsoleKey(
        onClick = onClick,
        modifier = modifier,
        height = height,
        enabled = enabled,
        faceColor = palette.oliveTop,
        pressedColor = palette.olivePressed,
        highlightColor = palette.oliveHighlight,
        shadowColor = palette.oliveShadow,
        contentColor = palette.oliveInk,
        label = label,
        subLabel = subLabel,
        icon = icon
    )
}

@Composable
fun SandConsoleKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: List<String>? = null,
    subLabel: String? = null,
    height: Dp = 54.dp,
    enabled: Boolean = true
) {
    val palette = LocalLcdPalette.current
    TactileConsoleKey(
        onClick = onClick,
        modifier = modifier,
        height = height,
        enabled = enabled,
        faceColor = palette.sandTop,
        pressedColor = palette.sandPressed,
        highlightColor = palette.sandHighlight,
        shadowColor = palette.sandShadow,
        contentColor = palette.ink,
        label = label,
        subLabel = subLabel,
        icon = icon
    )
}

@Composable
private fun TactileConsoleKey(
    onClick: () -> Unit,
    modifier: Modifier,
    height: Dp,
    enabled: Boolean,
    faceColor: Color,
    pressedColor: Color,
    highlightColor: Color,
    shadowColor: Color,
    contentColor: Color,
    label: String,
    subLabel: String?,
    icon: List<String>?
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val bevelDepth = 5.dp
    val pressOffset by animateDpAsState(
        targetValue = if (pressed) bevelDepth - 1.dp else 0.dp,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.7f),
        label = "key_press_offset"
    )
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .height(height + bevelDepth)
            .semantics(mergeDescendants = true) {
                contentDescription = if (subLabel != null) "$label $subLabel" else label
            }
    ) {
        // Physical recessed key shadow / side wall
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .align(Alignment.BottomCenter)
                .background(
                    color = if (enabled) shadowColor else shadowColor.copy(alpha = 0.45f),
                    shape = shape
                )
        )
        // Depressible keycap top
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = pressOffset)
                .clip(shape)
                .background(
                    color = when {
                        !enabled -> faceColor.copy(alpha = 0.5f)
                        pressed -> pressedColor
                        else -> faceColor
                    }
                )
                .border(1.5.dp, shadowColor, shape)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = ripple(color = contentColor.copy(alpha = 0.25f)),
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                )
        ) {
            // Subtle top rim highlight like a molded physical key
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .align(Alignment.TopCenter)
                    .background(highlightColor.copy(alpha = if (enabled) 0.55f else 0.2f))
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    PixelIcon(
                        sprite = icon,
                        contentDescription = null,
                        size = if (height >= 58.dp) 20.dp else 16.dp,
                        tint = contentColor
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subLabel != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = subLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor.copy(alpha = 0.85f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun PixelIconButton(
    sprite: List<String>,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
    tint: Color = LocalLcdPalette.current.ink,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    val palette = LocalLcdPalette.current
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(shape)
            .background(if (selected) palette.panelDeep else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) palette.ink else Color.Transparent,
                shape = shape
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        PixelIcon(
            sprite = sprite,
            contentDescription = contentDescription,
            size = iconSize,
            tint = if (enabled) tint else palette.inkMuted.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun LcdPixelProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    segments: Int = 18
) {
    val palette = LocalLcdPalette.current
    val clamped = progress.coerceIn(0f, 1f)
    val litCount = (clamped * segments).toInt().coerceIn(0, segments)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
            .border(1.5.dp, palette.ink, RoundedCornerShape(3.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(segments) { idx ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(
                        color = if (idx < litCount) palette.oliveTop else palette.dotGhost.copy(alpha = 0.35f)
                    )
            )
        }
    }
}

@Composable
fun SlotPhotoPreview(
    photoFileName: String?,
    photoStorage: PhotoStorage,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 132.dp
) {
    val palette = LocalLcdPalette.current
    val bitmap by produceState<Bitmap?>(initialValue = null, photoFileName) {
        value = photoStorage.loadBitmap(photoFileName, maxEdgePx = 960)
    }
    val shape = RoundedCornerShape(6.dp)
    if (bitmap != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(palette.panelDeep)
                .border(1.5.dp, palette.ink, shape)
                .clickable(role = Role.Button, onClick = onClick)
        ) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Minimal corner cartridge tag
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .background(palette.screen.copy(alpha = 0.90f), RoundedCornerShape(3.dp))
                    .border(1.dp, palette.ink, RoundedCornerShape(3.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "LOCAL PHOTO",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.ink
                )
            }
        }
    }
}

@Composable
fun PixelRule(modifier: Modifier = Modifier) {
    val palette = LocalLcdPalette.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        val dashW = 4.dp.toPx()
        val gapW = 3.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawRect(
                color = palette.border.copy(alpha = 0.7f),
                topLeft = Offset(x, 0f),
                size = Size(dashW, size.height)
            )
            x += dashW + gapW
        }
    }
}
