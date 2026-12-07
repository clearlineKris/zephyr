package dev.hermeskotlin.android.umbral

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hermeskotlin.android.HermesApplication
import dev.hermeskotlin.core.bots.Bot
import dev.hermeskotlin.core.models.displayModelName
import dev.hermeskotlin.core.models.displayProviderName
import dev.hermeskotlin.ui.QuickChatRecipient
import dev.hermeskotlin.ui.QuickChatState
import dev.hermeskotlin.ui.bots.BotAvatar
import dev.hermeskotlin.ui.bots.FacetToken
import dev.hermeskotlin.ui.bots.LocalFacetPreferences
import dev.hermeskotlin.core.bots.FacetIdentity
import dev.hermeskotlin.core.bots.facetIdentity
import dev.hermeskotlin.core.bots.facetKey
import androidx.compose.ui.graphics.Color

private enum class RecipientKind(val label: String) { Hermes("Hermes"), Models("Models"), Bots("Bots") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickChatBar(state: QuickChatState, start: (QuickChatRecipient, String) -> Unit, onOpenChange: (Boolean) -> Unit = {}) {
    var open by rememberSaveable(state.gateway) { mutableStateOf(false) }
    var accentMenu by remember { mutableStateOf(false) }
    val preferences = LocalFacetPreferences.current
    val savedIdentity = preferences?.identities?.collectAsState()?.value.orEmpty()
    SideEffect { onOpenChange(open) }
    DisposableEffect(Unit) { onDispose { onOpenChange(false) } }
    if (state.showHub) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Chats", fontWeight = FontWeight.Bold, fontSize = 28.sp)
            RecipientComposer(state, start)
            Text("Recent chats", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (state.recent.isEmpty()) Text("Your conversations will appear here.", color = HouseMuted)
            state.recent.forEach { recent ->
                Card(onClick = { state.onOpenRecent(recent) }, colors = CardDefaults.cardColors(containerColor = HousePanel)) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val bot = state.bots.firstOrNull { it.name == state.profileId } ?: Bot(Bot.DEFAULT)
                        BotAvatar(bot, state.avatars[bot.name], size = 27.dp)
                        Column(Modifier.weight(1f)) {
                            Text(recent.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            // Each row names its own chat (its model, else its source), not the open profile.
                            Text(recent.model ?: recent.source ?: state.profileName, color = HouseMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    } else Surface(color = HousePanel) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val face = state.activeBot ?: state.bots.firstOrNull { it.name == (state.profileId ?: Bot.DEFAULT) } ?: Bot(Bot.DEFAULT)
            val profileFace = savedIdentity[facetKey(state.gateway, face.name)] ?: face.facetIdentity()
            val threadFace = state.threadId?.let { savedIdentity[facetKey(state.gateway, "thread/$it")] } ?: profileFace
            FacetToken(profileFace.cut, Color(0xFF000000 or threadFace.color.toLong()), face.label, size = 25.dp)
            Column(Modifier.weight(1f)) {
                Text(state.activeBot?.label ?: state.activeName ?: state.profileName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val detail = listOfNotNull(state.activeModel?.let(::displayModelName), state.activeProvider?.let { displayProviderName(it) }).joinToString(" · ")
                if (detail.isNotBlank()) Text(detail, fontSize = 10.sp, color = HouseMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box {
                TextButton(onClick = { accentMenu = true }, enabled = state.threadId != null) { Text("Color") }
                DropdownMenu(expanded = accentMenu, onDismissRequest = { accentMenu = false }) {
                    listOf(0x8B5CF6, 0x315FFF, 0xCC6B95, 0x55AD78, 0xC78850, 0xD4B14F).forEach { color ->
                        DropdownMenuItem(text = { Text("This thread · #${color.toString(16).padStart(6, '0').uppercase()}") }, onClick = {
                            state.threadId?.let { preferences?.saveIdentity(state.gateway, "thread/$it", FacetIdentity(profileFace.cut, color)) }; accentMenu = false
                        })
                    }
                }
            }
            TextButton(onClick = { open = true }) { Text("Quick Chat") }
        }
    }
    if (open) ModalBottomSheet(onDismissRequest = { open = false }) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Quick Chat", fontSize = 23.sp, fontWeight = FontWeight.Bold)
            RecipientComposer(state) { recipient, text -> start(recipient, text); open = false }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipientComposer(state: QuickChatState, start: (QuickChatRecipient, String) -> Unit) {
    val context = LocalContext.current
    val store = (context.applicationContext as? HermesApplication)?.starsteel
    var kind by rememberSaveable(state.gateway) { mutableStateOf(RecipientKind.Hermes) }
    var selectedBot by rememberSaveable(state.gateway) { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    val bot = state.bots.firstOrNull { it.name == selectedBot }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        RecipientKind.entries.forEach { option ->
            FilterChip(selected = kind == option, onClick = { kind = option }, label = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(option.label)
                    if (option == RecipientKind.Bots && state.bots.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        state.bots.take(3).forEach { BotAvatar(it, state.avatars[it.name], size = 10.dp) }
                        if (state.bots.size > 3) Text("+${state.bots.size - 3}", fontSize = 8.sp)
                    }
                }
            })
        }
    }
    if (kind == RecipientKind.Bots) {
        Box {
            OutlinedButton(onClick = { choosing = true }, enabled = state.bots.isNotEmpty()) {
                bot?.let { BotAvatar(it, state.avatars[it.name], size = 20.dp); Spacer(Modifier.width(7.dp)) }
                Text(bot?.label ?: if (state.bots.isEmpty()) "No bots on this gateway" else "Choose bot")
            }
            DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                state.bots.forEach { b -> DropdownMenuItem(text = { Text(b.label) }, leadingIcon = { BotAvatar(b, state.avatars[b.name], size = 24.dp) },
                    onClick = { selectedBot = b.name; choosing = false }) }
            }
        }
    }
    if (kind == RecipientKind.Models) {
        Text("Choose the model and provider for a separate thread.", fontSize = 12.sp, color = HouseMuted)
        Button(onClick = { start(QuickChatRecipient.Model, "") }) { Text("Choose model") }
    } else if (kind != RecipientKind.Bots || bot != null) {
        val recipient = if (kind == RecipientKind.Bots && bot != null) QuickChatRecipient.BotProfile(bot) else QuickChatRecipient.Hermes
        val name = if (recipient is QuickChatRecipient.BotProfile) recipient.bot.label else state.profileName
        val recipientKey = state.gateway + "/" + if (recipient is QuickChatRecipient.BotProfile) "bot/${recipient.bot.name}" else "profile/${state.profileId.orEmpty()}"
        key(recipientKey) {
            var draft by rememberSaveable { mutableStateOf(store?.draft("chat/$recipientKey").orEmpty()) }
            Card(colors = CardDefaults.cardColors(containerColor = HousePanel)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quick Chat · $name", fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = draft, onValueChange = { draft = it; runCatching { store?.saveDraft("chat/$recipientKey", it) } },
                        label = { Text("Message $name") }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Draft for $name" }, minLines = 1, maxLines = 5)
                    Button(onClick = { store?.saveDraft("chat/$recipientKey", draft); start(recipient, draft) }) { Text("Open chat with $name") }
                }
            }
        }
    }
}
