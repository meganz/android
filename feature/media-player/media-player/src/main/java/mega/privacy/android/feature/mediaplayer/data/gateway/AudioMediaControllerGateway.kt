package mega.privacy.android.feature.mediaplayer.data.gateway

import android.content.Intent
import kotlinx.coroutines.flow.Flow
import mega.privacy.android.feature.mediaplayer.data.model.AudioControllerState

/**
 * Gateway that abstracts all Media3 [androidx.media3.session.MediaController] and
 * [mega.privacy.android.app.mediaplayer.service.AudioPlayerService] interactions.
 *
 * Consumers (e.g. [mega.privacy.android.app.mediaplayer.AudioPlayerViewModel]) depend only on
 * this interface, allowing full unit-test coverage via mock implementations.
 */
interface AudioMediaControllerGateway {

    /**
     * Emits a new [AudioControllerState] snapshot on every meaningful player-state change,
     * including periodic position/duration updates. Replays the latest value to new collectors.
     */
    val playerState: Flow<AudioControllerState>

    /**
     * Starts [mega.privacy.android.app.mediaplayer.service.AudioPlayerService] as a foreground
     * service, forwarding [intent] extras and data URI.
     */
    fun startService(intent: Intent)

    /** Resumes or starts playback. */
    fun play()

    /** Pauses playback. */
    fun pause()

    /** Seeks to [positionMs] in the current media item. */
    fun seekTo(positionMs: Long)

    /** Skips to the next media item in the queue. No-op when there is none (see [mega.privacy.android.feature.mediaplayer.data.model.AudioControllerState.hasNext]). */
    fun skipToNext()

    /**
     * Skips to the previous media item when one exists and playback is still within the first
     * few seconds of the current item; otherwise restarts the current item from the beginning
     * (Media3 `seekToPrevious` semantics).
     */
    fun skipToPrevious()

    /**
     * Goes straight to the previous media item, whatever the position in the current one.
     *
     * A swipe names the track it wants, so it does not take the restart-first rule that
     * [skipToPrevious] applies to the button.
     */
    fun skipToPreviousMediaItem()

    /** Enables or disables shuffle mode. */
    fun setShuffleEnabled(enabled: Boolean)

    /**
     * Stops playback and keeps the session.
     *
     * The queue and the playback position survive, so a later play press resumes where this
     * left off. That is what an interruption needs — running out of transfer quota, for one,
     * where playback must stop but the user is expected to come back to it.
     *
     * Use [endSession] to finish playback for good; this call leaves the session running and
     * the mini player on screen.
     */
    fun stop()

    /**
     * Ends the playback session: playback stops, the queue goes, and the service and its
     * notification follow.
     *
     * This is what closing the player means. Every screen bound to the session, the mini
     * player included, goes away with it, which [stop] alone does not do.
     */
    fun endSession()

    /** Sets the playback speed. A value of `1.0` is normal speed. */
    fun setPlaybackSpeed(speed: Float)

    /** Seeks to the media item at player [index] (see [mega.privacy.android.feature.mediaplayer.data.model.AudioQueueItem.playerIndex]) and starts playback from its default position. No-op if [index] is out of range. */
    fun seekToMediaItem(index: Int)

    /** Moves the media item at [fromIndex] to [toIndex] in the queue. No-op if either index is out of range. */
    fun moveMediaItem(fromIndex: Int, toIndex: Int)

    /**
     * Opens a MediaController against the current session, unless one is already connected or
     * still being established.
     *
     * A controller does not survive the session it was connected to: ending playback disconnects
     * it for good. An owner that outlives a session, such as the mini player, calls this when a
     * new one starts, and the gateway decides whether a connection is actually needed.
     */
    fun reconnectIfDisconnected()
}
