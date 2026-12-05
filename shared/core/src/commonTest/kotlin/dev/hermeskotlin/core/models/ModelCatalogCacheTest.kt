package dev.hermeskotlin.core.models

import dev.hermeskotlin.core.gateway.GatewayUrl
import dev.hermeskotlin.core.storage.InMemoryKeyValueStore
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ModelCatalogCacheTest {
    @Test fun cachedModelsSurviveRecreationAndAreIsolatedByRecipient() = runTest {
        val store = InMemoryKeyValueStore()
        val home = GatewayUrl.parse("https://example.test")
        val catalog = ModelCatalog(listOf(ModelProvider("provider", "Provider", listOf(ModelOption("model", "provider")))), "model", "provider")
        ModelCatalogCache(store) { 1234L }.save(home, "writer", catalog)
        val reopened = ModelCatalogCache(store) { 2000L }
        assertEquals(CachedModelCatalog(catalog, 1234L), reopened.saved(home, "writer"))
        assertNull(reopened.saved(home, "other"))
        assertNull(reopened.saved(GatewayUrl.parse("https://other.test"), "writer"))
    }
}
