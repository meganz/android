package mega.privacy.android.app.presentation.imagepreview.slideshow.video

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import mega.privacy.android.app.mediaplayer.facade.MediaDataSourceFactoryProvider
import javax.inject.Inject

/**
 * Builds the player the slideshow uses for its video slides.
 *
 * A plain foreground player: no media session, no notification, no service. It reads through
 * the shared disk cache, so a video that is watched again starts from disk.
 */
@OptIn(UnstableApi::class)
class SlideshowExoPlayerFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataSourceFactoryProvider: MediaDataSourceFactoryProvider,
) {

    fun create(): ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactoryProvider.create()))
        .setLoadControl(
            // A slide can be swiped past at any moment, so the default 50 s buffer would mostly
            // download media that is never shown.
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    MIN_BUFFER_MS,
                    MAX_BUFFER_MS,
                    BUFFER_FOR_PLAYBACK_MS,
                    BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
                )
                .build()
        )
        .setAudioAttributes(SLIDESHOW_AUDIO_ATTRIBUTES, /* handleAudioFocus = */ true)
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply {
            // Pause at the end of each video so that the player does not start the next video
            // automatically. The slideshow starts it after the page transition to its slide.
            pauseAtEndOfMediaItems = true
            preloadConfiguration = ExoPlayer.PreloadConfiguration(PRELOAD_DURATION_US)
        }
}

internal val SLIDESHOW_AUDIO_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

private const val MIN_BUFFER_MS = 5_000
private const val MAX_BUFFER_MS = 20_000
private const val BUFFER_FOR_PLAYBACK_MS = 2_500
private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 5_000
private const val PRELOAD_DURATION_US = 5_000_000L
