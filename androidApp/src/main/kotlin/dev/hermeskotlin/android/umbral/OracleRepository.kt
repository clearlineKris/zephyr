package dev.hermeskotlin.android.umbral

import dev.hermeskotlin.core.gateway.GatewayUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

internal object OracleRepository {
    /** Endpoint strings are never allowed to smuggle credentials into logs or stored registry rows. */
    fun endpoint(raw: String): GatewayUrl {
        val normalized = GatewayUrl.parse(raw)
        val uri = URI(normalized.value)
        require(!raw.contains("#")) { "Enter the server address without fragments." }
        require(uri.rawUserInfo == null && URI(if (raw.contains("://")) raw else "http://$raw").rawQuery == null) { "Enter the server address without credentials or query parameters." }
        require(!normalized.isExposed) { "Use HTTPS for a public server. Private network and Tailnet addresses can use HTTP." }
        return normalized
    }

    fun stableId(source: String, agent: String): String = MessageDigest.getInstance("SHA-256").digest("$source|$agent".toByteArray()).joinToString("") { "%02x".format(it) }

    fun listings(catalog: OracleCatalog): List<AgentEndpoint> {
        val json = catalog.cachedJson ?: return emptyList()
        val rows = JSONObject(json).optJSONArray("agents") ?: throw IllegalArgumentException("The catalog must contain an agents list.")
        require(rows.length() <= 1000) { "This catalog is too large." }
        return (0 until rows.length()).mapNotNull { index ->
            val item = rows.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id").takeIf { it.isNotBlank() && it.length <= 200 } ?: return@mapNotNull null
            val name = item.optString("name").takeIf { it.isNotBlank() && it.length <= 200 } ?: return@mapNotNull null
            val publisher = item.optString("publisher").takeIf { it.isNotBlank() && it.length <= 200 } ?: return@mapNotNull null
            val endpoint = runCatching { endpoint(item.optString("endpoint")).value }.getOrNull() ?: return@mapNotNull null
            fun list(key: String): List<String> = item.optJSONArray(key)?.let { list -> (0 until list.length()).mapNotNull { list.optString(it).takeIf { value -> value.isNotBlank() && value.length < 300 } } }.orEmpty()
            val capabilities = list("capabilities")
            val permissions = list("permissions")
            AgentEndpoint(stableId(catalog.id, id), catalog.id, id, name, publisher, endpoint,
                endpointType = item.optString("endpoint_type", "hermes"), permissions = permissions + capabilities.map { "Capability: $it" },
                profileId = item.optString("profile_id", "default").takeIf { it.matches(Regex("[a-zA-Z0-9_-]{1,80}")) } ?: "default")
        }.distinctBy { it.id }
    }

    suspend fun refresh(catalog: OracleCatalog): OracleCatalog = withContext(Dispatchers.IO) {
        val parsed = endpoint(catalog.url)
        val connection = URI(parsed.value).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000; connection.readTimeout = 8_000; connection.instanceFollowRedirects = false
        connection.setRequestProperty("Accept", "application/json")
        try {
            require(connection.responseCode in 200..299) { "The catalog did not return a successful response." }
            val bytes = connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    require(out.size() + n <= 1_048_576) { "The catalog is too large." }
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
            require(bytes.size <= 1_048_576) { "The catalog is too large." }
            val refreshed = catalog.copy(cachedJson = bytes.toString(Charsets.UTF_8), savedAt = System.currentTimeMillis(), error = null)
            listings(refreshed)
            refreshed
        } finally { connection.disconnect() }
    }
}
