package mega.privacy.android.feature.chat.room.paging

import dagger.assisted.AssistedFactory

/**
 * Factory for [PagedChatMessageRemoteMediator]
 */
@AssistedFactory
interface PagedChatMessageRemoteMediatorFactory {
    /**
     * Create a remote mediator for one chat
     *
     * @param chatId ID of the chat to load
     * @return PagedChatMessageRemoteMediator for [chatId]
     */
    fun create(
        chatId: Long,
    ): PagedChatMessageRemoteMediator
}