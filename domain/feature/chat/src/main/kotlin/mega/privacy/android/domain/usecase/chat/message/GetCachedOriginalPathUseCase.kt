package mega.privacy.android.domain.usecase.chat.message

import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.domain.repository.chat.ChatMessageRepository
import javax.inject.Inject

/**
 * Gets the cached original path of the file of a [NodeAttachmentMessage], or null if the path
 * is not cached.
 */
class GetCachedOriginalPathUseCase @Inject constructor(
    private val chatMessageRepository: ChatMessageRepository,
) {

    /**
     * Invoke
     *
     * Only a message sent by the current user can have a cached original path. For a message from
     * another user, this returns null, because the node ID alone must not select a local file.
     *
     * @param message
     *
     * @return the cached original path of the file of this message or null if not cached
     */
    operator fun invoke(message: NodeAttachmentMessage): UriPath? =
        if (message.isMine) {
            chatMessageRepository.getCachedOriginalPathForNode(message.fileNode.id)
        } else {
            null
        }
}
