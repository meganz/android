package mega.privacy.android.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.facade.call.CallSoundPlayerFacade
import mega.privacy.android.data.gateway.call.CallSoundPlayerGateway
import mega.privacy.android.data.repository.call.CallSoundRepositoryImpl
import mega.privacy.android.domain.repository.CallSoundRepository
import javax.inject.Singleton

/**
 * Provides the call sound implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class CallSoundModule {

    @Binds
    @Singleton
    abstract fun bindCallSoundRepository(
        implementation: CallSoundRepositoryImpl,
    ): CallSoundRepository

    @Binds
    @Singleton
    abstract fun bindCallSoundPlayerGateway(
        implementation: CallSoundPlayerFacade,
    ): CallSoundPlayerGateway
}
