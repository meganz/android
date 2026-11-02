package mega.privacy.android.data.di

import android.media.AudioAttributes
import android.media.MediaPlayer
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import mega.privacy.android.data.facade.chat.VoiceClipPlayerFacade
import mega.privacy.android.data.gateway.chat.VoiceClipPlayerGateway
import mega.privacy.android.data.repository.chat.VoiceClipPlayerRepositoryImpl
import mega.privacy.android.domain.repository.VoiceClipPlayerRepository

/**
 * Provides the voice clip player implementation.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class VoiceClipPlayerModule {

    @Binds
    abstract fun bindVoiceClipPlayerRepository(
        implementation: VoiceClipPlayerRepositoryImpl,
    ): VoiceClipPlayerRepository

    companion object {

        /**
         * Provides the [VoiceClipPlayerGateway]. [MediaPlayer] is not bound, because each
         * playback must create its own player.
         */
        @Provides
        fun provideVoiceClipPlayerGateway(): VoiceClipPlayerGateway =
            VoiceClipPlayerFacade(
                createMediaPlayer = { MediaPlayer() },
                createAudioAttributes = { usage ->
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                },
            )
    }
}
