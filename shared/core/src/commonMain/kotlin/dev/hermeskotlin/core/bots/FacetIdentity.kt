package dev.hermeskotlin.core.bots

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.coroutines.flow.StateFlow

enum class FacetCut { Shard, Prism, Kite, Hex, Cushion, Octahedron }
data class FacetIdentity(val cut: FacetCut, val color: Int)

interface FacetPreferences {
    val identities: StateFlow<Map<String, FacetIdentity>>
    fun saveIdentity(gateway: String, profile: String, identity: FacetIdentity)
}
fun facetKey(gateway: String, profile: String) = "$gateway|$profile"

/** One saved metadata record supplies the picker, micro strip, thread, composer, and recent list. */
fun Bot.facetIdentity(): FacetIdentity {
    val cut = (metaBlock["umbralFacet"] as? JsonPrimitive)?.contentOrNull
        ?.let { name -> FacetCut.entries.firstOrNull { it.name.equals(name, true) } } ?: FacetCut.Hex
    // No saved color yet: the Guide 06 suggestion for this bot, violet only when none can be made.
    return FacetIdentity(cut, meta.color?.let(::parseCssColor) ?: suggestedFacetColor(label))
}

/**
 * Contrast-tested swatch suggested for a new bot, picked deterministically from its name so the
 * suggestion is stable while typing (Guide 06). Blank names fall back to Umbral violet.
 */
fun suggestedFacetColor(name: String): Int {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return 0x8B5CF6
    // Cobalt Hex is the Hermes example (Guide 06); every other bot suggests from its name.
    if (trimmed.equals("Hermes", ignoreCase = true)) return 0x315FFF
    val hash = trimmed.lowercase().hashCode()
    return BOT_SWATCHES[((hash % BOT_SWATCHES.size) + BOT_SWATCHES.size) % BOT_SWATCHES.size]
}
