package mega.privacy.android.data.di

import android.content.Context
import android.media.AudioManager
import android.os.Build
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.facade.call.CallAudioModeFacade
import mega.privacy.android.data.facade.call.CommunicationDeviceFacade
import mega.privacy.android.data.facade.call.LegacyCallAudioDeviceFacade
import mega.privacy.android.data.gateway.call.CallAudioDeviceGateway
import mega.privacy.android.data.gateway.call.CallAudioModeGateway
import mega.privacy.android.data.repository.call.CallAudioRouteRepositoryImpl
import mega.privacy.android.domain.repository.CallAudioRouteRepository
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Provides the call audio routing implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class CallAudioModule {

    @Binds
    @Singleton
    abstract fun bindCallAudioRouteRepository(
        implementation: CallAudioRouteRepositoryImpl,
    ): CallAudioRouteRepository

    @Binds
    @Singleton
    abstract fun bindCallAudioModeGateway(implementation: CallAudioModeFacade): CallAudioModeGateway

    companion object {

        @Provides
        fun provideAudioManager(@ApplicationContext context: Context): AudioManager =
            context.getSystemService(AudioManager::class.java)

        /**
         * Provides the [CallAudioDeviceGateway] for the API level of the device. This is the only
         * place that selects between the API 31 communication device API and the older API.
         */
        @Provides
        @Singleton
        fun provideCallAudioDeviceGateway(
            communicationDeviceFacade: Provider<CommunicationDeviceFacade>,
            legacyCallAudioDeviceFacade: Provider<LegacyCallAudioDeviceFacade>,
        ): CallAudioDeviceGateway = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            communicationDeviceFacade.get()
        } else {
            legacyCallAudioDeviceFacade.get()
        }
    }
}
