package mega.privacy.android.feature.mediaplayer.presentation.miniplayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.usecase.call.IsParticipatingInChatCallUseCase
import mega.privacy.android.feature.mediaplayer.data.AudioPlaybackRetryState
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerError
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerErrorEventQueue
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioMediaControllerGateway
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerSessionSignals
import mega.privacy.android.feature.mediaplayer.data.model.AudioControllerState
import mega.privacy.mobile.analytics.event.AudioMiniPlayerPausePressedEvent
import mega.privacy.mobile.analytics.event.AudioMiniPlayerPlayPressedEvent
import mega.privacy.mobile.analytics.event.AudioMiniPlayerSwipeToNextEvent
import mega.privacy.mobile.analytics.event.AudioMiniPlayerSwipeToPreviousEvent
import mega.privacy.mobile.analytics.event.AudioPlayerPlaybackErrorShownEvent
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel behind the Compose mini player.
 *
 * The gateway opens a `MediaController` only while a playback session runs, so constructing this
 * ViewModel before the first session does not connect to anything. A host only constructs it
 * while both audio player flags are on.
 */
@HiltViewModel
internal class AudioMiniPlayerViewModel @Inject constructor(
    private val gateway: AudioMediaControllerGateway,
    sessionSignals: AudioPlayerSessionSignals,
    audioPlaybackRetryState: AudioPlaybackRetryState,
    private val audioPlayerErrorEventQueue: AudioPlayerErrorEventQueue,
    private val isParticipatingInChatCallUseCase: IsParticipatingInChatCallUseCase,
) : ViewModel() {

    private var currentControllerState: AudioControllerState? = null

    init {
        // The bar outlives the sessions it shows, and a MediaController dies with its session,
        // so without this the bar never appears for a session it did not start itself.
        viewModelScope.launch {
            sessionSignals.sessionStarts
                .catch { Timber.e(it, "Failed to collect mini player session starts") }
                .collect {
                    runCatching { gateway.reconnectIfDisconnected() }
                        .onFailure { Timber.e(it, "Failed to reconnect the mini player") }
                }
        }
    }

    val uiState: StateFlow<AudioMiniPlayerUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            gateway.playerState.onEach { currentControllerState = it },
            sessionSignals.isDismissed,
            audioPlaybackRetryState.isRetrying,
        ) { state, isNotificationDismissed, isRetrying ->
            if (state.mediaItemCount == 0 || state.isSessionEnded) {
                AudioMiniPlayerUiState.Hidden
            } else {
                AudioMiniPlayerUiState.Data(
                    title = state.title.orEmpty(),
                    artist = state.artist,
                    isPlaying = state.isPlaying,
                    // Between retry attempts the player is idle rather than buffering, so
                    // the retry has to be counted here too or the button drops back to the
                    // play icon once per attempt.
                    //
                    // A dismissed notification parks playback, so the spinner would never
                    // resolve; the play button is shown instead.
                    isLoading = (state.isBuffering || isRetrying) && !isNotificationDismissed,
                    progress = progressOf(state.currentPositionMs, state.durationMs),
                )
            }
        }
            .catch {
                // catch completes the upstream flow, so without a fallback the bar would stay
                // frozen on its last state: visible, with a stale title, while nothing plays.
                Timber.e(it, "Failed to collect mini player state")
                emit(AudioMiniPlayerUiState.Hidden)
            }
            .asUiStateFlow(viewModelScope, AudioMiniPlayerUiState.Hidden)
    }

    private val _playbackError = MutableStateFlow<AudioPlayerError?>(null)

    /** Terminal playback error for the bar to announce, cleared by [onPlaybackErrorAcknowledged]. */
    val playbackError: StateFlow<AudioPlayerError?> = _playbackError.asStateFlow()

    private var resumedBars = 0
    private var playbackErrorJob: Job? = null

    /**
     * Starts claiming terminal playback errors while a bar is on screen.
     *
     * One ViewModel serves every bar of its activity, so a bar that is not resumed must not claim
     * one: a backgrounded activity would raise the dialog where nobody is looking.
     */
    fun onBarResumed() {
        resumedBars++
        if (playbackErrorJob?.isActive == true) return
        playbackErrorJob = viewModelScope.launch {
            audioPlayerErrorEventQueue.events
                .catch { Timber.e(it, "Failed to collect mini player playback errors") }
                .collect {
                    // The collected value is only a wake-up signal; consume() claims the event
                    // atomically so the player screen cannot also take it.
                    audioPlayerErrorEventQueue.consume()?.let { error ->
                        _playbackError.value = error
                        Analytics.tracker.trackEvent(AudioPlayerPlaybackErrorShownEvent)
                    }
                }
        }
    }

    /** Stops claiming once no bar of this activity is on screen. */
    fun onBarPaused() {
        resumedBars = (resumedBars - 1).coerceAtLeast(0)
        if (resumedBars > 0) return
        playbackErrorJob?.cancel()
        playbackErrorJob = null
    }

    /**
     * Marks the announced playback error as shown and ends the session, unless the queue goes on.
     *
     * A taken-down track is one item of a queue whose other items still play, so the queue moves
     * on to the next one. Every other error ends the session.
     */
    fun onPlaybackErrorAcknowledged() {
        // A second press before the dialog leaves the composition must not undo the first one.
        val error = _playbackError.getAndUpdate { null } ?: return
        val state = currentControllerState
        val hasOtherItem = state != null && state.mediaItemCount > 1 && state.hasNext
        if (error !is AudioPlayerError.NodeBlocked || !hasOtherItem) {
            gateway.endSession()
            return
        }
        gateway.skipToNext()
        // The service stopped the player to end the failed load, so playWhenReady must be set
        // again for the next item to be prepared.
        gateway.play()
    }

    /** Moves to the next track, for a swipe across the bar. */
    fun onSwipedToNext() {
        runUnlessInCall {
            Analytics.tracker.trackEvent(AudioMiniPlayerSwipeToNextEvent)
            gateway.skipToNext()
        }
    }

    /**
     * Moves to the previous track, for a swipe across the bar.
     *
     * A swipe goes straight there. The restart-first rule the previous button follows would make
     * the same gesture mean two different things depending on how far the track had played.
     */
    fun onSwipedToPrevious() {
        runUnlessInCall {
            Analytics.tracker.trackEvent(AudioMiniPlayerSwipeToPreviousEvent)
            gateway.skipToPreviousMediaItem()
        }
    }

    /** Toggles playback, mirroring the play/pause button of the full-screen player. */
    fun onPlayPauseClicked() {
        val state = uiState.value
        if (state is AudioMiniPlayerUiState.Data && state.isPlaying) {
            Analytics.tracker.trackEvent(AudioMiniPlayerPausePressedEvent)
            gateway.pause()
        } else {
            runUnlessInCall {
                Analytics.tracker.trackEvent(AudioMiniPlayerPlayPressedEvent)
                gateway.play()
            }
        }
    }

    /**
     * Runs [action] unless a call is ongoing. Pause is not routed through here, because
     * silencing the player is always allowed.
     */
    private fun runUnlessInCall(action: () -> Unit) {
        viewModelScope.launch {
            val inCall = runCatching { isParticipatingInChatCallUseCase() }
                .onFailure {
                    if (it !is CancellationException) {
                        Timber.e(it, "Failed to check ongoing call state")
                    }
                }
                .getOrDefault(false)
            // runCatching swallows cancellation, so without this a cleared ViewModel would act.
            ensureActive()
            if (!inCall) action()
        }
    }

    private fun progressOf(positionMs: Long, durationMs: Long): Float =
        if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
}
