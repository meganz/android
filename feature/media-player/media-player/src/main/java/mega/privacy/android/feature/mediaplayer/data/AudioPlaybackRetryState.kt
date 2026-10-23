package mega.privacy.android.feature.mediaplayer.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether the audio player service is retrying a track that failed to play.
 *
 * The player drops to [androidx.media3.common.Player.STATE_IDLE] between attempts, which on its
 * own is indistinguishable from a player that has stopped, so the screen cannot tell a retry from
 * the end of playback by watching the controller. Without that distinction the loading indicator
 * falls back to the play icon on every attempt, which invites a tap that does nothing.
 *
 * The retry runs in the audio player service, in the app module, which this module cannot
 * reference, and nothing on the Media3 controller path carries it. The service publishes it here
 * and the player screen reads it — the same handoff as [AudioPlayerErrorEventQueue].
 */
@Singleton
class AudioPlaybackRetryState @Inject constructor() {

    private val retrying = MutableStateFlow(false)

    /** `true` from the moment an attempt fails until playback is ready or gives up. */
    val isRetrying: StateFlow<Boolean> = retrying.asStateFlow()

    /**
     * Record whether a retry is in flight.
     *
     * @param value `true` when an attempt has failed and another is coming, `false` once
     * playback is ready, the retries are exhausted, or the retry is abandoned.
     */
    fun setRetrying(value: Boolean) {
        retrying.value = value
    }
}
