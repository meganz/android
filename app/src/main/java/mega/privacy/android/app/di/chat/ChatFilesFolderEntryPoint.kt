package mega.privacy.android.app.di.chat

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.domain.usecase.chat.GetCachedChatFilesFolderIdUseCase

/**
 * This interface is needed to inject GetCachedChatFilesFolderIdUseCase by Hilt in code that is
 * not injected, such as MegaNodeUtil
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ChatFilesFolderEntryPoint {
    val getCachedChatFilesFolderIdUseCase: GetCachedChatFilesFolderIdUseCase
}
