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
    fun redactionIsIdempotentAndCoversRecordedFields() {
        val input = "Authorization: Bearer example-token-123 api_key=nvapi-example12345678"
        val redacted = DiagnosticsLog.redactSecrets(input)
        assertEquals("Authorization: Bearer [REDACTED] api_key=[REDACTED_KEY]", redacted)
        assertEquals(redacted, DiagnosticsLog.redactSecrets(redacted))
        val log = DiagnosticsLog(clock = { 0L })
        log.record(
            DiagnosticCause.Unknown,
            "token=example-category",
            input,
            storedSessionId = "ghp_example12345678",
            runtimeSessionId = "password=example-runtime",
            connectionState = "secret=example-state",
        )
        val event = log.events.value.single()
        assertEquals(redacted, event.message)
        assertEquals("token=[REDACTED]", event.category)
        assertEquals("[REDACTED_KEY]", event.storedSessionId)
        assertEquals("password=[REDACTED]", event.runtimeSessionId)
        assertEquals("secret=[REDACTED]", event.connectionState)
        assertFalse(log.exportText().contains("example"))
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
