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
    return FacetIdentity(cut, meta.color?.let(::parseCssColor) ?: 0x8B5CF6)
}
