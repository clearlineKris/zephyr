package dev.hermeskotlin.android.umbral

import android.app.Application
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class OracleRepositoryTest {
    @Test fun publicServersNeedTlsAndSecretsNeverBecomeRegistryUrls() {
        listOf("http://example.com", "https://u:password@example.com", "https://example.com?key=secret", "https://example.com#secret").forEach { raw ->
            assertTrue(raw.substringBefore('?'), runCatching { OracleRepository.endpoint(raw) }.isFailure)
        }
        assertEquals("http://100.64.0.5:9119", OracleRepository.endpoint("100.64.0.5:9119").value)
        assertEquals("https://example.com", OracleRepository.endpoint("https://example.com/").value)
    }
    @Test fun catalogRowsUseStableSourceIdsAndRetainDeclaredAccess() {
        val json = """{"agents":[{"id":"editor","name":"Editor","publisher":"Example","endpoint":"https://example.com","profile_id":"writer","permissions":["files"],"capabilities":["chat"]},{"id":"invalid","name":"Invalid","publisher":"Example","endpoint":"https://user:secret@example.com"}]}"""
        val catalog = OracleCatalog("source", "Test", "https://example.com/catalog", cachedJson = json)
        val agent = OracleRepository.listings(catalog).single()
        assertEquals(OracleRepository.stableId("source", "editor"), agent.id)
        assertEquals("writer", agent.profileId)
        assertEquals(listOf("files", "Capability: chat"), agent.permissions)
        assertFalse(agent.enabled)
    }
    @Test fun disconnectBlocksAutomaticReconnectWithoutRemovingHistory() {
        val row = AgentEndpoint("a","s","a","Agent","Example","https://example.com",status="Disconnected")
        assertEquals(setOf(row.endpoint), listOf(row).disabledEndpoints())
        assertEquals(emptySet<String>(), listOf(row,row.copy(id="b",enabled=true)).disabledEndpoints())
    }
}
