package mega.privacy.android.data.di

import android.os.Build
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.facade.call.AudioModeCellularCallStateFacade
import mega.privacy.android.data.facade.call.CoreTelecomCallFacade
import mega.privacy.android.data.facade.call.LegacyCellularCallStateFacade
import mega.privacy.android.data.gateway.call.CellularCallStateGateway
import mega.privacy.android.data.gateway.call.SystemCallGateway
import mega.privacy.android.data.repository.call.SystemCallRepositoryImpl
import mega.privacy.android.domain.repository.SystemCallRepository
import javax.inject.Provider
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

    companion object {

        /**
         * Provides the [CellularCallStateGateway] for the API level of the device. This function
         * is the only place that selects between the audio mode on API 31 and higher and the
         * older call state API.
         */
        @Provides
        @Singleton
        fun provideCellularCallStateGateway(
            audioModeCellularCallStateFacade: Provider<AudioModeCellularCallStateFacade>,
            legacyCellularCallStateFacade: Provider<LegacyCellularCallStateFacade>,
        ): CellularCallStateGateway = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioModeCellularCallStateFacade.get()
        } else {
            legacyCellularCallStateFacade.get()
        }
    }
}
