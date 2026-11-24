package mega.privacy.android.domain.entity.call

/**
 * An outgoing call that waits for the first answer.
 *
 * @property chatId The chat id of the call.
 * @property callId The call id.
 * @property status The status of the call.
 * @property isOneToOne True for a one-to-one chat, false for a group chat or a meeting.
 */
data class UnansweredOutgoingCall(
    val chatId: Long,
    val callId: Long,
    val status: ChatCallStatus,
    val isOneToOne: Boolean,
)
