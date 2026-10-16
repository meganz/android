package mega.privacy.android.app.mediaplayer.service

import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import timber.log.Timber
import kotlin.time.Duration.Companion.seconds

/**
 * Hosts the revamped video player's [ExoPlayer], so the player's lifetime stops being the
 * ViewModel's and background playback can be added later without moving it again.
 *
 * **Bind-only, and silent.** Nothing sends this service a start Intent: callers reach it through a
 * `MediaController` built from its `SessionToken`. Notifications are suppressed by
 * [onUpdateNotification] alone, which is Media3's only route to its notification manager. The audio
 * player is a started foreground service and needs its placeholder-notification machinery for the
 * `startForegroundService` contract; none of that belongs here.
 *
 * The manifest entry still declares the `MediaSessionService` intent filter even though nothing
 * dispatches that action to it: `SessionToken` resolves a `ComponentName` by querying the manifest
 * for that action, and without it the token cannot be constructed at all.
 *
 * Playback therefore behaves exactly as it did when the ViewModel owned the player: Media3 destroys
 * a bound service once no controller is attached and its sessions are released, so leaving the
 * player stops playback. No notification, no foreground, no background playback — yet.
 */
@OptIn(UnstableApi::class)
class VideoPlayerService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        // Media3 defaults to five seconds back against fifteen forward. The live player sets the
        // back increment so the two buttons move the same distance, and the icons say fifteen.
        val exoPlayer = ExoPlayer.Builder(this)
            .setSeekBackIncrementMs(SEEK_INCREMENT.inWholeMilliseconds)
            .setSeekForwardIncrementMs(SEEK_INCREMENT.inWholeMilliseconds)
            // Asking ExoPlayer to handle audio focus is what makes a call, another app or the
            // audio player stop this one, and the other way round. The audio player service is
            // built the same way. Becoming-noisy pauses when the headphones are pulled out.
            .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setId(SESSION_ID)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult =
                    if (controller.packageName == packageName) {
                        super.onConnect(session, controller)
                    } else {
                        MediaSession.ConnectionResult.reject()
                    }
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    /**
     * Deliberately does not call `super`, which is the only route to Media3's notification manager
     * and to the `startForegroundService` it uses to promote this service. Overriding it here is
     * what keeps the player silent.
     */
    override fun onUpdateNotification(session: MediaSession, startInForeground: Boolean) = Unit

    override fun onDestroy() {
        // Released separately so a failure to release one cannot leave the other held.
        runCatching { mediaSession?.release() }
            .onFailure { Timber.e(it, "Failed to release the video player's MediaSession") }
        mediaSession = null
        runCatching { player?.release() }
            .onFailure { Timber.e(it, "Failed to release the video player") }
        player = null
        super.onDestroy()
    }

    private companion object {
        /**
         * Distinguishes this session from the audio player's.
         *
         * Media3 requires session IDs to be unique within a process and defaults them to the
         * empty string, so two services that both take the default cannot coexist: the second
         * one throws in its constructor. `AudioPlayerService` is already created before this
         * one whenever the Compose mini player is on screen, because its `MediaController`
         * binds with `BIND_AUTO_CREATE` even with nothing playing.
         */
        private const val SESSION_ID = "video_player"

        /**
         * What the live player's rewind and fast-forward buttons move by.
         *
         * The buttons say so too: `VideoPlayerTransportControls` draws `FifteenBackward` and
         * `FifteenForward` and labels them "15 seconds". Change this and those have to follow.
         */
        private val SEEK_INCREMENT = 15.seconds
    }
}
