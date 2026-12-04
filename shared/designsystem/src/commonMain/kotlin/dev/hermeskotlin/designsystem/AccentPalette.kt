package dev.hermeskotlin.designsystem

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The accent the app is drawn in, for colors outside the theme's tokens (the assistant's edge light). */
val LocalAccentPalette = staticCompositionLocalOf { AccentPalette.Cyan }

/**
 * The colors one accent gives a scheme: [accent] as a fill with [onAccent] on it, [text] for the accent as
 * text or an icon, the [soft] tint, and the user's bubble, which is filled with the accent.
 */
class AccentColors(
    val accent: Color,
    val onAccent: Color,
    val text: Color,
    val soft: Color,
    val bubble: Color = accent,
    val bubbleStroke: Color = accent,
)

/**
 * Flat futurism accents: cyan-teal family. Each has a fill (accent), on-fill text (onAccent),
 * text/icon color (text), and a subtle soft tint. All meet 4.5:1 contrast on their backgrounds.
 */
class AccentPalette private constructor(
    val name: String,
    val light: AccentColors,
    val dark: AccentColors,
    val black: AccentColors,
) {
    companion object {
        private val DarkText = Color(0xFF03060A)
        private val LightText = Color(0xFFFFFFFF)

        val Cyan = AccentPalette(
            "Cyan",
            light = AccentColors(Color(0xFF006D7A), LightText, text = Color(0xFF004D58), soft = Color(0xFF00D4E6).copy(alpha = 0.10f)),
            dark = AccentColors(Color(0xFF00D4E6), DarkText, text = Color(0xFF00D4E6), soft = Color(0xFF00D4E6).copy(alpha = 0.12f)),
            black = AccentColors(Color(0xFF00D4E6), DarkText, text = Color(0xFF00D4E6), soft = Color(0xFF00D4E6).copy(alpha = 0.12f)),
        )
        val Teal = AccentPalette(
            "Teal",
            light = AccentColors(Color(0xFF007A6D), LightText, text = Color(0xFF00584D), soft = Color(0xFF00E6B8).copy(alpha = 0.10f)),
            dark = AccentColors(Color(0xFF00E6B8), DarkText, text = Color(0xFF00E6B8), soft = Color(0xFF00E6B8).copy(alpha = 0.12f)),
            black = AccentColors(Color(0xFF00E6B8), DarkText, text = Color(0xFF00E6B8), soft = Color(0xFF00E6B8).copy(alpha = 0.12f)),
        )
        val DeepCyan = AccentPalette(
            "DeepCyan",
            light = AccentColors(Color(0xFF005266), LightText, text = Color(0xFF003D4A), soft = Color(0xFF00A8B8).copy(alpha = 0.10f)),
            dark = AccentColors(Color(0xFF00A8B8), DarkText, text = Color(0xFF00A8B8), soft = Color(0xFF00A8B8).copy(alpha = 0.12f)),
            black = AccentColors(Color(0xFF00A8B8), DarkText, text = Color(0xFF00A8B8), soft = Color(0xFF00A8B8).copy(alpha = 0.12f)),
        )
        val NeonTeal = AccentPalette(
            "NeonTeal",
            light = AccentColors(Color(0xFF007A66), LightText, text = Color(0xFF006656), soft = Color(0xFF00FFCC).copy(alpha = 0.10f)),
            dark = AccentColors(Color(0xFF00FFCC), DarkText, text = Color(0xFF00FFCC), soft = Color(0xFF00FFCC).copy(alpha = 0.12f)),
            black = AccentColors(Color(0xFF00FFCC), DarkText, text = Color(0xFF00FFCC), soft = Color(0xFF00FFCC).copy(alpha = 0.12f)),
        )

        val all: List<AccentPalette> = listOf(Cyan, Teal, DeepCyan, NeonTeal)

        /** The palette called [name], or [Cyan] for a name this version doesn't know. */
        fun named(name: String?): AccentPalette = all.firstOrNull { it.name == name } ?: Cyan
    }
}
