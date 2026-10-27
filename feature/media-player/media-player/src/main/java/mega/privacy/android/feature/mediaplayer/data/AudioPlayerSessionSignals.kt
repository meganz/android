package mega.privacy.android.feature.mediaplayer.data

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Session-wide signals published for screens that outlive a session.
 *
 * `AudioPlayerService` writes the session signals and the mini player reads them: the bar is
 * composed for as long as its host activity lives, so it sees sessions start and end beneath it
 * and cannot learn either from a MediaController of its own.
 *
 * [isMiniPlayerVisibleIn] runs the other way: each mini player bar records whether it is on
 * screen, for callers that need to know whether the screen a launch came from can show a change
 * they are about to make.
 */
@Singleton
class AudioPlayerSessionSignals @Inject constructor() {

    private val _isDismissed = MutableStateFlow(false)

    private val _visibleMiniPlayerBars = MutableStateFlow<Map<String, Set<String>>>(emptyMap())

    private val _sessionStarts = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * True once the notification has been swiped away, until playback resumes or moves on.
     *
     * The mini player needs it to decide what to draw while the player buffers: a dismissed
     * notification leaves playback parked, so the spinner would never resolve and the play button
     * is shown instead.
     */
    val isDismissed: StateFlow<Boolean> = _isDismissed.asStateFlow()

    /**
     * Emits every time playback becomes active.
     *
     * A MediaController does not survive the session it connected to, so a reader that outlived
     * the previous session reconnects on an emission. Buffering one keeps a signal that arrives
     * before the reader is collecting, and dropping the older of two says the same thing.
     *
     * Emit this only once the playback service is marked as running. A reader reconnects on the
     * signal, and connecting is refused while no service runs, so an earlier emission is dropped
     * and the reader stays disconnected until the next session.
     */
    val sessionStarts: SharedFlow<Unit> = _sessionStarts.asSharedFlow()

    /**
     * Whether the host identified by [hostKey] currently shows a mini player bar.
     *
     * A launch can be handed to the running session instead of the full-screen player, but only
     * when a bar is there to show it happened. Asked per host because several are alive at
     * once, in different activities: one shared answer would describe whichever wrote last
     * rather than the screen the launch came from.
     */
    fun isMiniPlayerVisibleIn(hostKey: String): Boolean =
        _visibleMiniPlayerBars.value[hostKey].isNullOrEmpty().not()

    /**
     * Records that the notification has been swiped away, or that it is showing again.
     */
    fun setDismissed(dismissed: Boolean) {
        _isDismissed.value = dismissed
    }

    /**
     * Records whether the bar [instanceId] of the host identified by [hostKey] is on screen.
     *
     * Per bar rather than per screen: a screen can place more than one host, and each records
     * and withdraws only its own id.
     */
    fun setMiniPlayerVisible(hostKey: String, instanceId: String, visible: Boolean) {
        _visibleMiniPlayerBars.update { bars ->
            val instances = bars[hostKey].orEmpty()
            val updated = if (visible) instances + instanceId else instances - instanceId
            if (updated.isEmpty()) bars - hostKey else bars + (hostKey to updated)
        }
    }

    /**
     * Records that playback became active, so readers can reconnect to the session.
     */
    fun onSessionStarted() {
        _sessionStarts.tryEmit(Unit)
    }
}
