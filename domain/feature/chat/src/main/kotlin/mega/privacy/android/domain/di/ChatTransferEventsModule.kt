package mega.privacy.android.domain.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.domain.usecase.transfers.active.HandleChatTransferEventsUseCase
import mega.privacy.android.domain.usecase.transfers.active.IHandleTransferEventUseCase

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ChatTransferEventsModule {
    @Binds
    @IntoSet
    abstract fun bindHandleChatTransferEventsUseCase(useCase: HandleChatTransferEventsUseCase): @JvmSuppressWildcards IHandleTransferEventUseCase
}
