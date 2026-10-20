package mega.privacy.android.feature.chat.room.info.model

/**
 * Call that the user started or answered, which the screen opens in the meeting screen.
 *
 * @property chatId Id of the chat room of the call.
 * @property callId Id of the call.
 * @property hasLocalVideo True when the call starts with the camera on.
 * @property isOutgoing True when the user started the call.
 * @property isAnswer True when the user answered the call.
 * @property isGuest True when the user has an ephemeral account.
 */
data class CallToOpen(
    val chatId: Long,
    val callId: Long,
    val hasLocalVideo: Boolean,
    val isOutgoing: Boolean,
    val isAnswer: Boolean,
    val isGuest: Boolean,
)
