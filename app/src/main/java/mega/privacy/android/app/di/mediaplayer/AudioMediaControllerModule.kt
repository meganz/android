package mega.privacy.android.app.di.mediaplayer

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.app.mediaplayer.gateway.AudioMediaControllerFacade
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioMediaControllerGateway

/**
 * Hilt module that binds [AudioMediaControllerGateway] to [AudioMediaControllerFacade].
 *
 * The facade is a singleton, so every injection site shares one MediaController connection.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class AudioMediaControllerModule {

    @Binds
    abstract fun bindAudioMediaControllerGateway(
        impl: AudioMediaControllerFacade,
    ): AudioMediaControllerGateway
}
