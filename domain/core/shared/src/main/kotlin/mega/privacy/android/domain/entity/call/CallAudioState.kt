package mega.privacy.android.domain.entity.call

/**
 * The call audio that the current call state needs.
 *
 * @property session The call audio session, or null when no session is needed.
 * @property isRingbackNeeded True while an outgoing one-to-one call rings at the other side.
 * @property ringingChatIds The chat ids of the incoming calls that ring on this device.
 */
data class CallAudioState(
    val session: CallAudioSession?,
    val isRingbackNeeded: Boolean,
    val ringingChatIds: Set<Long>,
)
