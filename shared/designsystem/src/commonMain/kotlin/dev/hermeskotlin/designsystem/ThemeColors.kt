package dev.hermeskotlin.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Flat futurism palette: deep space black, cyan/teal accents, geometric surfaces.
 * No shadows — hierarchy through subtle brightness steps and hairline borders.
 * Monospace typography throughout.
 */
internal object Palette {
    // Deep space grounds
    val Bg = Color(0xFF03060A)
    val Surface = Color(0xFF0A0F1A)
    val Surface2 = Color(0xFF0F1624)
    val Surface3 = Color(0xFF141D2E)
    val Well = Color(0xFF05080E)
    val Thumb = Color(0xFF1A2436)
    val Sheet = Color(0xFF0C121E)

    // Hairline borders: cyan-teal at low opacity
    val Line = Color(0xFF00D4E6).copy(alpha = 0.08f)
    val LineStrong = Color(0xFF00D4E6).copy(alpha = 0.16f)

    // Text: crisp white with cyan undertone
    val Text = Color(0xFFE8F8FF)
    val Text2 = Color(0xFFB8DCE8)
    val Text4 = Color(0xFF7A9CA8)
    val Text5 = Color(0xFF5A7482)

    // Light scheme (rarely used, but complete)
    val LightBg = Color(0xFFF0FAFC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurface2 = Color(0xFFE0F0F5)
    val LightSurface3 = Color(0xFFCCE4EC)
    val LightWell = Color(0xFFD8EBF0)
    val LightLine = Color(0xFF006D7A).copy(alpha = 0.12f)
    val LightLineStrong = Color(0xFF006D7A).copy(alpha = 0.20f)
    val LightText = Color(0xFF03060A)
    val LightText2 = Color(0xFF1A2436)
    val LightText4 = Color(0xFF4A6D78)
    val LightText5 = Color(0xFF6D8A94)

    // Pure black variant
    val BlackSurface = Color(0xFF05080C)
    val BlackSurface2 = Color(0xFF0A0F14)
    val BlackSurface3 = Color(0xFF0E141C)
    val BlackWell = Color(0xFF020407)
    val BlackSheet = Color(0xFF060A0E)

    // Semantic colors: cyan-teal family
    val Danger = Color(0xFFFF4466)
    val Success = Color(0xFF00E676)
    val Warning = Color(0xFFFFAA00)
    val LightDanger = Color(0xFFCC0022)
    val LightSuccess = Color(0xFF00A850)
    val LightWarning = Color(0xFFCC7700)

    // Cyan-teal accent family
    val Cyan = Color(0xFF00D4E6)
    val CyanDim = Color(0xFF00A8B8)
    val Teal = Color(0xFF00E6B8)
    val TealDim = Color(0xFF00B894)
}

internal fun lightColors(accentColors: AccentColors) = mapOf(
    background to Palette.LightBg,
    surface to Palette.LightSurface,
    surface2 to Palette.LightSurface2,
    surface3 to Palette.LightSurface3,
    well to Palette.LightWell,
    thumb to Palette.LightSurface,
    surfaceElevated to Palette.LightSurface,
    input to Palette.LightSurface,
    sidebar to Palette.LightSurface,
    userBubble to accentColors.bubble,
    userBubbleStroke to accentColors.bubbleStroke,
    onUserBubble to accentColors.onAccent,
    text to Palette.LightText,
    textSecondary to Palette.LightText2,
    textTertiary to Palette.LightText4,
    textMuted to Palette.LightText5,
    accent to accentColors.accent,
    onAccent to accentColors.onAccent,
    accentText to accentColors.text,
    accentSoft to accentColors.soft,
    inverse to Palette.LightText,
    onInverse to Color.White,
    stroke to Palette.LightLine,
    strokeStrong to Palette.LightLineStrong,
    danger to Palette.LightDanger,
    success to Palette.LightSuccess,
    warning to Palette.LightWarning,
    dangerSoft to Palette.LightDanger.copy(alpha = 0.09f),
    successSoft to Palette.LightSuccess.copy(alpha = 0.10f),
    warningSoft to Palette.LightWarning.copy(alpha = 0.10f),
)

/** Pure black: the dark roles on a true black ground, with each step pulled toward black. */
internal fun pureBlackColors(accentColors: AccentColors) = darkColors(
    accentColors, Color.Black, Palette.BlackSurface, Palette.BlackSurface2, Palette.BlackSurface3, Palette.BlackWell, Palette.BlackSheet,
)

/** Dark and pure black share every role but the grounds they sit on. */
internal fun darkColors(
    accentColors: AccentColors,
    bg: Color = Palette.Bg,
    surfaceColor: Color = Palette.Surface,
    surface2Color: Color = Palette.Surface2,
    surface3Color: Color = Palette.Surface3,
    wellColor: Color = Palette.Well,
    sheet: Color = Palette.Sheet,
) = mapOf(
    background to bg,
    surface to surfaceColor,
    surface2 to surface2Color,
    surface3 to surface3Color,
    well to wellColor,
    // One step above surface 3, whatever the ground.
    thumb to Palette.Thumb,
    surfaceElevated to sheet,
    input to surfaceColor,
    sidebar to surfaceColor,
    userBubble to accentColors.bubble,
    userBubbleStroke to accentColors.bubbleStroke,
    onUserBubble to accentColors.onAccent,
    text to Palette.Text,
    textSecondary to Palette.Text2,
    textTertiary to Palette.Text4,
    textMuted to Palette.Text5,
    accent to accentColors.accent,
    onAccent to accentColors.onAccent,
    accentText to accentColors.text,
    accentSoft to accentColors.soft,
    inverse to Palette.Text,
    onInverse to Palette.Bg,
    stroke to Palette.Line,
    strokeStrong to Palette.LineStrong,
    danger to Palette.Danger,
    success to Palette.Success,
    warning to Palette.Warning,
    dangerSoft to Palette.Danger.copy(alpha = 0.12f),
    successSoft to Palette.Success.copy(alpha = 0.12f),
    warningSoft to Palette.Warning.copy(alpha = 0.12f),
)
