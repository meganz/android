package mega.privacy.android.feature.chat.sharedfiles.mapper

import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import mega.privacy.android.feature.chat.runCatchingCancellable
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileMessage
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileSender
import timber.log.Timber
import javax.inject.Inject

/**
 * Maps an attachment message of the node history to a [SharedFileMessage].
 */
class SharedFileMessageMapper @Inject constructor(
    private val getParticipantFullNameUseCase: GetParticipantFullNameUseCase,
) {

    /**
     * Invoke.
     *
     * @param message Attachment message of the node history.
     * @param chatRoom Chat the message belongs to.
     */
    suspend operator fun invoke(
        message: NodeAttachmentMessage,
        chatRoom: ChatRoom,
    ): SharedFileMessage = SharedFileMessage(
        messageId = message.msgId,
        sender = sender(message, chatRoom),
        timestamp = message.time,
        isDeletable = message.isDeletable,
        file = message.fileNode,
    )

    private suspend fun sender(
        message: NodeAttachmentMessage,
        chatRoom: ChatRoom,
    ): SharedFileSender = when {
        message.isMine -> SharedFileSender.Me
        chatRoom.isGroup -> SharedFileSender.Participant(
            runCatchingCancellable { getParticipantFullNameUseCase(message.userHandle) }
                .onFailure { Timber.e(it, "Failed to get the participant name") }
                .getOrNull()
        )

        else -> SharedFileSender.Participant(chatRoom.title)
    }
}
