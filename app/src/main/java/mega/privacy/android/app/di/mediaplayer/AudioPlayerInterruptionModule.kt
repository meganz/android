package mega.privacy.android.app.di.mediaplayer

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.app.mediaplayer.gateway.AudioPlayerInterruptionFacade
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioPlayerInterruptionGateway

/**
 * Hilt module that binds [AudioPlayerInterruptionGateway] to [AudioPlayerInterruptionFacade].
 *
 * No scope annotation, and none is needed: the facade holds no state, and the state that matters
 * lives in the audio player service.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class AudioPlayerInterruptionModule {

    @Binds
    abstract fun bindAudioPlayerInterruptionGateway(
        impl: AudioPlayerInterruptionFacade,
    ): AudioPlayerInterruptionGateway
}
