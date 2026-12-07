package dev.hermeskotlin.android.umbral

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hermeskotlin.core.bots.BotsApi
import dev.hermeskotlin.core.bots.FacetCut
import dev.hermeskotlin.core.bots.FacetIdentity
import dev.hermeskotlin.core.bots.suggestedFacetColor
import dev.hermeskotlin.core.bots.cssHex
import dev.hermeskotlin.core.connection.GatewayConnection
import dev.hermeskotlin.core.connection.ConnectionState
import dev.hermeskotlin.core.gateway.AgentAdapter
import dev.hermeskotlin.core.gateway.CheckStage
import dev.hermeskotlin.core.gateway.GatewayRepository
import dev.hermeskotlin.core.gateway.SavedGateway
import dev.hermeskotlin.core.gateway.StageResult
import dev.hermeskotlin.ui.bots.FacetToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import org.koin.core.context.GlobalContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

private val favoriteColors = listOf(0x8B5CF6, 0x315FFF, 0xC94675, 0x39BBA0, 0xDC974B, 0xAA7BE8, 0x559EDB, 0xAFC74E)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AgentOracle(store: StarsteelStore, query: String, open: (SavedGateway, String?) -> Unit, manageBots: () -> Unit) {
    val agents by store.agents.collectAsState()
    val catalogs by store.catalogs.collectAsState()
    val gatewayRepository = remember { GlobalContext.get().get<GatewayRepository>() }
    val adapter = remember { GlobalContext.get().get<AgentAdapter>() }
    val connection = remember { GlobalContext.get().get<GatewayConnection>() }
    val bots = remember { GlobalContext.get().get<BotsApi>() }
    val savedGateways by gatewayRepository.list.collectAsState()
    val connectionState by connection.state.collectAsState()
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf("Discover") }
    var editing by remember { mutableStateOf<AgentEndpoint?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var catalogForm by rememberSaveable { mutableStateOf(false) }
    var catalogName by rememberSaveable { mutableStateOf("") }
    var catalogUrl by rememberSaveable { mutableStateOf(store.draft("catalog-url")) }
    var formError by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    suspend fun refresh() {
        refreshing = true
        try {
            catalogs.filter { it.enabled }.forEach { catalog ->
                val latest = try { OracleRepository.refresh(catalog) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { catalog.copy(error = "Refresh failed; showing the last successful catalog.") }
                store.saveCatalog(latest)
                val listings = runCatching { OracleRepository.listings(latest) }.getOrDefault(emptyList())
                agents.filter { it.sourceId == catalog.id && it.enabled }.forEach { installed ->
                    val changed = listings.firstOrNull { it.id == installed.id }
                    if (changed != null && changed.permissions.toSet() != installed.permissions.toSet())
                        store.saveAgent(installed.copy(enabled = false, status = "Review required", error = "The catalog's requested access changed. Review it before reconnecting."))
                }
            }
        } finally { refreshing = false }
    }
    LaunchedEffect(Unit) { gatewayRepository.all(); refresh() }
    HousePage {
        HouseHeading("Agent Oracle", "Discover, review, connect, and chat.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Discover", "Installed").forEach { label -> FilterChip(selected = tab == label, onClick = { tab = label }, label = { Text(label) }) }
        }
        if (tab == "Discover") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { adding = true; editing = null }) { Text("Add endpoint") }
                OutlinedButton(onClick = { catalogForm = !catalogForm }) { Text("Add catalog") }
                TextButton(enabled = !refreshing, onClick = { scope.launch { refresh() } }) { Text(if (refreshing) "Refreshing…" else "Refresh") }
            }
            if (catalogForm) {
                OutlinedTextField(value = catalogName, onValueChange = { catalogName = it }, label = { Text("Catalog name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = catalogUrl, onValueChange = { catalogUrl = it; store.saveDraft("catalog-url", runCatching { OracleRepository.endpoint(it).value }.getOrDefault("")) }, label = { Text("Catalog URL") }, modifier = Modifier.fillMaxWidth())
                formError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = {
                    scope.launch {
                        try {
                            val url = OracleRepository.endpoint(catalogUrl).value
                            val catalog = OracleCatalog(UUID.randomUUID().toString(), catalogName.trim().ifBlank { "Connected catalog" }, url)
                            val fresh = OracleRepository.refresh(catalog)
                            store.saveCatalog(fresh); catalogForm = false; formError = null
                        } catch (_: Exception) { formError = "Could not enable this catalog. Check its address and JSON agent list. Your draft is still here." }
                    }
                }, enabled = catalogUrl.isNotBlank()) { Text("Test & enable catalog") }
            }
            if (catalogs.none { it.enabled }) Text("No catalogs enabled. Add a catalog you trust, or connect an endpoint directly.", color = HouseMuted)
            catalogs.forEach { catalog ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = catalog.enabled, onCheckedChange = { enabled -> scope.launch { store.saveCatalog(catalog.copy(enabled = enabled)) } })
                    Column(Modifier.weight(1f)) {
                        Text(catalog.name, fontWeight = FontWeight.SemiBold)
                        Text(catalog.url, color = HouseMuted, fontSize = 10.sp)
                        Text(if (catalog.savedAt > 0) "Updated ${checkedAt(catalog.savedAt)}" else "Not checked", color = HouseMuted, fontSize = 10.sp)
                        catalog.error?.let { Text("Stale · $it", color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
                    }
                }
                if (catalog.enabled) runCatching { OracleRepository.listings(catalog) }.getOrDefault(emptyList())
                    .filter { query.isBlank() || it.name.contains(query, true) || it.publisher.contains(query, true) }.forEach { agent ->
                        AgentCard(agent, "Source: ${catalog.name}") {
                            TextButton(onClick = { editing = agent; adding = true }) { Text("Review & install") }
                        }
                    }
            }
        } else {
            if (agents.isEmpty()) Text("No installed agent connections. Start with Add endpoint.", color = HouseMuted)
            agents.filter { it.status != "Removed" && (query.isBlank() || it.name.contains(query, true)) }.forEach { agent ->
                val live = (connectionState as? ConnectionState.Connected)?.gateway?.value == agent.endpoint
                AgentCard(agent, "${if (agent.enabled) if (live) "Connected" else "Ready to connect" else agent.status} · Last check: ${if (agent.checkedAt == 0L) "not checked" else checkedAt(agent.checkedAt)}") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        TextButton(onClick = { editing = agent; adding = true }) { Text("Edit & retest") }
                        TextButton(enabled = agent.enabled, onClick = { open(SavedGateway(agent.endpoint, name = agent.name), agent.profileId) }) { Text("Open chat") }
                        if (agent.enabled) TextButton(onClick = { scope.launch { store.saveAgent(agent.copy(enabled = false, status = "Disconnected", error = null)) } }) { Text("Disconnect") }
                        if (!agent.enabled) TextButton(onClick = { scope.launch { store.saveAgent(agent.copy(enabled = false, status = "Removed")) } }) { Text("Remove connection") }
                    }
                }
            }
            if (savedGateways.gateways.isNotEmpty()) {
                HouseHeading("Hermes bot profiles", "Create and edit profiles on the selected gateway.")
                savedGateways.ordered.forEach { gateway -> TextButton(onClick = { open(gateway, null) }) { Text(gateway.label) } }
                Button(onClick = manageBots) { Text("Manage bot profiles") }
            }
        }
    }
    if (adding) EndpointEditor(editing, store, adapter, connection, bots, open, onClose = { adding = false; editing = null })
}

@Composable
private fun AgentCard(agent: AgentEndpoint, detail: String, actions: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = HousePanel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FacetToken(FacetCut.entries.firstOrNull { it.name == agent.cut } ?: FacetCut.Hex, Color(0xFF000000 or agent.color.toLong()), agent.name, size = 38.dp)
                Column(Modifier.weight(1f)) { Text(agent.name, fontWeight = FontWeight.Bold); Text("${agent.publisher} · ${agent.endpointType}", fontSize = 11.sp, color = HouseMuted) }
            }
            Text(detail, fontSize = 11.sp, color = HouseMuted)
            Text(agent.endpoint, fontSize = 11.sp, color = HouseMuted)
            agent.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            actions()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EndpointEditor(original: AgentEndpoint?, store: StarsteelStore, adapter: AgentAdapter, connection: GatewayConnection,
    bots: BotsApi, open: (SavedGateway, String?) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by rememberSaveable(original?.id) { mutableStateOf(original?.name ?: "Hermes") }
    var endpoint by rememberSaveable(original?.id) { mutableStateOf(original?.endpoint ?: store.draft("oracle-endpoint")) }
    var cut by rememberSaveable(original?.id) { mutableStateOf(FacetCut.entries.firstOrNull { it.name == original?.cut } ?: FacetCut.Hex) }
    // Guide 06: pre-suggest the favorite color (Cobalt for Hermes); the swatches below always win when picked.
    var color by rememberSaveable(original?.id) { mutableStateOf(original?.color ?: suggestedFacetColor(original?.name ?: "Hermes")) }
    var consent by rememberSaveable(original?.id) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val id = rememberSaveable(original?.id) { original?.id ?: UUID.randomUUID().toString() }
    val permissions = original?.permissions ?: listOf("Messages and attachments you choose to send", "Selected bot profile and its capabilities")
    ModalBottomSheet(onDismissRequest = { if (!busy) onClose() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            HouseHeading("Review connection", original?.publisher ?: "Direct or self-hosted endpoint")
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = endpoint, onValueChange = { endpoint = it; store.saveDraft("oracle-endpoint", runCatching { OracleRepository.endpoint(it).value }.getOrDefault("")) }, label = { Text("Hermes server URL") }, modifier = Modifier.fillMaxWidth())
            FacetToken(cut, Color(0xFF000000 or color.toLong()), name, size = 78.dp)
            Text("Token cut", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                FacetCut.entries.forEach { option -> FilterChip(selected = cut == option, onClick = { cut = option }, label = { Text(option.name) },
                    leadingIcon = { FacetToken(option, Color(0xFF000000 or color.toLong()), option.name, size = 17.dp) }) }
            }
            Text("Favorite color · violet when no suggestion is available", color = HouseMuted, fontSize = 12.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                favoriteColors.forEach { swatch -> Box(Modifier.size(48.dp).clip(CircleShape)
                    .background(Color(0xFF000000 or swatch.toLong())).clickable { color = swatch }.semantics { contentDescription = "Favorite color ${cssHex(swatch)}" }) }
            }
            Text("Access requested", fontWeight = FontWeight.SemiBold)
            permissions.forEach { Text("• $it", color = HouseMuted, fontSize = 12.sp) }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = consent, onCheckedChange = { consent = it }); Text("I approve this destination and access.", fontSize = 12.sp) }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            fun pending(): AgentEndpoint {
                val url = OracleRepository.endpoint(endpoint).value
                return AgentEndpoint(id, original?.sourceId ?: "direct", original?.agentId ?: id, name.trim().ifBlank { "Hermes" },
                    original?.publisher ?: "Direct endpoint", url, original?.endpointType ?: "hermes", permissions, cut.name, color,
                    profileId = original?.profileId ?: "default")
            }
            Button(enabled = consent && !busy && name.isNotBlank() && endpoint.isNotBlank(), onClick = {
                busy = true; message = null
                scope.launch {
                    try {
                        val candidate = pending()
                        require(candidate.endpointType == "hermes") { "This endpoint type does not have an installed adapter." }
                        connection.disableEndpoints(store.agents.value.disabledEndpoints() - candidate.endpoint)
                        val report = adapter.test(OracleRepository.endpoint(candidate.endpoint))
                        val passed = report.results.size == CheckStage.entries.size && report.results.values.all { it is StageResult.Passed }
                        val failed = report.failedStage
                        val status = if (passed) "Connected" else if (failed == CheckStage.SignIn) "Sign-in required" else "Check failed"
                        val result = candidate.copy(status = status, checkedAt = System.currentTimeMillis(), enabled = passed,
                            error = if (passed) null else if (failed == CheckStage.SignIn) "Continue to Hermes sign-in, then return here and retest." else "${failed?.name ?: "Connection"} check did not pass. Your draft is saved.")
                        store.saveAgent(result)
                        store.saveIdentity(candidate.endpoint, candidate.profileId, FacetIdentity(cut, color))
                        if (passed && connection.isConnectedTo(candidate.endpoint)) runCatching {
                            bots.updateMeta(candidate.profileId, mapOf("umbralFacet" to JsonPrimitive(cut.name.lowercase()), "color" to JsonPrimitive(cssHex(color)), "custom" to JsonPrimitive(true)))
                        }
                        message = if (passed) "Connection passed. Open the installed connection to chat." else result.error
                        if (passed) onClose()
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { message = e.message?.take(160) ?: "The test could not finish. Your draft is still here." }
                    finally { busy = false }
                }
            }) { Text(if (busy) "Testing…" else "Test & install") }
            OutlinedButton(enabled = !busy && endpoint.isNotBlank(), onClick = { scope.launch {
                try { val candidate = pending(); store.saveAgent(candidate); store.saveIdentity(candidate.endpoint, candidate.profileId, FacetIdentity(cut, color)); message = "Draft saved." }
                catch (_: Exception) { message = "Check the server address. Credentials belong in the sign-in screen." }
            } }) { Text("Save draft") }
            TextButton(enabled = consent && !busy && (original?.endpointType ?: "hermes") == "hermes", onClick = {
                runCatching { pending() }.onSuccess { candidate ->
                    scope.launch {
                        store.saveAgent(candidate.copy(status = "Sign-in required"))
                        store.saveIdentity(candidate.endpoint, candidate.profileId, FacetIdentity(cut, color))
                        onClose(); open(SavedGateway(candidate.endpoint, name = candidate.name), candidate.profileId)
                    }
                }.onFailure { message = "Check the server address first." }
            }) { Text("Continue to Hermes sign-in") }
            TextButton(enabled = !busy, onClick = onClose) { Text("Close") }
        }
    }
}

private fun checkedAt(epoch: Long): String = Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))
