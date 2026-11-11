package mega.privacy.android.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.facade.call.CoreTelecomCallFacade
import mega.privacy.android.data.gateway.call.SystemCallGateway
import mega.privacy.android.data.repository.call.SystemCallRepositoryImpl
import mega.privacy.android.domain.repository.SystemCallRepository
import javax.inject.Singleton

/**
 * Provides the system call integration implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class SystemCallModule {

    @Binds
    @Singleton
    abstract fun bindSystemCallRepository(
        implementation: SystemCallRepositoryImpl,
    ): SystemCallRepository

    @Binds
    @Singleton
    abstract fun bindSystemCallGateway(implementation: CoreTelecomCallFacade): SystemCallGateway
}
