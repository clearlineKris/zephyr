package dev.hermeskotlin.ui

import dev.hermeskotlin.core.bots.Bot
import dev.hermeskotlin.core.sessions.SessionSummary
import androidx.compose.runtime.staticCompositionLocalOf

/** Android's primary navigation replaces the chat-only hamburger action. */
val LocalAppDrawer = staticCompositionLocalOf<(() -> Unit)?> { null }

/** The Android sheet chooses a recipient; the shared app owns the actual chat route. */
sealed interface QuickChatRecipient {
    data object Hermes : QuickChatRecipient
    data object Model : QuickChatRecipient
    data class BotProfile(val bot: Bot) : QuickChatRecipient
}

data class QuickChatState(
    val gateway: String,
    val profileId: String?,
    val bots: List<Bot>,
    val avatars: Map<String, ByteArray>,
    val profileName: String,
    val activeBot: Bot?,
    val activeName: String?,
    val activeModel: String?,
    val activeProvider: String?,
    val showHub: Boolean = false,
    val threadId: String? = null,
    val recent: List<SessionSummary> = emptyList(),
    val onOpenRecent: (SessionSummary) -> Unit = {},
)
