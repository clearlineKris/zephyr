package dev.hermeskotlin.core.diagnostics

import io.ktor.util.date.getTimeMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Observable operational causes for connection, session, and task events (ZPH-006).
 * Reports [Unknown] whenever a cause cannot be established from observable state.
 */
enum class DiagnosticCause(val label: String) {
    AppSuspension("Android application suspension"),
    NetworkInterruption("Network interruption"),
    WebSocketDisconnect("WebSocket disconnection"),
    GatewayUnavailable("Gateway unavailable"),
    AuthenticationFailure("Authentication failure"),
    InferenceProviderFailure("Inference provider failure"),
    ModelTimeout("Model timeout"),
    ToolExecutionFailure("Tool execution failure"),
    PendingAuthorization("Pending authorization"),
    UserCancellation("User cancellation"),
    TaskCompletion("Task completed"),
    SessionRecovery("Session continuity / recovery"),
    Unknown("Unknown"),
}

data class DiagnosticEvent(
    val timestampMillis: Long,
    val cause: DiagnosticCause,
    val category: String,
    val message: String,
    val storedSessionId: String? = null,
    val runtimeSessionId: String? = null,
    val connectionState: String? = null,
)

/**
 * Bounded, secret-redacted operational diagnostics log (ZPH-006).
 */
class DiagnosticsLog(
    private val clock: () -> Long = { getTimeMillis() },
    private val maxEntries: Int = 200,
) {
    private val _events = MutableStateFlow<List<DiagnosticEvent>>(emptyList())
    val events: StateFlow<List<DiagnosticEvent>> = _events.asStateFlow()

    fun record(
        cause: DiagnosticCause,
        category: String,
        message: String,
        storedSessionId: String? = null,
        runtimeSessionId: String? = null,
        connectionState: String? = null,
    ) {
        val entry = DiagnosticEvent(
            timestampMillis = clock(),
            cause = cause,
            category = redactSecrets(category),
            message = redactSecrets(message),
            storedSessionId = storedSessionId?.let(::redactSecrets),
            runtimeSessionId = runtimeSessionId?.let(::redactSecrets),
            connectionState = connectionState?.let(::redactSecrets),
        )
        _events.update { current ->
            (current + entry).let { if (it.size > maxEntries) it.takeLast(maxEntries) else it }
        }
    }

    fun clear() {
        _events.value = emptyList()
    }

    fun exportText(): String {
        val snapshot = _events.value
        if (snapshot.isEmpty()) return "Liminal Operational Diagnostics: no events recorded."
        return buildString {
            appendLine("=== Liminal Operational Diagnostics (${snapshot.size} events, secrets redacted) ===")
            for (e in snapshot) {
                append('[')
                append(e.timestampMillis)
                append("] [")
                append(e.cause.label)
                append("] ")
                append(e.category)
                append(": ")
                append(redactSecrets(e.message))
                if (e.connectionState != null) append(" | conn=${e.connectionState}")
                if (e.storedSessionId != null) append(" | session=${e.storedSessionId}")
                if (e.runtimeSessionId != null) append(" | runtime=${e.runtimeSessionId}")
                appendLine()
            }
        }
    }

    companion object {
        private val SECRET_PATTERNS = listOf(
            Regex("""(?i)(Bearer\s+)[A-Za-z0-9._~+/=-]+"""),
            Regex("""(?i)((?:token|ticket|password|secret|api[_-]?key|authorization|cookie)\s*[:=]\s*(?:Bearer\s+)?)([^\s,;]+)"""),
            Regex("""\b(?:(?:sk|nvapi|xox[baprs])-|gh[pousr]_)[A-Za-z0-9_-]{8,}\b"""),
        )

        fun redactSecrets(input: String): String {
            var out = input
            // Bearer values are redacted first. Recognize standalone keys before generic fields.
            out = SECRET_PATTERNS[0].replace(out) { "${it.groupValues[1]}[REDACTED]" }
            out = SECRET_PATTERNS[2].replace(out, "[REDACTED_KEY]")
            // Preserve existing markers: export can redact an already-redacted event again.
            out = SECRET_PATTERNS[1].replace(out) {
                val value = it.groupValues[2]
                it.groupValues[1] + if (value == "[REDACTED_KEY]") value else "[REDACTED]"
            }
            return out
        }
    }
}
