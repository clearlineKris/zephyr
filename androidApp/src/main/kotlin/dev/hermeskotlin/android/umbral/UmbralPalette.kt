package dev.hermeskotlin.android.umbral

import androidx.compose.ui.graphics.Color

/**
 * Starsteel Command Center design tokens, ported verbatim (Ui.kt constants).
 * Umbral keeps its own functionality (drawer, Facet, Oracle, guide records);
 * the look — palette, component treatments, calendar marks — follows SCC.
 */
internal object UmbralPalette {
    val canvas = Color(0xFF09090A)
    val bar = Color(0xFF101011)
    val card = Color(0xFF151416)
    val input = Color(0xFF1C1A1D)
    val text = Color(0xFFF5F2F5)
    val secondary = Color(0xFFBCB4BF)
    val subtle = Color(0xFFA79DAA)
    val border = Color(0xFF302C32)
    val strongBorder = Color(0xFF635864)
    val mauve = Color(0xFF4A2545)
    val darkMauve = Color(0xFF2C1E2C)
    val mauveText = Color(0xFFE9C4E3)
    val gold = Color(0xFFD4AF37)
    val goldText = Color(0xFFF1D28B)
    val error = Color(0xFFFFB6CA)

    /** SCC primary-button ink: dark plum on gold. */
    val onGold = Color(0xFF21161F)

    data class RealmTile(val accent: Color, val strong: Color, val fill: Color, val tile: Color, val line: Color)

    /**
     * Per-realm SCC tiles (Ui.realmColors). Accents are the ownership hexes;
     * STRL sits on the mauve House tile, RMX on the RegMatrix greys.
     */
    val realmTiles = mapOf(
        "STRL" to RealmTile(Color(0xFFAB79A6), Color(0xFFE9C4E3), Color(0xFF2C1E2C), Color(0xFF4A2545), Color(0xFF635864)),
        "68L" to RealmTile(Color(0xFFBEF264), Color(0xFFA3D655), Color(0xFF1A2111), Color(0xFF2B391B), Color(0xFF364824)),
        "P95" to RealmTile(Color(0xFFDFBEFF), Color(0xFFC493F5), Color(0xFF21182B), Color(0xFF39254D), Color(0xFF48305B)),
        "TVK" to RealmTile(Color(0xFFF36F96), Color(0xFFF36F96), Color(0xFF27151C), Color(0xFF44212E), Color(0xFF582B3B)),
        "KMX" to RealmTile(Color(0xFF82A7FF), Color(0xFF82A7FF), Color(0xFF131C31), Color(0xFF22345C), Color(0xFF2A4070)),
        "WTHK" to RealmTile(Color(0xFFBAC0CB), Color(0xFFF36F96), Color(0xFF27151C), Color(0xFF44212E), Color(0xFF582B3B)),
        "RMX" to RealmTile(Color(0xFFDADCE0), Color(0xFFA4A7AE), Color(0xFF1C1D21), Color(0xFF303238), Color(0xFF494C53)),
    )

    fun tile(code: String): RealmTile = realmTiles[code] ?: realmTiles.getValue("STRL")
}
