package dev.hermeskotlin.ui

import dev.hermeskotlin.core.bots.Bot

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
)
