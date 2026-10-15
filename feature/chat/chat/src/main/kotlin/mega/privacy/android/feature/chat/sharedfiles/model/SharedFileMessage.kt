package mega.privacy.android.feature.chat.sharedfiles.model

import androidx.compose.runtime.Stable
import mega.privacy.android.domain.entity.node.chat.ChatFile

/**
 * An attachment message of the chat and the file it carries.
 *
 * @property messageId Id of the message.
 * @property sender Who sent the message.
 * @property timestamp When the message was sent, in seconds.
 * @property isDeletable Whether the message can still be deleted by its sender.
 * @property file The file attached to the message.
 */
@Stable
data class SharedFileMessage(
    val messageId: Long,
    val sender: SharedFileSender,
    val timestamp: Long,
    val isDeletable: Boolean,
    val file: ChatFile,
) {

    /**
     * Whether the current user sent the message.
     */
    val isMine: Boolean
        get() = sender is SharedFileSender.Me
}

/**
 * Who sent a [SharedFileMessage].
 */
@Stable
sealed interface SharedFileSender {

    /**
     * The current user.
     */
    data object Me : SharedFileSender

    /**
     * Another participant of the chat.
     *
     * @property name Full name of the participant, or null when it is not known.
     */
    data class Participant(val name: String?) : SharedFileSender
}
