package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import android.view.TextureView
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerStopUseCase
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioPlayerInterruptionGateway
import mega.privacy.android.feature.mediaplayer.data.gateway.VideoMediaControllerGateway
import mega.privacy.android.feature.mediaplayer.videoplayer.data.VideoPlayQueueBuilder
import mega.privacy.android.feature.mediaplayer.videoplayer.data.model.VideoPlayQueue
import mega.privacy.android.feature.mediaplayer.videoplayer.navigation.VideoPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerUiState
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import timber.log.Timber

/**
 * ViewModel of the revamped video player.
 *
 * Resolves what the player was asked to play. Playback, the queue, subtitles and the rest are
 * added one feature at a time against `.ref/video-player-feature-inventory.md`, with the frozen
 * legacy player (`VideoPlayerViewModelV2` in `:app`) as the specification.
 */
@HiltViewModel(assistedFactory = VideoPlayerViewModel.Factory::class)
internal class VideoPlayerViewModel @AssistedInject constructor(
    @Assisted private val launchId: String,
    private val launchSourceHolder: VideoPlayerLaunchSourceHolder,
    private val gateway: VideoMediaControllerGateway,
    private val audioPlayerInterruption: AudioPlayerInterruptionGateway,
    private val playQueueBuilder: VideoPlayQueueBuilder,
    private val httpServerStopUseCase: HttpServerStopUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(launchId: String): VideoPlayerViewModel
    }

    private var hasStartedPlayback = false
    private var hasSetPlaySources = false

    /** Whether playback was running when the screen went away, and so should start again on return. */
    private var resumePlaybackOnReturn = false

    /**
     * Whether building the queue started the streaming server, which makes this player responsible
     * for stopping it — on top of the launch's own `needStopHttpServer`, which covers the server
     * whoever resolved the content URI started.
     */
    private var queueStartedStreamingServer = false

    /**
     * What the player was asked to play, read from the holder exactly once.
     *
     * Held whole rather than reduced to the handful of fields the UI shows today. The holder
     * hands a source out a single time and drops it, so whatever is not kept here is gone: the
     * rest of these fields — the content URI, the parent and node handles, the sort order, the
     * link and local-file paths — are what the queue is built from, and there is no second read
     * to recover them from.
     *
     * Lazy so the read happens on first use rather than at construction, which keeps it out of
     * the way of a ViewModel created before the route is ready to show anything.
     */
    private val launchSource: VideoPlayerLaunchSource? by lazy(LazyThreadSafetyMode.NONE) {
        launchSourceHolder.consume(launchId)
    }

    /**
     * Whether the launch describes something playable, decided once.
     *
     * Separate from [uiState] because playback has to consult the same decision before the state
     * flow has emitted anything: until then [uiState] still reads as [VideoPlayerUiState.Loading],
     * and gating on that would mean the player only ever starts because the screen happens to
     * render the surface after the first emission.
     */
    private val resolvedState: VideoPlayerUiState by lazy(LazyThreadSafetyMode.NONE) {
        launchSource.toUiState()
    }

    /**
     * Whether the control strip and its scrim are on screen. Starts visible, as the live player
     * does, so the first frame tells the user what the controls are before they hide.
     */
    private val controlsVisible = MutableStateFlow(true)

    /**
     * The pending hide. Held so a tap, a pause or a buffer can cancel it before it fires, and so
     * two taps in quick succession do not leave two hides racing.
     */
    private var autoHideJob: Job? = null

    /**
     * The launch is resolved once; everything after it tracks the player.
     *
     * Only a usable launch follows the player state — a rejected one is terminal, so collecting
     * the player would keep a flow alive for a screen that is already closing.
     */
    val uiState: StateFlow<VideoPlayerUiState> by lazy(LazyThreadSafetyMode.NONE) {
        val resolved = resolvedState
        val state = if (resolved is VideoPlayerUiState.Data) {
            combine(gateway.playerState, controlsVisible) { player, areControlsVisible ->
                val name = player.currentMediaName ?: resolved.currentPlayingItemName
                resolved.copy(
                    areControlsVisible = areControlsVisible,
                    // The title tag wins where the item has one, as in the live player. Resolved
                    // here rather than in the bar, so the screen renders what it is handed.
                    currentPlayingItemTitle = player.title ?: name,
                    // The queue moves the player onto siblings the launch knew nothing about, so
                    // what is playing comes from the player from here on. Until the first item
                    // loads it reports nothing, and the launch is still the better answer.
                    currentPlayingHandle = player.currentMediaHandle
                        ?: resolved.currentPlayingHandle,
                    currentPlayingItemName = name,
                    videoWidth = player.videoWidth,
                    videoHeight = player.videoHeight,
                    isLoading = player.isLoading,
                    playWhenReady = player.playWhenReady,
                    isPlaying = player.isPlaying,
                    currentPositionMs = player.currentPositionMs,
                    durationMs = player.durationMs,
                )
            }
        } else {
            flowOf(resolved)
        }
        state.asUiStateFlow(viewModelScope, VideoPlayerUiState.Loading)
    }

    init {
        // Two sounds at once is never what the user asked for, so the audio player steps aside for
        // as long as this screen exists. Here rather than when playback starts, to match the live
        // player, which pauses in onCreate and resumes in onDestroy.
        //
        // The timing is load-bearing, not incidental. The audio player marks a pause as externally
        // commanded only while it is still playing, and only such a pause is undone on the way
        // out. Video playback takes audio focus, which pauses the audio player too, so a command
        // sent after that point would arrive at an already-paused player, set no mark, and leave
        // the audio silent for good. Sending it here keeps it ahead of playback, which cannot
        // start before the queue is built.
        //
        // One video player at a time is assumed, because the pause is not counted. Two overlapping
        // instances would have the first one resume the audio player on its way out while the
        // second is still playing. Nothing opens a second one today.
        audioPlayerInterruption.pause()

        viewModelScope.launch {
            gateway.playerState
                .map { it.isPlaying }
                .distinctUntilChanged()
                .catch { Timber.e(it, "Failed to follow playback for the controls timer") }
                .collect { playing -> if (playing) scheduleAutoHide() else autoHideJob?.cancel() }
        }
    }

    /**
     * Shows the controls when they are hidden, hides them when they are not.
     *
     * The whole picture is the target, as in the live player, so there is nowhere on screen that
     * does nothing. Showing them starts the countdown only while the picture is moving; hiding by
     * hand cancels it, because a hide that has already happened has nothing left to do.
     *
     * A paused, a buffering and a finished player all keep their controls, which is what the live
     * player does. Buffering matters most here: the spinner lives inside the play/pause button
     * rather than in a view of its own, so hiding the strip mid-load would take the only sign of
     * progress with it.
     */
    fun onPlayerTap() {
        val state = uiState.value as? VideoPlayerUiState.Data ?: return
        val willBeVisible = controlsVisible.updateAndGet { !it }
        if (willBeVisible && state.isPlaying) {
            scheduleAutoHide()
        } else {
            autoHideJob?.cancel()
        }
    }

    /**
     * Gives the controls the full delay again after a press that leaves them on screen.
     *
     * The live player does this on every seek button, so that pressing one several times in a row
     * does not run out of time part way through. Only when they are already on screen and the
     * picture is moving: otherwise there is nothing to keep up, and scheduling here would hide
     * controls the user is holding open.
     */
    private fun restartAutoHideIfRunning() {
        val state = uiState.value as? VideoPlayerUiState.Data ?: return
        if (state.areControlsVisible && state.isPlaying) scheduleAutoHide()
    }

    /**
     * Restarts the countdown that hides the controls.
     *
     * Cancels first, so a tap during a countdown gives the user the full delay again rather than
     * whatever was left of the previous one.
     */
    private fun scheduleAutoHide() {
        autoHideJob?.cancel()
        autoHideJob = viewModelScope.launch {
            delay(CONTROLS_AUTO_HIDE_DELAY)
            controlsVisible.value = false
        }
    }

    /**
     * Decides whether the launch describes something playable, and says why when it does not.
     *
     * The conditions are the ones the previous implementation applied before it built playback
     * sources. The response differs: it logged and left the player sitting on an empty screen,
     * whereas an unusable launch now closes the player, which is what the user would expect and
     * what a missing source already did.
     *
     * `rebuildPlaylist` is deliberately not among them. It says whether the caller wants the
     * queue rebuilt, not whether the launch is usable, and belongs with the queue building it
     * governs.
     */
    private fun VideoPlayerLaunchSource?.toUiState(): VideoPlayerUiState {
        val source = this ?: return reject("no launch source reached the route")
        return when {
            source.sourceType == VideoPlayerLaunchSourceType.Invalid ->
                reject("the launch source is invalid")

            source.contentUri == null -> reject("the content URI is missing")

            source.handle == INVALID_HANDLE -> reject("the node handle is invalid")

            source.fileName == null -> reject("the file name is missing")

            else -> VideoPlayerUiState.Data(
                currentPlayingHandle = source.handle,
                currentPlayingItemName = source.fileName,
                launchSourceType = source.sourceType,
                videoWidth = 0,
                videoHeight = 0,
                isLoading = true,
                playWhenReady = false,
                currentPositionMs = 0L,
                durationMs = 0L,
                isPlaying = false,
                currentPlayingItemTitle = source.fileName,
                areControlsVisible = true,
            )
        }
    }

    /**
     * Warning rather than debug: the player closes on the spot, so this line is the only record
     * of why, and something upstream built a launch it should not have.
     */
    private fun reject(reason: String): VideoPlayerUiState {
        Timber.w("Video player launch rejected: $reason")
        return VideoPlayerUiState.InvalidLaunchSource
    }

    /**
     * Renders into [textureView], and starts playback the first time one exists.
     *
     * Playback starts from here rather than from construction because there is nothing to watch
     * until the picture has somewhere to go, and because the launch source is read on first use.
     * A surface arriving again — a configuration change recreates it — re-attaches to the player
     * that is already running instead of building the queue a second time.
     */
    fun onSurfaceReady(textureView: TextureView) {
        gateway.attachSurface(textureView)
        if (hasStartedPlayback) return

        // Gated on the resolved decision rather than on the launch source, so that whether a
        // launch is playable is decided in exactly one place. Re-deriving it here would start
        // playback for a launch already rejected — an invalid handle, say, still carries a
        // content URI.
        if (resolvedState !is VideoPlayerUiState.Data) return
        val source = launchSource ?: return

        hasStartedPlayback = true
        viewModelScope.launch {
            playQueueBuilder(source)
                .catch {
                    Timber.e(it, "Failed to build the video play queue")
                    // Released again so a surface arriving later can try once more. Nothing else
                    // retries, and leaving it latched strands the screen on black for good.
                    hasStartedPlayback = false
                }
                .collect(::applyQueue)
        }
    }

    /**
     * Hands a queue to the player, and starts playback on the first one to arrive.
     *
     * Called twice for one launch — the tapped video, then the queue around it — so play is only
     * requested the first time. Asking again on the second would override a pause the user made in
     * between, while the siblings were still being gathered.
     */
    private fun applyQueue(queue: VideoPlayQueue) {
        // Recorded before anything else can fail: the server is already running by this point, and
        // losing the fact that this player started it leaves it up for the rest of the process.
        if (queue.startedStreamingServer) queueStartedStreamingServer = true

        // Latched only once the player has taken a queue, so a failure on the first one leaves
        // the next emission still counting as the first and still asking for playback.
        val isFirst = !hasSetPlaySources
        runCatching {
            gateway.setPlaySources(queue.mediaItems, queue.currentIndex)
            if (isFirst) gateway.play()
        }
            .onSuccess { hasSetPlaySources = true }
            .onFailure { Timber.e(it, "Failed to hand the play queue to the player") }
    }

    /** Stops rendering into the surface that is going away; playback itself continues. */
    fun onSurfaceReleased() {
        gateway.clearSurface()
    }

    /**
     * Toggles playback.
     *
     * The direction comes from the state the button was drawn from, so a tap does what the icon
     * said it would. Nothing to toggle before the launch resolves: the button is not on screen
     * then, and the player holds no item.
     */
    fun onPlayPauseClick() {
        val state = uiState.value as? VideoPlayerUiState.Data ?: return
        if (state.playWhenReady) gateway.pause() else gateway.play()
    }

    /**
     * Moves playback to [positionMs], which the scrub bar reports once the drag ends.
     *
     * Clamped to the duration the player reported, because the bar reports a position taken from
     * where the finger was and the live player clamps the same way. A duration of `0` means the
     * player does not know the length yet, and there is nothing to seek within.
     */
    fun onSeekTo(positionMs: Long) {
        val state = uiState.value as? VideoPlayerUiState.Data ?: return
        if (state.durationMs <= 0L) return
        gateway.seekTo(positionMs.coerceIn(0L, state.durationMs))
        // The seek arrives when the finger lifts, so this gives the user the full delay to read
        // where they landed. It does not cover the drag itself, which reports nothing until it
        // ends and so can still run the countdown out under the finger.
        restartAutoHideIfRunning()
    }

    /**
     * Moves playback back and forward by the player's own increment.
     *
     * No arithmetic here, unlike the audio player, which adds to the position its state holds.
     * That position is sampled every half second, so the landing point drifts between presses;
     * the player knows where it actually is, and clamps at both ends itself.
     */
    fun onRewindClick() = withResolvedLaunch {
        gateway.seekBack()
        restartAutoHideIfRunning()
    }

    /** @see onRewindClick */
    fun onFastForwardClick() = withResolvedLaunch {
        gateway.seekForward()
        restartAutoHideIfRunning()
    }

    /**
     * Moves between queue entries. Until the queue is built there is nothing to move to, so
     * previous restarts the current video and next does nothing — the player decides both.
     */
    fun onPreviousClick() = withResolvedLaunch { gateway.skipToPrevious() }

    /** @see onPreviousClick */
    fun onNextClick() = withResolvedLaunch { gateway.skipToNext() }

    /**
     * Pauses what the user walked away from, and records that it was running.
     *
     * A video the user cannot see should not keep playing, and the player outlives this screen —
     * it belongs to a service, so nothing else stops it. Paused without user attribution so the
     * resume below stays distinguishable from the user having pressed pause before leaving.
     */
    fun onScreenBackgrounded() {
        val state = uiState.value as? VideoPlayerUiState.Data ?: return
        // Only playback that was actually running is resumed, so a video the user paused before
        // leaving stays paused on return. Nothing to suppress or restore in that case either.
        resumePlaybackOnReturn = state.playWhenReady
        if (state.playWhenReady) gateway.pauseWithoutUserIntent()
    }

    /**
     * Resumes what [onScreenBackgrounded] paused, and only that.
     *
     * The flag is cleared whether or not anything resumes, so a later return that followed a pause
     * the user made cannot replay a decision taken on the way out.
     */
    fun onScreenForegrounded() {
        if (!resumePlaybackOnReturn) return
        resumePlaybackOnReturn = false
        gateway.play()
    }

    /**
     * Runs [action] only once the launch has resolved to something playable. A rejected launch
     * holds no item, and the controls are not on screen before then, so a press that arrives
     * either way is one the player cannot answer.
     */
    private inline fun withResolvedLaunch(action: () -> Unit) {
        if (uiState.value !is VideoPlayerUiState.Data) return
        action()
    }

    /**
     * The gateway is bound without a scope, so this ViewModel owns one player of its own and is
     * the only thing that can release it.
     *
     * The streaming server goes down here too when this player owns it. Two things can have
     * started it: whoever resolved the content URI, which the launch reports with
     * `needStopHttpServer`, and building the queue, which needs the server to resolve the
     * siblings' streams. Either way nothing else is left to stop it once the player closes.
     */
    override fun onCleared() {
        // Guarded separately so that a failure to release the player cannot also leave the
        // streaming server running for the rest of the process.
        runCatching { gateway.release() }
            .onFailure { Timber.e(it, "Failed to release the video player") }
        runCatching { audioPlayerInterruption.resume() }
            .onFailure { Timber.e(it, "Failed to resume the audio player") }
        stopStreamingServerIfOwned()
        super.onCleared()
    }

    /**
     * Runs on the application scope rather than [viewModelScope], which is already cancelled by
     * the time [onCleared] is called, so the suspending stop would never run.
     */
    private fun stopStreamingServerIfOwned() {
        if (launchSource?.needStopHttpServer != true && !queueStartedStreamingServer) return
        applicationScope.launch {
            runCatching { httpServerStopUseCase() }
                .onFailure { Timber.e(it, "Failed to stop the streaming server") }
        }
    }

    internal companion object {
        /**
         * How long the controls stay on screen before they hide themselves, matching the live
         * player (`AUDIO_PLAYER_TOOLBAR_INIT_HIDE_DELAY_MS`, which it uses for both players).
         *
         * Visible to the module so the tests advance virtual time by this value rather than by
         * a copy of it that stays behind when it changes.
         */
        @VisibleForTesting
        val CONTROLS_AUTO_HIDE_DELAY = 3.seconds
    }
}
