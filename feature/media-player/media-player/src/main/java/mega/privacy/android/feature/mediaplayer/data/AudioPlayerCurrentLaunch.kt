package mega.privacy.android.feature.mediaplayer.data

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The launch the running playback session came from.
 *
 * Playback can be started without opening the player screen: tapping another audio file while a
 * mini player is on screen hands the launch straight to the service. The player screen reads the
 * source the track came from — and with it the actions offered for it — out of the launch intent,
 * so it needs this one whenever the user does open it.
 *
 * Held as state rather than delivered as an event: the ViewModel that would claim an event lives
 * no longer than its activity, and the activity alive when a launch is handed over is not the one
 * the user opens the screen from. State is still there for whoever asks next.
 */
@Singleton
class AudioPlayerCurrentLaunch @Inject constructor() {

    private val _intent = MutableStateFlow<Intent?>(null)

    /** The launch of the running session, or null when no session is running. */
    val intent: StateFlow<Intent?> = _intent.asStateFlow()

    /**
     * Records the launch playback has just started from, replacing the one before it.
     */
    fun record(intent: Intent) {
        _intent.value = intent
    }

    /**
     * Forgets the launch, because the session it described has ended.
     */
    fun clear() {
        _intent.value = null
    }
}
