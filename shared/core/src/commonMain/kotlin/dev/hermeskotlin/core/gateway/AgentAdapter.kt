package dev.hermeskotlin.core.gateway

import dev.hermeskotlin.core.chat.ChatSession
import dev.hermeskotlin.core.chat.OutgoingAttachment
import dev.hermeskotlin.core.chat.SendOutcome
import dev.hermeskotlin.core.connection.ConnectionState
import dev.hermeskotlin.core.connection.GatewayConnection
import dev.hermeskotlin.core.models.ModelCatalog
import dev.hermeskotlin.core.models.ModelsApi
import kotlinx.serialization.json.JsonObject

/** Endpoint boundary: transports never receive another connection's thread or credentials. */
interface AgentAdapter {
    suspend fun test(endpoint: GatewayUrl): ConnectionReport
    fun capabilities(endpoint: GatewayUrl): JsonObject?
    suspend fun models(profile: String?): ModelCatalog
    suspend fun send(endpoint: GatewayUrl, session: ChatSession, text: String, attachments: List<OutgoingAttachment>): SendOutcome
    suspend fun cancel(endpoint: GatewayUrl, session: ChatSession)
}

class HermesAgentAdapter(private val check: ConnectionCheck, private val connection: GatewayConnection, private val modelsApi: ModelsApi) : AgentAdapter {
    override suspend fun test(endpoint: GatewayUrl) = check.run(endpoint)
    override fun capabilities(endpoint: GatewayUrl) = (connection.state.value as? ConnectionState.Connected)
        ?.takeIf { it.gateway == endpoint }?.ready
    override suspend fun models(profile: String?) = modelsApi.options(profile = profile)
    override suspend fun send(endpoint: GatewayUrl, session: ChatSession, text: String, attachments: List<OutgoingAttachment>): SendOutcome {
        require(endpoint == session.gateway) { "This thread belongs to another connection." }
        return session.submit(text, attachments)
    }
    override suspend fun cancel(endpoint: GatewayUrl, session: ChatSession) {
        require(endpoint == session.gateway) { "This thread belongs to another connection." }
        session.interrupt()
    }
}
