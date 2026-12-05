package dev.hermeskotlin.android.umbral

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hermeskotlin.core.bots.Bot
import dev.hermeskotlin.core.models.displayModelName
import dev.hermeskotlin.core.models.displayProviderName
import dev.hermeskotlin.ui.QuickChatRecipient
import dev.hermeskotlin.ui.QuickChatState
import dev.hermeskotlin.ui.bots.BotAvatar

private enum class RecipientKind(val label: String) {
    Hermes("Hermes"),
    Model("Model"),
    Bot("Bot"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun QuickChatBar(
    state: QuickChatState, start: (QuickChatRecipient, String) -> Unit, onOpenChange: (Boolean) -> Unit = {},
) {
    var open by rememberSaveable(state.gateway) { mutableStateOf(false) }
    var kind by rememberSaveable { mutableStateOf(RecipientKind.Hermes) }
    var botName by rememberSaveable(state.gateway) { mutableStateOf<String?>(null) }
    val drafts = rememberSaveableStateHolder()
    SideEffect { onOpenChange(open) }
    DisposableEffect(Unit) { onDispose { onOpenChange(false) } }
    val activeBot = state.activeBot
    val model = state.activeModel?.let(::displayModelName)
    val provider = state.activeProvider?.let { displayProviderName(it) }

    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            activeBot?.let { BotAvatar(it, state.avatars[it.name], size = 24.dp) }
            Column(Modifier.weight(1f)) {
                Text(
                    activeBot?.label ?: state.activeName ?: state.profileName,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val detail = listOfNotNull(model, provider).joinToString(" · ")
                if (detail.isNotEmpty()) {
                    Text(
                        detail, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TextButton(onClick = { open = true }) { Text("Quick Chat") }
        }
    }
    if (!open) return

    val bot = state.bots.firstOrNull { it.name == botName }
    val recipient = when (kind) {
        RecipientKind.Hermes -> QuickChatRecipient.Hermes
        RecipientKind.Model -> QuickChatRecipient.Model
        RecipientKind.Bot -> bot?.let({ QuickChatRecipient.BotProfile(it) })
    }
    ModalBottomSheet(onDismissRequest = { open = false }) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Quick Chat", style = MaterialTheme.typography.headlineSmall)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecipientKind.entries.forEach { option ->
                    FilterChip(
                        selected = kind == option,
                        onClick = { kind = option },
                        label = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(option.label)
                                if (option == RecipientKind.Bot && state.bots.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        state.bots.take(3).forEach { BotAvatar(it, picture = state.avatars[it.name], size = 10.dp) }
                                        if (state.bots.size > 3) {
                                            Text("+${state.bots.size - 3}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        },
                    )
                }
            }
            if (kind == RecipientKind.Bot) {
                BotPicker(state, bot) { botName = it.name }
            }
            if (recipient == QuickChatRecipient.Model) {
                Text("Choose a model and provider before writing your message.")
                Button(onClick = {
                    open = false
                    start(recipient, "")
                }) { Text("Choose model") }
            } else if (recipient != null) {
                val name = bot?.label?.takeIf { kind == RecipientKind.Bot } ?: state.profileName
                val recipientKey = if (kind == RecipientKind.Bot) "bot/${bot?.name}" else "profile/${state.profileId.orEmpty()}"
                val draftKey = "${state.gateway}|$recipientKey"
                drafts.SaveableStateProvider(draftKey) {
                    var draft by rememberSaveable { mutableStateOf("") }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Message $name") },
                        minLines = 2,
                        maxLines = 5,
                    )
                    Button(onClick = {
                        val text = draft
                        start(recipient, text)
                        draft = ""
                        open = false
                    }) { Text("Open chat") }
                }
            } else if (state.bots.isEmpty()) {
                Text("No bots available for this gateway.")
            }
        }
    }
}

@Composable
private fun BotPicker(state: QuickChatState, selected: Bot?, choose: (Bot) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { expanded = true }, enabled = state.bots.isNotEmpty()) {
        selected?.let {
            BotAvatar(it, state.avatars[it.name], Modifier.padding(end = 6.dp), 24.dp)
        }
        Text(selected?.label ?: "Choose bot")
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        state.bots.forEach { bot ->
            DropdownMenuItem(
                text = { Text(bot.label) },
                leadingIcon = {
                    BotAvatar(bot, state.avatars[bot.name], size = 24.dp)
                },
                onClick = {
                    choose(bot)
                    expanded = false
                },
            )
        }
    }
}
