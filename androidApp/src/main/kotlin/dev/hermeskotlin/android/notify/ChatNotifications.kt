package dev.hermeskotlin.android.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.media.session.MediaSession
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import dev.hermeskotlin.core.bots.Bot
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import dev.hermeskotlin.android.HeraldActivity
import dev.hermeskotlin.android.R
import dev.hermeskotlin.core.chat.replyTextOrNull
import dev.hermeskotlin.core.chat.ApprovalChoice
import dev.hermeskotlin.core.chat.InputRequest
import dev.hermeskotlin.core.chat.choicesAway
import dev.hermeskotlin.core.connection.ConnectionState
import dev.hermeskotlin.core.inbox.InboxNotice
import dev.hermeskotlin.core.inbox.InboxNotices
import dev.hermeskotlin.core.phone.CallOpeners
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Builds and posts every notification the app shows; the actions land in [NotificationActionReceiver]. */
/** One bot's line in a room's notification, with when it was written. */
data class RoomNotice(val bot: Bot, val picture: ByteArray?, val text: String, val at: Long)

class ChatNotifications(
    private val context: Context,
    /** Why the agent called, for a call picked up on the watch to open with. */
    private val openers: CallOpeners = CallOpeners(),
) : InboxNotices {

    private val manager = NotificationManagerCompat.from(context)

    init {
        // Running turns once had a louder channel of their own; remove legacy call & working channels (ZPH-002 / ZPH-003).
        manager.deleteNotificationChannel(CHANNEL_WORKING_OLD)
        manager.deleteNotificationChannel(CHANNEL_CALLS)
        createChannels()
    }

    private fun str(id: Int, vararg args: Any): String = context.getString(id, *args)

    /** What a finished turn says when its reply has no words. */
    val finished: String get() = str(R.string.notification_finished)

    /**
     * Creates the channels, or renames them: made again with the same ids after the language changes, Android keeps
     * their settings and takes the new names and descriptions.
     */
    fun createChannels() {
        manager.createNotificationChannelsCompat(
            listOfNotNull(
                NotificationChannelCompat.Builder(CHANNEL_CONNECTION, NotificationManagerCompat.IMPORTANCE_MIN)
                    .setName(str(R.string.channel_connection_name))
                    .setDescription(str(R.string.channel_connection_description))
                    .setShowBadge(false)
                    .build(),
                // Live Updates come with Android 16; before it the category would stay empty in the system settings.
                NotificationChannelCompat.Builder(CHANNEL_LIVE_UPDATE, NotificationManagerCompat.IMPORTANCE_LOW)
                    .setName(str(R.string.channel_live_update_name))
                    .setShowBadge(false)
                    .build()
                    .takeIf { Build.VERSION.SDK_INT >= 36 },
                NotificationChannelCompat.Builder(CHANNEL_REQUESTS, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(str(R.string.channel_requests_name))
                    .setDescription(str(R.string.channel_requests_description))
                    .build(),
                NotificationChannelCompat.Builder(CHANNEL_REPLIES, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName(str(R.string.channel_replies_name))
                    .setDescription(str(R.string.channel_replies_description))
                    .build(),
                NotificationChannelCompat.Builder(CHANNEL_BOTS, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName(str(R.string.channel_bots_name))
                    .setDescription(str(R.string.channel_bots_description))
                    .build(),
                NotificationChannelCompat.Builder(CHANNEL_INBOX, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName(str(R.string.channel_inbox_name))
                    .setDescription(str(R.string.channel_inbox_description))
                    .build(),
                NotificationChannelCompat.Builder(CHANNEL_INBOX_FAILED, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(str(R.string.channel_inbox_failed_name))
                    .setDescription(str(R.string.channel_inbox_failed_description))
                    .build(),
                NotificationChannelCompat.Builder(CHANNEL_VOICE, NotificationManagerCompat.IMPORTANCE_LOW)
                    .setName(str(R.string.channel_voice_name))
                    .setDescription(str(R.string.channel_voice_description))
                    .setShowBadge(false)
                    .build(),
                NotificationChannelCompat.Builder(CHANNEL_EXCEPTIONS, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName("Exceptions & errors")
                    .setDescription("Failed turns, gateway/provider errors, and unresolved operational conditions.")
                    .build(),
            ),
        )
    }

    /** Kept for WatchRinger/PebbleRinger compatibility; phone-call ringing is removed in Zephyr (ZPH-002). */
    class Ringing(
        val id: String,
        val storedSessionId: String?,
        val title: String?,
        val request: InputRequest?,
        val talk: Boolean = false,
    )

    private val _ringing = MutableStateFlow<Map<String, Ringing>>(emptyMap())

    var voiceOn: () -> Boolean = { false }
    var quietUntil: () -> Int? = { null }

    interface AlsoRings {
        fun ring(call: Ringing): Boolean
        fun stop(requestId: String)
        fun gone(requestId: String) = Unit
        fun showsCall(requestId: String, show: Boolean?, by: AlsoRings): Boolean? = show
    }

    class AllRings(private val rings: List<AlsoRings>) : AlsoRings {
        override fun ring(call: Ringing): Boolean = false
        override fun stop(requestId: String) = rings.forEach { it.stop(requestId) }
        override fun gone(requestId: String) = rings.forEach { it.gone(requestId) }
    }

    var alsoRings: AlsoRings? = null
    val ringing: StateFlow<Map<String, Ringing>> = _ringing.asStateFlow()

    val canPost: Boolean
        get() = manager.areNotificationsEnabled() && (
            android.os.Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            )

    private var liveUpdateToken = 0
    private var liveUpdateVisible = false
    private var liveUpdatePosted = false
    private var liveUpdateDismissed = false

    internal fun postLiveUpdate(state: LiveUpdateState?, chat: String?, title: String?, approval: Boolean, bots: BotNotifier) {
        if (liveUpdateDismissed) return
        val status = str(when {
            state == null -> R.string.notification_live_idle
            approval -> R.string.notification_live_approval
            state.needsYou -> R.string.notification_live_waiting
            else -> R.string.notification_live_working
        })
        val builder = base(CHANNEL_LIVE_UPDATE, chat, title)
            .setContentTitle(str(R.string.app_name))
            .setContentText(title?.let { "$it · $status" } ?: status)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setOngoing(state != null)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setRequestPromotedOngoing(state != null)
            .setDeleteIntent(action(NotificationActionReceiver.ACTION_LIVE_UPDATE_CLEARED, liveUpdateToken.toString()) {
                putExtra(NotificationActionReceiver.EXTRA_LIVE_UPDATE, liveUpdateToken)
            })
        if (chat != null) {
            val destination = bots.botWithChat(chat)?.let { openBot(it, chat) } ?: openApp(chat, title)
            val actionLabel = str(if (state?.needsYou == true) R.string.notification_live_review else R.string.notification_live_open)
            builder.setContentIntent(destination)
                .addAction(0, actionLabel, destination)
        }
        if (state != null) {
            val count = "%d".format(state.count)
            builder.setLargeIcon(liveUpdateIcon(context, state.icons, count, state.needsYou, bots))
                .setShortCriticalText(if (state.needsYou) "⚠" else count)
        } else if (chat != null) {
            builder.setLargeIcon(liveUpdateIcon(context, listOf(chat), null, false, bots))
        }
        liveUpdateVisible = post(null, LIVE_UPDATE_ID, builder.build())
        liveUpdatePosted = liveUpdatePosted || liveUpdateVisible
    }

    internal fun dismissLiveUpdate(token: Int) {
        if (token != liveUpdateToken) return
        liveUpdateDismissed = true
        liveUpdateVisible = false
    }

    internal fun hideLiveUpdate() {
        if (!liveUpdateVisible) return
        manager.cancel(null, LIVE_UPDATE_ID)
        liveUpdateVisible = false
    }

    internal fun clearPreviousLiveUpdate() = manager.cancel(null, LIVE_UPDATE_ID)

    internal fun endLiveUpdate() {
        hideLiveUpdate()
        resetLiveUpdateDismissal()
    }

    internal fun resetLiveUpdateDismissal() {
        if (liveUpdatePosted) liveUpdateToken++
        liveUpdatePosted = false
        liveUpdateDismissed = false
    }

    /** The quiet notification Android requires while [ChatService] keeps the connection up. */
    fun ongoing(connection: ConnectionState, pushAnywhere: Boolean = false): Notification {
        val text = when {
            connection is ConnectionState.Connected -> str(R.string.notification_connected)
            connection is ConnectionState.Connecting || connection is ConnectionState.Reconnecting -> str(R.string.notification_reconnecting)
            // Notifications anywhere holds the ntfy stream instead, so no connection isn't something wrong.
            pushAnywhere -> str(R.string.notification_push_anywhere)
            else -> str(R.string.notification_not_connected)
        }
        return base(CHANNEL_CONNECTION)
            .setContentTitle(str(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicSummary(str(R.string.app_name), "Active background session"))
            // Shown at once: Android holds a deferred one back, and updates to it with it.
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, str(R.string.notification_turn_off), action(NotificationActionReceiver.ACTION_DISCONNECT, "disconnect"))
            .build()
    }

    /**
     * The ongoing notification of [SignInService] while a sign-in waits for the browser to come back: quiet, and gone
     * as soon as the sign-in ends. A tap brings Kyllene back, where the sign-in can be cancelled.
     */
    fun signIn(): Notification = base(CHANNEL_CONNECTION)
        .setContentTitle(str(R.string.notification_sign_in_title))
        .setContentText(str(R.string.notification_sign_in_text))
        .setOngoing(true)
        .setAutoCancel(false)
        .setSilent(true)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .build()

    /** The ongoing notification of a voice chat kept up like a call ([VoiceCallService]): back to it, or [end] it. */
    fun voiceCall(end: PendingIntent): Notification = base(CHANNEL_VOICE)
        .setContentTitle(str(R.string.notification_voice_title))
        .setContentText(str(R.string.notification_voice_text))
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setOngoing(true)
        .setAutoCancel(false)
        .setSilent(true)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .addAction(0, str(R.string.notification_voice_end), end)
        .build()

    /**
     * The ongoing notification of a reply read aloud kept up like music ([ReadAloudService]): a media notification of
     * [session], so the lock screen shows it with Pause or Resume ([toggle]) and [stop]. It says nothing of the reply.
     */
    fun readAloud(session: MediaSession.Token, paused: Boolean, toggle: PendingIntent, stop: PendingIntent): Notification {
        val builder = Notification.Builder(context, CHANNEL_VOICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentIntent(openApp(null, null))
            .setContentTitle(str(R.string.notification_read_aloud_title))
            .setContentText(str(R.string.notification_read_aloud_text))
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, if (paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause),
                    str(if (paused) R.string.notification_read_aloud_resume else R.string.notification_read_aloud_pause),
                    toggle,
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, android.R.drawable.ic_menu_close_clear_cancel),
                    str(R.string.notification_read_aloud_stop),
                    stop,
                ).build(),
            )
            .setStyle(Notification.MediaStyle().setMediaSession(session).setShowActionsInCompactView(0, 1))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        return builder.build()
    }

    fun postOngoing(connection: ConnectionState, pushAnywhere: Boolean = false) =
        post(null, WORKING_ID, ongoing(connection, pushAnywhere))

    /**
     * A question the agent is blocked on, answerable in place when it fits a notification. Every answer
     * asks for an unlock first: from a locked phone, Approve would run a command for whoever holds it.
     * With [ring] an approval or a question rings like a call instead, once ([postCall]); passwords and codes never
     * ring, they're typed in the app. With [talk] too, answering puts Hermes on the line instead of opening the chat.
     * False when Herald may not post notifications.
     */
    fun postRequest(
        storedSessionId: String?,
        title: String?,
        request: InputRequest,
        @Suppress("UNUSED_PARAMETER") ring: Boolean = false,
        @Suppress("UNUSED_PARAMETER") talk: Boolean = false,
        quiet: Boolean = false,
    ): Boolean {
        val builder = base(CHANNEL_REQUESTS, storedSessionId, title)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicSummary(str(R.string.app_name), "Hermes needs your attention"))
            .setSubText(title)
        // [quiet]: asked on a call from the watch. It waits here in case that call doesn't get it answered,
        // without a sound, and without showing on the watch over the call.
        if (quiet) builder.setSilent(true).setLocalOnly(true)
        when (request) {
            is InputRequest.Approval -> {
                val body = listOf(request.description, request.command).filter { it.isNotBlank() }.joinToString("\n\n")
                builder.setContentTitle(str(R.string.notification_approve_title))
                    .setContentText(request.command.ifBlank { request.description })
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                // "Always" is too big a decision for a notification; it stays in the app.
                request.choicesAway.forEach { choice ->
                    builder.addAction(
                        NotificationCompat.Action.Builder(
                            0,
                            str(choice.label),
                            action(NotificationActionReceiver.ACTION_APPROVE, request.id + choice.wire) {
                                putExtra(NotificationActionReceiver.EXTRA_REQUEST_ID, request.id)
                                putExtra(NotificationActionReceiver.EXTRA_CHOICE, choice.wire)
                            },
                        ).setAuthenticationRequired(true).build(),
                    )
                }
            }
            is InputRequest.Clarify -> {
                val question = request.questions.singleOrNull()
                val count = request.questions.size
                builder.setContentTitle(str(R.string.notification_question_title))
                    .setContentText(question?.question ?: context.resources.getQuantityString(R.plurals.notification_questions, count, count))
                    .setStyle(NotificationCompat.BigTextStyle().bigText(request.questions.joinToString("\n") { it.question }))
                if (question != null && !request.batch && !question.multiSelect) {
                    val input = RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT)
                        .setLabel(str(R.string.notification_your_answer))
                        .setChoices(question.choices.toTypedArray())
                        .build()
                    builder.addAction(
                        NotificationCompat.Action.Builder(
                            0,
                            str(R.string.notification_answer),
                            action(NotificationActionReceiver.ACTION_CLARIFY, request.id, mutable = true) {
                                putExtra(NotificationActionReceiver.EXTRA_REQUEST_ID, request.id)
                            },
                        ).addRemoteInput(input).setAllowGeneratedReplies(false).setAuthenticationRequired(true).build(),
                    )
                }
            }
            // Passwords and codes are typed in the app only; a tap opens the chat.
            is InputRequest.Secret -> builder
                .setContentTitle(
                    when (request.kind) {
                        InputRequest.Secret.Kind.Sudo -> str(R.string.notification_secret_sudo)
                        InputRequest.Secret.Kind.Secret -> str(R.string.notification_secret_secret)
                        InputRequest.Secret.Kind.VaultUnlock -> str(R.string.notification_secret_vault_unlock)
                        InputRequest.Secret.Kind.VaultCode -> str(R.string.notification_secret_vault_code)
                    },
                )
                .setContentText(request.command ?: request.prompt)
            is InputRequest.VaultSaveLogin -> builder
                .setContentTitle(request.title)
                .setContentText(
                    str(R.string.notification_vault_no_login, request.site.ifBlank { str(R.string.notification_vault_this_site) }),
                )
        }
        return post(request.id, REQUEST_ID, builder.build())
    }

    fun cancelRequest(id: String) {
        manager.cancel(id, REQUEST_ID)
    }

    fun showOnWatch(requestId: String, want: Boolean?, by: AlsoRings) = Unit
    fun decline(requestId: String) = Unit
    fun answeredOnWatch(requestId: String) = Unit
    fun declinedOnWatch(requestId: String) = Unit
    fun answered(requestId: String) = Unit

    /** A finished turn, with an inline Reply that sends the next prompt to the same chat. */
    fun postReply(storedSessionId: String, title: String?, text: String, failed: Boolean) {
        if (!failed && text.replyTextOrNull() == null) return
        val preview = text.toPlainText().take(MAX_PREVIEW)
            // A reply that is only a picture is still a reply; other markup that renders as nothing isn't.
            .ifBlank {
                when {
                    failed -> str(R.string.notification_turn_failed_text)
                    MARKDOWN_IMAGE.containsMatchIn(text) -> finished
                    else -> return
                }
            }
        val input = RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT).setLabel(str(R.string.notification_message_hermes)).build()
        val channel = if (failed) CHANNEL_EXCEPTIONS else CHANNEL_REPLIES
        val notification = base(channel, storedSessionId, title)
            .setCategory(if (failed) NotificationCompat.CATEGORY_ERROR else NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                publicSummary(
                    str(R.string.app_name),
                    if (failed) str(R.string.notification_turn_failed) else "Task completed",
                ),
            )
            .setContentTitle(
                if (failed) str(R.string.notification_turn_failed) else title?.takeIf { it.isNotBlank() } ?: str(R.string.notification_hermes_replied),
            )
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
            .addAction(
                NotificationCompat.Action.Builder(
                    0,
                    str(R.string.notification_reply),
                    action(NotificationActionReceiver.ACTION_REPLY, storedSessionId, mutable = true) {
                        putExtra(NotificationActionReceiver.EXTRA_SESSION_ID, storedSessionId)
                    },
                ).addRemoteInput(input).setAllowGeneratedReplies(true).setAuthenticationRequired(true).build(),
            )
            .build()
        post(storedSessionId, REPLY_ID, notification)
    }

    fun cancelReply(storedSessionId: String) = manager.cancel(storedSessionId, REPLY_ID)

    /**
     * A message from [bot], as Android shows a conversation: the bot's face and name, its words, and an
     * inline Reply that goes straight into its chat. Backed by the bot's shortcut, so it sits with
     * conversations and can be prioritised or bubbled like a person's.
     */
    fun postBotMessage(bot: Bot, picture: ByteArray?, storedSessionId: String, text: String, viaPush: Boolean = false) {
        val preview = text.replyTextOrNull()?.toPlainText()?.take(MAX_PREVIEW)
            // As in postReply: a reply that is only a picture is still a reply.
            ?.ifBlank { if (MARKDOWN_IMAGE.containsMatchIn(text)) finished else "" }
            ?.takeIf(String::isNotBlank) ?: return
        // One message can arrive both over the gateway socket and through push: the second copy is dropped.
        // The same words twice from one path are two messages (a bot repeating itself) and both notify.
        val now = System.currentTimeMillis()
        // Every picture says "Finished.": its own Markdown tells two pictures apart.
        val key = bot.name + "\u0000" + (if (preview == finished) text.trim() else preview).take(DEDUPE_PREFIX)
        synchronized(recentBotMessages) {
            recentBotMessages.values.removeAll { now - it.second > DEDUPE_WINDOW_MS }
            val earlier = recentBotMessages[key]
            if (earlier != null && earlier.first != viaPush) {
                recentBotMessages.remove(key)
                return
            }
            recentBotMessages[key] = viaPush to now
        }
        val shortcut = BotShortcuts.push(context, bot, picture)
        val person = BotShortcuts.person(bot, picture)
        val me = Person.Builder().setName(str(R.string.notification_you)).build()
        // Messages stack like a messaging app's until the bot's notification is opened or cleared.
        val history = (unreadBotMessages[bot.name].orEmpty() + (preview to System.currentTimeMillis())).takeLast(MAX_STACKED)
        unreadBotMessages[bot.name] = history
        val input = RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT).setLabel(str(R.string.notification_message_bot, bot.label)).build()
        val notification = NotificationCompat.Builder(context, CHANNEL_BOTS)
            // The bot's own silhouette in the status bar, not Herald's.
            .setSmallIcon(BotIcons.statusIcon(bot))
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentIntent(openBot(bot, storedSessionId))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setShortcutId(shortcut)
            .setLargeIcon(BotIcons.icon(bot, picture).toIcon(context))
            // One-to-one: the conversation is the bot, its face and name the notification's own.
            .setStyle(
                NotificationCompat.MessagingStyle(me).setGroupConversation(false).also { style ->
                    history.forEach { (text, at) -> style.addMessage(text, at, person) }
                },
            )
            .setNumber(history.size)
            .setDeleteIntent(action(NotificationActionReceiver.ACTION_BOT_CLEARED, bot.name) { putExtra(NotificationActionReceiver.EXTRA_BOT, bot.name) })
            .addAction(
                NotificationCompat.Action.Builder(
                    0,
                    str(R.string.notification_reply),
                    action(NotificationActionReceiver.ACTION_BOT_REPLY, bot.name, mutable = true) {
                        putExtra(NotificationActionReceiver.EXTRA_BOT, bot.name)
                        putExtra(NotificationActionReceiver.EXTRA_SESSION_ID, storedSessionId)
                    },
                ).addRemoteInput(input).setAllowGeneratedReplies(true).setAuthenticationRequired(true)
                    .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY).build(),
            )
            .build()
        post(bot.name, BOT_ID, notification)
    }

    /**
     * New lines in the hosted room [roomId], as a group conversation titled with the room's [name]: each
     * line from its bot, with that bot's face. Stacks like a bot's messages until opened or cleared; a tap
     * opens the room.
     */
    fun postRoomMessages(roomId: String, name: String, lines: List<RoomNotice>) {
        val fresh = lines.mapNotNull { line -> line.text.toPlainText().take(MAX_PREVIEW).ifBlank { null }?.let { line.copy(text = it) } }
        if (fresh.isEmpty()) return
        val history = (unreadRoomLines[roomId].orEmpty() + fresh).takeLast(MAX_STACKED)
        unreadRoomLines[roomId] = history
        val me = Person.Builder().setName(str(R.string.notification_you)).build()
        val notification = base(CHANNEL_BOTS)
            .setContentIntent(openRoom(roomId, name))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setStyle(
                NotificationCompat.MessagingStyle(me).setConversationTitle(name).setGroupConversation(true).also { style ->
                    history.forEach { style.addMessage(it.text, it.at, BotShortcuts.person(it.bot, it.picture)) }
                },
            )
            .setNumber(history.size)
            .setDeleteIntent(action(NotificationActionReceiver.ACTION_ROOM_CLEARED, roomId) { putExtra(EXTRA_OPEN_ROOM, roomId) })
            .build()
        post(roomId, ROOM_ID, notification)
    }

    /** The room's notification was swiped away: its stack starts over. */
    fun forgetRoom(roomId: String) {
        unreadRoomLines.remove(roomId)
    }

    /** Each room's lines shown in its notification, oldest first. */
    private val unreadRoomLines = mutableMapOf<String, List<RoomNotice>>()

    /**
     * Opens Herald like its launcher icon does. Named by the activity, not the launch intent, which names the
     * app icon's alias: picking another icon turns that alias off, and a notification posted before then would
     * open nothing.
     */
    private fun appIntent(): Intent = Intent(context, HeraldActivity::class.java)
        .setAction(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)

    private fun openRoom(roomId: String, name: String): PendingIntent {
        val intent = appIntent()
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN_ROOM, roomId)
            .putExtra(EXTRA_OPEN_TITLE, name)
        return PendingIntent.getActivity(context, "room:$roomId".hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun cancelBot(name: String) {
        unreadBotMessages.remove(name)
        manager.cancel(name, BOT_ID)
    }

    /** The bot's notification was swiped away: its stack starts over. */
    fun forgetBot(name: String) {
        unreadBotMessages.remove(name)
    }

    /** Each bot's messages shown in its notification, oldest first, with when they came. */
    private val unreadBotMessages = mutableMapOf<String, List<Pair<String, Long>>>()

    /** Bot messages posted lately: bot and opening words → (came through push, when). */
    private val recentBotMessages = LinkedHashMap<String, Pair<Boolean, Long>>()

    /**
     * A finished run of a cron job the user follows: the job as the title, the start of what it said, and a tap
     * that opens it in the Inbox. One notification per job (a job id is only unique in its profile, [bot]), so a
     * job's next run replaces its last.
     */
    fun postCronRun(gatewayUrl: String, key: String, bot: String, job: String, title: String, text: String, failed: Boolean) {
        val body = text.toPlainText().take(MAX_PREVIEW).ifBlank { if (failed) str(R.string.notification_run_failed_text) else finished }
        val notification = base(if (failed) CHANNEL_INBOX_FAILED else CHANNEL_INBOX)
            .setContentTitle(if (failed) str(R.string.notification_job_failed, title) else title)
            .setContentText(body.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(if (failed) NotificationCompat.CATEGORY_ERROR else NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(openInbox(key))
            // Marks the run this notification shows, which the job's next run replaces: one per run, not per job,
            // so an older run's extras can't stand in for the newer one's.
            .addAction(
                0,
                str(R.string.notification_mark_read),
                action(NotificationActionReceiver.ACTION_INBOX_READ, key + "\u0000" + gatewayUrl, data = inboxUri(gatewayUrl, key)) {
                    putExtra(EXTRA_OPEN_INBOX, key)
                    putExtra(EXTRA_INBOX_GATEWAY, gatewayUrl)
                },
            )
            // What the notification shows, kept with it: the app reads it back to take it down once that run is read.
            .addExtras(Bundle().apply {
                putString(EXTRA_OPEN_INBOX, key)
                putString(EXTRA_INBOX_GATEWAY, gatewayUrl)
            })
            .build()
        synchronized(inboxNotices) { post(InboxNotices.tag(bot, job), INBOX_ID, notification) }
    }

    /**
     * Held while an Inbox notification is posted or read back to be taken down: else a job's next run, posted under
     * the same tag between the read and the cancel, would be taken down with its last.
     */
    private val inboxNotices = Any()

    /**
     * What tells one run's Mark read apart from another's: intents that differ only in their extras are one
     * PendingIntent to Android, so two runs whose request codes collide would share the newer run's key.
     */
    private fun inboxUri(gatewayUrl: String, key: String): Uri = ("herald-inbox:" + Uri.encode("$gatewayUrl/$key")).toUri()

    /** Takes down the Inbox notifications that show one of [keys], [gatewayUrl]'s runs just read. */
    override fun runsRead(gatewayUrl: String, keys: Collection<String>) {
        if (keys.isEmpty()) return
        synchronized(inboxNotices) { cancelShowing(gatewayUrl, keys) }
    }

    private fun cancelShowing(gatewayUrl: String, keys: Collection<String>) {
        val shown = runCatching { manager.activeNotifications }.getOrDefault(emptyList())
            .filter { it.id == INBOX_ID && it.tag != null }
            .mapNotNull { posted ->
                val extras = posted.notification.extras
                val key = extras.getString(EXTRA_OPEN_INBOX) ?: return@mapNotNull null
                InboxNotice(posted.tag, extras.getString(EXTRA_INBOX_GATEWAY), key)
            }
        InboxNotices.toCancel(shown, gatewayUrl, keys).forEach { manager.cancel(it, INBOX_ID) }
    }

    private fun openInbox(key: String): PendingIntent {
        val intent = appIntent()
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN_INBOX, key)
        return PendingIntent.getActivity(context, "inbox:$key".hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** "Send a test" from the push setup: proof that a push got through ntfy and decrypted. */
    fun postPushTest() = post(
        null,
        PUSH_TEST_ID,
        base(CHANNEL_BOTS)
            .setContentTitle(str(R.string.notification_push_test_title))
            .setContentText(str(R.string.notification_push_test_text))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build(),
    )

    private fun openBot(bot: Bot, storedSessionId: String): PendingIntent {
        val intent = appIntent()
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN_BOT, bot.name)
            .putExtra(EXTRA_OPEN_SESSION, storedSessionId)
            .putExtra(EXTRA_OPEN_TITLE, bot.label)
        return PendingIntent.getActivity(context, "bot:${bot.name}".hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** Replaces an answered-from-the-shade notification when the answer couldn't be delivered. */
    fun postFailure(tag: String?, id: Int, message: String) = post(
        tag,
        id,
        base(CHANNEL_REQUESTS).setContentTitle(str(R.string.notification_send_failed)).setContentText(message).build(),
    )

    /** [postFailure] with one of the app's own lines. */
    fun postFailure(tag: String?, id: Int, message: Int) = postFailure(tag, id, str(message))

    /** Everything except the ongoing notification, once the user is looking at the app. */
    fun cancelAttention() {
        unreadBotMessages.clear()
        unreadRoomLines.clear()
        manager.activeNotifications.filter { it.id != WORKING_ID && it.id != VOICE_ID && it.id != READ_ALOUD_ID }.forEach { manager.cancel(it.tag, it.id) }
    }

    private fun publicSummary(title: String, summary: String): Notification = NotificationCompat.Builder(context, CHANNEL_CONNECTION)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(ContextCompat.getColor(context, R.color.notification_accent))
        .setContentTitle(title)
        .setContentText(summary)
        .build()

    /** Tapping it opens Herald on [storedSessionId]'s chat, when the notification is about one. */
    private fun base(channel: String, storedSessionId: String? = null, title: String? = null) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notification)
        .setColor(ContextCompat.getColor(context, R.color.notification_accent))
        .setContentIntent(openApp(storedSessionId, title))
        .setAutoCancel(true)

    @SuppressLint("MissingPermission") // canPost checks it.
    private fun post(tag: String?, id: Int, notification: Notification): Boolean {
        if (canPost) manager.notify(tag, id, notification)
        return canPost
    }

    private fun openApp(storedSessionId: String?, title: String?): PendingIntent {
        val intent = appIntent()
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        if (storedSessionId != null) {
            intent.putExtra(EXTRA_OPEN_SESSION, storedSessionId).putExtra(EXTRA_OPEN_TITLE, title)
            // Delivered to the running activity (onNewIntent) rather than just bringing its task forward.
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        // One per chat: a shared request code would let the latest chat's extras overwrite the others'.
        val requestCode = storedSessionId?.hashCode() ?: 0
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun action(name: String, key: String, mutable: Boolean = false, data: Uri? = null, extras: Intent.() -> Unit = {}): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).setAction(name).setData(data).apply(extras)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (mutable) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, (name + key).hashCode(), intent, flags)
    }

    companion object {
        const val WORKING_ID = 1
        const val REPLY_ID = 2
        const val REQUEST_ID = 3
        const val BOT_ID = 4
        const val PUSH_TEST_ID = 5
        const val ROOM_ID = 6
        const val VOICE_ID = 7
        const val INBOX_ID = 8

        /** On the launch intent of an Inbox notification: the run's key ([dev.hermeskotlin.core.inbox.InboxRun.key]). */
        const val EXTRA_OPEN_INBOX = "open_inbox"

        /** With [EXTRA_OPEN_INBOX] on an Inbox notification's Mark read, and in its extras: the gateway the run is of. */
        const val EXTRA_INBOX_GATEWAY = "inbox_gateway"
        const val CALL_ID = 9
        const val READ_ALOUD_ID = 10
        const val SIGN_IN_ID = 11

        /** On an Answer's launch intent: the request whose call was answered. */
        const val EXTRA_ANSWERED_CALL = "answered_call"

        /** How long a call rings before it becomes the usual notification. */
        const val RING_MS = 45_000L

        /** On the launch intent of a room's notification: the hosted room's id (its name in [EXTRA_OPEN_TITLE]). */
        const val EXTRA_OPEN_ROOM = "open_room"

        /** On the launch intent of a notification about a chat: that chat's stored session id, and its title. */
        const val EXTRA_OPEN_SESSION = "open_session_id"
        const val EXTRA_OPEN_TITLE = "open_session_title"

        /** On the launch intent of a bot's notification or shortcut: the bot's profile. */
        const val EXTRA_OPEN_BOT = "open_bot"

        private const val CHANNEL_WORKING_OLD = "working"
        private const val LIVE_UPDATE_ID = 73
        private const val CHANNEL_LIVE_UPDATE = "live_update"
        private const val CHANNEL_CONNECTION = "connection"
        private const val CHANNEL_REQUESTS = "requests"
        private const val CHANNEL_REPLIES = "replies"
        private const val CHANNEL_BOTS = "bots"
        private const val CHANNEL_VOICE = "voice"
        private const val CHANNEL_INBOX = "inbox"
        private const val CHANNEL_INBOX_FAILED = "inbox_failed"
        private const val CHANNEL_EXCEPTIONS = "exceptions_v1"
        private const val CHANNEL_CALLS = "calls"
        private const val MAX_PREVIEW = 2_000
        private const val MAX_STACKED = 6
        private const val DEDUPE_PREFIX = 200
        private const val DEDUPE_WINDOW_MS = 10 * 60_000L
    }
}

private val ApprovalChoice.label: Int
    get() = when (this) {
        ApprovalChoice.Once -> R.string.notification_allow_once
        ApprovalChoice.Session -> R.string.notification_allow_session
        ApprovalChoice.Always -> R.string.notification_allow_always
        ApprovalChoice.Deny -> R.string.notification_deny
    }

/** A Markdown picture, `![caption](url)`. */
private val MARKDOWN_IMAGE = Regex("!\\[[^]]*]\\([^)]+\\)")

/** Markdown reads badly in the shade; keep the words, drop the markup. */
internal fun String.toPlainText(): String = this
    .replace(Regex("```[^\\n]*\\n?"), "")
    .replace(Regex("(?m)^#{1,6}\\s+"), "")
    .replace(Regex("(\\*\\*|__)(.+?)\\1"), "$2")
    .replace(Regex("`([^`]+)`"), "$1")
    .replace(Regex("!?\\[([^]]*)]\\([^)]*\\)"), "$1")
    .replace(Regex("\\n{3,}"), "\n\n")
    .trim()
