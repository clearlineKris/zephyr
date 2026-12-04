package dev.hermeskotlin.core.diagnostics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiagnosticsLogTest {
    @Test
    fun redactsSecretsOnRecordAndExport() {
        var now = 1_000L
        val log = DiagnosticsLog(clock = { now })
        log.record(
            cause = DiagnosticCause.AuthenticationFailure,
            category = "Auth",
            message = "Rejected Authorization: Bearer secret-jwt-token-123 and api_key=nvapi-abcdefgh12345678",
            storedSessionId = "s1",
            connectionState = "SessionExpired",
        )
        val exported = log.exportText()
        assertFalse(exported.contains("secret-jwt-token-123"))
        assertFalse(exported.contains("nvapi-abcdefgh12345678"))
        assertTrue(exported.contains("[REDACTED]"))
        assertTrue(exported.contains("[REDACTED_KEY]"))
        assertTrue(exported.contains("Authentication failure"))
    }

    @Test
    fun boundsStoredEventsToMaxEntries() {
        var now = 0L
        val log = DiagnosticsLog(clock = { ++now }, maxEntries = 3)
        repeat(5) { idx ->
            log.record(DiagnosticCause.Unknown, "Test", "event-$idx")
        }
        assertEquals(3, log.events.value.size)
        assertEquals("event-2", log.events.value.first().message)
        assertEquals("event-4", log.events.value.last().message)
    }
}
