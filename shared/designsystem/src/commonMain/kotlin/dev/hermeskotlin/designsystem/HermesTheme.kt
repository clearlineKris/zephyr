package dev.hermeskotlin.designsystem

import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composeunstyled.theme.ColorScheme
import com.composeunstyled.theme.buildThemeV2

// Body text sits a hair tighter than the default, as the design's -0.005em does.
// Content: every string takes its base direction from its own first strong character, so Arabic reads
// right to left — ordered and start-aligned — while English sentences are untouched.
private val baseText = TextStyle(fontFamily = Geist, letterSpacing = (-0.005).em, textDirection = TextDirection.Content)

/** Dark with true black backgrounds, for OLED screens. */
val PureBlack = ColorScheme("pure_black")

/**
 * The app theme in Zephyr cyan. Light/dark follow the system unless a [ColorScheme] is passed:
 * `HermesTheme(ColorScheme.Dark) { ... }`, or [PureBlack]. [hermesTheme] gives it in another accent.
 * The colors are in ThemeColors.kt.
 */
val HermesTheme = buildHermesTheme(AccentPalette.Cyan)

private val accentThemes = AccentPalette.all.associateWith { if (it == AccentPalette.Cyan) HermesTheme else buildHermesTheme(it) }

/** The app theme with the [accent] picked in Settings. */
fun hermesTheme(accent: AccentPalette) = accentThemes.getValue(accent)

private fun buildHermesTheme(palette: AccentPalette) = buildThemeV2 {
    name = "HermesTheme" + palette.name.takeIf { palette != AccentPalette.Cyan }.orEmpty()
    colorSchemeTransitionSpec = tween(180)

    properties[radii] = mapOf(
        radiusXSmall to 0.dp,
        radiusSmall to 2.dp,
        radiusMedium to 4.dp,
        radiusLarge to 4.dp,
        radiusXLarge to 4.dp,
        radiusFull to 4.dp,
        radiusHairline to 1.dp,
    )

    // Flat futurism: monospace typography, tight tracking, geometric
    val monoText = TextStyle(
        fontFamily = GeistMono,
        letterSpacing = 0.em,
        textDirection = TextDirection.Content,
    )
    properties[typography] = mapOf(
        display to monoText.copy(fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
        title to monoText.copy(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        heading to monoText.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
        body to monoText.copy(fontSize = 13.sp, lineHeight = 20.sp),
        bodySmall to monoText.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
        label to monoText.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
        caption to monoText.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
        code to monoText.copy(fontSize = 11.5.sp, lineHeight = 17.sp, textDirection = TextDirection.Ltr),
        eyebrow to monoText.copy(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.em),
        wordmark to monoText.copy(fontSize = 48.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.em),
    )

    // Selection: high contrast, no soft tints
    colorScheme(ColorScheme.Light) {
        properties[colors] = lightColors(palette.light)
        defaultContentColor = Palette.LightText
        defaultIndication = rememberHoverIndication(Palette.LightText, palette.light.accent)
        defaultTextSelectionColors = TextSelectionColors(palette.light.accent, palette.light.accent.copy(alpha = 0.35f))
    }

    colorScheme(ColorScheme.Dark) {
        properties[colors] = darkColors(palette.dark)
        defaultContentColor = Palette.Text
        defaultIndication = rememberHoverIndication(Palette.Text, palette.dark.accent)
        defaultTextSelectionColors = TextSelectionColors(palette.dark.accent, palette.dark.accent.copy(alpha = 0.35f))
    }

    colorScheme(PureBlack) {
        properties[colors] = pureBlackColors(palette.black)
        defaultContentColor = Palette.Text
        defaultIndication = rememberHoverIndication(Palette.Text, palette.black.accent)
        defaultTextSelectionColors = TextSelectionColors(palette.black.accent, palette.black.accent.copy(alpha = 0.35f))
    }

    defaultTextStyle = monoText.copy(fontSize = 13.sp, lineHeight = 20.sp)
}
