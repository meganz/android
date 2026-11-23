package mega.privacy.android.feature.mediaplayer.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import mega.privacy.android.feature.mediaplayer.navigation.ExternalAudioContentHandler
import mega.privacy.android.feature.mediaplayer.videoplayer.navigation.ExternalVideoContentHandler
import mega.privacy.android.navigation.contract.externalcontent.ExternalContentHandler

@Module
@InstallIn(SingletonComponent::class)
internal abstract class MediaPlayerModule {

    @Binds
    @IntoSet
    abstract fun bindExternalVideoContentHandler(
        impl: ExternalVideoContentHandler,
    ): ExternalContentHandler

    @Binds
    @IntoSet
    abstract fun bindExternalAudioContentHandler(
        impl: ExternalAudioContentHandler,
    ): ExternalContentHandler
}
