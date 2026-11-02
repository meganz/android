package mega.privacy.android.app.mediaplayer.miniplayer

import androidx.media3.common.Player

/**
 * What the mini player draws in the slot left of the track name. The loading indicator and the
 * play/pause button share that slot, so at most one of them is ever shown.
 */
internal enum class MiniPlayerControl {
    /** The loading indicator. */
    Loading,

    /** The play/pause button. */
    PlayPause,

    /** Neither, leaving the slot empty. */
    None,
}

/**
 * Returns what the mini player must draw for a playback state.
 *
 * A retry leaves the player in [Player.STATE_IDLE] between attempts, which on its own is
 * indistinguishable from a player that has stopped. The retry therefore has to be read beside
 * the playback state, or the slot is left empty for the whole retry period.
 *
 * A dismissed notification parks playback, so the indicator would never resolve and the
 * play/pause button is shown instead.
 *
 * @param playbackState the [Player] state the controller reports.
 * @param isRetrying whether the service is retrying a track that failed to play.
 * @param isNotificationDismissed whether the playback notification has been swiped away.
 */
internal fun miniPlayerControlFor(
    playbackState: Int,
    isRetrying: Boolean,
    isNotificationDismissed: Boolean,
): MiniPlayerControl = when {
    (playbackState == Player.STATE_BUFFERING || isRetrying) && !isNotificationDismissed ->
        MiniPlayerControl.Loading

    playbackState > Player.STATE_BUFFERING || isNotificationDismissed ->
        MiniPlayerControl.PlayPause

    else -> MiniPlayerControl.None
}
