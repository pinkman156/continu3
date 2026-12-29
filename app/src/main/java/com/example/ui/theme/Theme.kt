package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LcdPalette(
    val isNightAmber: Boolean = false,
    val screen: Color = LcdButter,
    val screenBright: Color = LcdButterBright,
    val panel: Color = LcdOchre,
    val panelDeep: Color = LcdOchreDeep,
    val dotGhost: Color = LcdDotGhost,
    val border: Color = LcdBorder,
    val ink: Color = LcdInk,
    val inkSoft: Color = LcdInkSoft,
    val inkMuted: Color = LcdInkMuted,
    val oliveTop: Color = OliveKeyTop,
    val oliveHighlight: Color = OliveKeyHighlight,
    val oliveShadow: Color = OliveKeyShadow,
    val olivePressed: Color = OliveKeyPressed,
    val oliveInk: Color = OliveKeyInk,
    val sandTop: Color = SandKeyTop,
    val sandHighlight: Color = SandKeyHighlight,
    val sandShadow: Color = SandKeyShadow,
    val sandPressed: Color = SandKeyPressed,
    val accent: Color = UmberAccent,
    val reentrySurface: Color = UmberTint,
    val sageTint: Color = SageHighlight
)

val DayButterPalette = LcdPalette(isNightAmber = false)

val WarmAmberPalette = LcdPalette(
    isNightAmber = true,
    screen = AmberScreen,
    screenBright = AmberScreenBright,
    panel = AmberPanel,
    panelDeep = AmberPanelDeep,
    dotGhost = AmberDotGhost,
    border = AmberBorder,
    ink = AmberInk,
    inkSoft = AmberInkSoft,
    inkMuted = AmberInkMuted,
    oliveTop = AmberKeyTop,
    oliveHighlight = AmberKeyHighlight,
    oliveShadow = AmberKeyShadow,
    olivePressed = AmberKeyPressed,
    oliveInk = AmberKeyInk,
    sandTop = AmberSandTop,
    sandHighlight = AmberSandHighlight,
    sandShadow = AmberSandShadow,
    sandPressed = AmberSandPressed,
    accent = AmberAccent,
    reentrySurface = AmberReentrySurface,
    sageTint = AmberSageTint
)

val LocalLcdPalette = staticCompositionLocalOf { DayButterPalette }

private val DayButterColorScheme = lightColorScheme(
    primary = OliveKeyTop,
    onPrimary = OliveKeyInk,
    primaryContainer = SageHighlight,
    onPrimaryContainer = LcdInk,
    secondary = UmberAccent,
    onSecondary = OliveKeyInk,
    secondaryContainer = LcdOchre,
    onSecondaryContainer = LcdInk,
    tertiary = LcdInkSoft,
    onTertiary = LcdButterBright,
    background = LcdButter,
    onBackground = LcdInk,
    surface = LcdButter,
    onSurface = LcdInk,
    surfaceVariant = LcdOchre,
    onSurfaceVariant = LcdInkSoft,
    outline = LcdBorder,
    outlineVariant = LcdDotGhost
)

private val WarmAmberColorScheme = darkColorScheme(
    primary = AmberKeyTop,
    onPrimary = AmberKeyInk,
    primaryContainer = AmberSageTint,
    onPrimaryContainer = AmberInk,
    secondary = AmberAccent,
    onSecondary = AmberScreen,
    secondaryContainer = AmberPanel,
    onSecondaryContainer = AmberInk,
    tertiary = AmberInkSoft,
    onTertiary = AmberScreen,
    background = AmberScreen,
    onBackground = AmberInk,
    surface = AmberScreen,
    onSurface = AmberInk,
    surfaceVariant = AmberPanel,
    onSurfaceVariant = AmberInkSoft,
    outline = AmberBorder,
    outlineVariant = AmberDotGhost
)

private val ContinueShapes = Shapes(
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp)
)

@Composable
fun ContinueTheme(
    nightAmberMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (nightAmberMode) WarmAmberPalette else DayButterPalette
    val colorScheme = if (nightAmberMode) WarmAmberColorScheme else DayButterColorScheme
    CompositionLocalProvider(LocalLcdPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ContinueTypography,
            shapes = ContinueShapes,
            content = content
        )
    }
}
