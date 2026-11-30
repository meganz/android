package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import android.view.TextureView
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.call.IsParticipatingInChatCallUseCase
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerStopUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.MonitorVideoShuffleEnabledUseCase
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioPlayerInterruptionGateway
import mega.privacy.android.feature.mediaplayer.data.gateway.VideoMediaControllerGateway
import mega.privacy.android.feature.mediaplayer.data.model.VideoQueueItem
import mega.privacy.android.feature.mediaplayer.videoplayer.navigation.VideoPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.mapper.VideoQueueTitleMapper
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.LARGEST_QUEUE_WITHOUT_PLAYLIST_ROW
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerOrientation
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerUiState
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoQueueTitle
import mega.privacy.mobile.analytics.event.VideoPlayerFullScreenPressedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerOpenedWithShuffleOnEvent
import mega.privacy.mobile.analytics.event.VideoPlayerOriginalPressedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerRotateToLandscapePressedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerRotateToPortraitPressedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerShuffleDisabledEvent
import mega.privacy.mobile.analytics.event.VideoPlayerShuffleEnabledEvent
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
    private val videoQueueTitleMapper: VideoQueueTitleMapper,
    private val audioPlayerInterruption: AudioPlayerInterruptionGateway,
    private val httpServerStopUseCase: HttpServerStopUseCase,
    private val isParticipatingInChatCallUseCase: IsParticipatingInChatCallUseCase,
    private val monitorVideoShuffleEnabledUseCase: MonitorVideoShuffleEnabledUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(launchId: String): VideoPlayerViewModel
    }

    /** Whether playback was running when the screen went away, and so should start again on return. */
    private var resumePlaybackOnReturn = false

    /** Whether opening the queue paused playback, and so closing it should start it again. */
    private var resumePlaybackOnQueueClose = false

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
        launchSourceHolder.peek(launchId)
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

    /** Whether the more options sheet is open. */
    private val moreOptionsShown = MutableStateFlow(false)

    /** Whether the picture is zoomed to fill the screen. Kept for the whole launch. */
    private val fullScreen = MutableStateFlow(false)

    private val zoomChipShown = MutableStateFlow(false)
    private var zoomChipJob: Job? = null

    /** The orientation the rotate button locked the screen to; null until the button is pressed. */
    private val requestedOrientation = MutableStateFlow<VideoPlayerOrientation?>(null)

    /** Whether the play queue covers the player. */
    private val queueShown = MutableStateFlow(false)

    private val queueTitle = MutableStateFlow<VideoQueueTitle?>(null)

    /** Node handles of the selected rows; null when the queue is not in select mode. */
    private val queueSelection = MutableStateFlow<Set<Long>?>(null)

    /** What the user searches the queue for; null when the search is closed. */
    private val queueSearch = MutableStateFlow<String?>(null)

    /**
     * The launch is resolved once; everything after it tracks the player.
     *
     * Only a usable launch follows the player state — a rejected one is terminal, so collecting
     * the player would keep a flow alive for a screen that is already closing.
     */
    val uiState: StateFlow<VideoPlayerUiState> by lazy(LazyThreadSafetyMode.NONE) {
        val resolved = resolvedState
        val state = if (resolved is VideoPlayerUiState.Data) {
            launchSource?.let(::resolveQueueTitle)
            combine(
                gateway.playerState,
                controlsVisible,
                moreOptionsShown,
                queueShown,
                combine(
                    combine(queueTitle, queueSelection, queueSearch, ::Triple),
                    fullScreen,
                    zoomChipShown,
                    requestedOrientation,
                ) { (title, selection, search), isFullScreen, isZoomChipShown, orientation ->
                    ScreenExtras(
                        title = title,
                        selection = selection,
                        search = search,
                        isFullScreen = isFullScreen,
                        isZoomChipShown = isZoomChipShown,
                        requestedOrientation = orientation,
                    )
                },
            ) { player, areControlsVisible, isMoreOptionsShown, isQueueShown, extra ->
                val (title, selection, search, isFullScreen, isZoomChipShown, orientation) = extra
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
                    hasNext = player.hasNext,
                    hasPrevious = player.hasPrevious,
                    canRewind = player.canRewind,
                    canFastForward = player.canFastForward,
                    isShuffleEnabled = player.isShuffleEnabled,
                    canShuffle = player.queueItems.size > LARGEST_QUEUE_WITHOUT_PLAYLIST_ROW,
                    isFullScreen = isFullScreen,
                    isZoomChipShown = isZoomChipShown,
                    requestedOrientation = orientation,
                    queueItems = player.queueItems,
                    currentQueueIndex = player.currentQueueIndex,
                    queueTitle = title,
                    isMoreOptionsShown = isMoreOptionsShown,
                    isQueueShown = isQueueShown,
                    isQueueInSelectMode = selection != null,
                    selectedQueueHandles = selection.orEmpty(),
                    queueSearchQuery = search,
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

        // The saved setting, not the play order, as in the live player: a short queue still counts.
        viewModelScope.launch {
            val opensWithShuffle = monitorVideoShuffleEnabledUseCase()
                .catch { Timber.e(it, "Failed to read the video shuffle setting") }
                .firstOrNull() ?: false
            if (opensWithShuffle) Analytics.tracker.trackEvent(VideoPlayerOpenedWithShuffleOnEvent)
        }

        viewModelScope.launch {
            gateway.playerState
                .map { it.isPlaying }
                .distinctUntilChanged()
                .catch { Timber.e(it, "Failed to follow playback for the controls timer") }
                .collect { playing -> if (playing) scheduleAutoHide() else autoHideJob?.cancel() }
        }
        // A row that left the queue, or that started to play, must not stay selected.
        viewModelScope.launch {
            gateway.playerState
                .map { it.queueItems to it.currentQueueIndex }
                .distinctUntilChanged()
                .map { (items, playingIndex) ->
                    val playing = items.getOrNull(playingIndex)?.handle
                    items.mapNotNullTo(mutableSetOf()) { item ->
                        item.handle?.takeIf { it != playing }
                    }
                }
                .catch { Timber.e(it, "Failed to follow the queue for the selection") }
                .collect { selectable -> queueSelection.update { it?.intersect(selectable) } }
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
        // A screen reader can still activate the picture under the sheet or the queue.
        if (moreOptionsShown.value || queueShown.value) return
        val willBeVisible = controlsVisible.updateAndGet { !it }
        if (willBeVisible && state.isPlaying) {
            scheduleAutoHide()
        } else {
            autoHideJob?.cancel()
        }
    }

    /** Opens the more options sheet. The controls do not hide while it is open. */
    fun onMoreOptionsClick() {
        controlsVisible.value = true
        moreOptionsShown.value = true
    }

    /** Closes the more options sheet and lets the controls start counting down again. */
    fun onMoreOptionsDismissed() {
        moreOptionsShown.value = false
        restartAutoHideIfRunning()
    }

    /**
     * Opens the play queue over the player and pauses playback, as the live player does. The
     * controls are held open underneath: the system bars follow them, and the queue needs the
     * status bar.
     */
    fun onPlayQueueClick() {
        val state = uiState.value as? VideoPlayerUiState.Data ?: return
        if (!queueShown.value) {
            // Not once the item has ended: a play request would then start it again.
            val hasEnded = !state.isPlaying && !state.isLoading
            resumePlaybackOnQueueClose = state.playWhenReady && !hasEnded
            if (resumePlaybackOnQueueClose) gateway.pauseWithoutUserIntent()
        }
        controlsVisible.value = true
        queueShown.value = true
    }

    /**
     * Closes the play queue and resumes what opening it paused. The controls stay on screen, as
     * the live player's do.
     */
    fun onQueueDismissed() {
        queueShown.value = false
        queueSelection.value = null
        queueSearch.value = null
        if (resumePlaybackOnQueueClose) {
            resumePlaybackOnQueueClose = false
            gateway.play()
        }
        restartAutoHideIfRunning()
    }

    /** Leaves the select mode or the search when the queue is in one, and closes it when not. */
    fun onQueueBackClick() {
        when {
            queueSelection.value != null -> queueSelection.value = null
            queueSearch.value != null -> queueSearch.value = null
            else -> onQueueDismissed()
        }
    }

    /** Turns shuffle on or off. Does nothing while the queue is too short to shuffle. */
    fun onShuffleClick() = withResolvedLaunch {
        val state = uiState.value as? VideoPlayerUiState.Data ?: return@withResolvedLaunch
        if (!state.canShuffle) return@withResolvedLaunch
        val enable = !state.isShuffleEnabled
        gateway.setShuffleEnabled(enable)
        Analytics.tracker.trackEvent(
            if (enable) VideoPlayerShuffleEnabledEvent else VideoPlayerShuffleDisabledEvent
        )
        restartAutoHideIfRunning()
    }

    /**
     * Zooms the picture to fill the screen, or back to the whole picture, and names the new mode
     * in a chip for [ZOOM_CHIP_HIDE_DELAY], as the live player does.
     */
    fun onFullScreenClick() = withResolvedLaunch {
        val enterFullScreen = fullScreen.updateAndGet { !it }
        Analytics.tracker.trackEvent(
            if (enterFullScreen) {
                VideoPlayerFullScreenPressedEvent
            } else {
                VideoPlayerOriginalPressedEvent
            }
        )
        zoomChipJob?.cancel()
        zoomChipShown.value = true
        zoomChipJob = viewModelScope.launch {
            delay(ZOOM_CHIP_HIDE_DELAY)
            zoomChipShown.value = false
        }
        restartAutoHideIfRunning()
    }

    /**
     * Locks the screen to the other orientation, as the live player's rotate button does.
     *
     * @param isLandscape whether the screen is in landscape now.
     */
    fun onRotateClick(isLandscape: Boolean) = withResolvedLaunch {
        val target =
            if (isLandscape) VideoPlayerOrientation.Portrait else VideoPlayerOrientation.Landscape
        requestedOrientation.value = target
        Analytics.tracker.trackEvent(
            if (target == VideoPlayerOrientation.Landscape) {
                VideoPlayerRotateToLandscapePressedEvent
            } else {
                VideoPlayerRotateToPortraitPressedEvent
            }
        )
        restartAutoHideIfRunning()
    }

    /** Puts the queue in select mode, where a tap on a row selects it. */
    fun onQueueSelectClick() {
        if (queueShown.value && queueSearch.value == null) queueSelection.value = emptySet()
    }

    /** Opens the search of the queue, or closes it. Not in select mode. */
    fun onQueueSearchModeChange(isOpen: Boolean) {
        when {
            !isOpen -> queueSearch.value = null
            queueShown.value && queueSelection.value == null -> queueSearch.update { it ?: "" }
        }
    }

    /**
     * Searches the queue for the items whose name holds [query]. Ignored while the search is
     * closed, because the search bar also clears its query when it closes.
     */
    fun onQueueSearchQueryChange(query: String) {
        queueSearch.update { current -> current?.let { query } }
    }

    /** Removes the selected rows from the queue and leaves the select mode. */
    fun onQueueRemoveClick() = withResolvedLaunch {
        val selected = queueSelection.value ?: return@withResolvedLaunch
        val state = uiState.value as? VideoPlayerUiState.Data ?: return@withResolvedLaunch
        queueSelection.value = null
        // Read from the queue as it is now, because a player index changes when a row is removed.
        val indices = state.queueItems.filter { it.handle in selected }
            .mapTo(mutableSetOf()) { it.playerIndex }
        if (indices.isNotEmpty()) gateway.removeItems(indices)
    }

    /**
     * Moves the row at [from] to the row at [to]. Only a row after the playing one moves, and it
     * stays after it, as in the live player. A shuffled queue is not reordered, as in the live
     * player, because the player moves an item by its index and not by its row.
     */
    fun onQueueItemMove(from: Int, to: Int) = withResolvedLaunch {
        val state = uiState.value as? VideoPlayerUiState.Data ?: return@withResolvedLaunch
        val upcoming = state.currentQueueIndex + 1..state.queueItems.lastIndex
        if (!queueShown.value || from !in upcoming || to !in upcoming) return@withResolvedLaunch
        if (queueSearch.value != null) return@withResolvedLaunch
        val isInPlayerOrder = state.queueItems.zipWithNext()
            .all { (a, b) -> a.playerIndex.value < b.playerIndex.value }
        if (!isInPlayerOrder) return@withResolvedLaunch
        gateway.moveItem(state.queueItems[from].playerIndex, state.queueItems[to].playerIndex)
    }

    /**
     * Selects [item], or takes it out of the selection. The playing item cannot be selected, as
     * in the live player.
     */
    private fun toggleQueueSelection(item: VideoQueueItem) {
        val handle = item.handle ?: return
        val state = uiState.value as? VideoPlayerUiState.Data ?: return
        val playing = state.queueItems.getOrNull(state.currentQueueIndex)
        if (playing?.playerIndex == item.playerIndex) return
        queueSelection.update { selection ->
            selection?.let { if (handle in it) it - handle else it + handle }
        }
    }

    /**
     * Plays the item the user tapped from its start and closes the queue. The playing item
     * starts again too. Does nothing during a chat call. Both as the live player does. In select
     * mode the tap selects the item.
     */
    fun onQueueItemClick(item: VideoQueueItem) = withResolvedLaunch {
        if (queueSelection.value != null) {
            toggleQueueSelection(item)
            return@withResolvedLaunch
        }
        viewModelScope.launch {
            val isInCall = runCatching { isParticipatingInChatCallUseCase() }
                .onFailure { Timber.e(it, "Failed to check the chat call state") }
                .getOrDefault(false)
            // runCatching also catches the cancellation of a cleared ViewModel.
            ensureActive()
            if (isInCall || !queueShown.value || queueSelection.value != null) return@launch
            val state = uiState.value as? VideoPlayerUiState.Data ?: return@launch
            val current = state.queueItems.getOrNull(state.currentQueueIndex)
            gateway.seekToItem(item.playerIndex)
            // The live player starts a newly picked item even when the user had paused.
            if (current?.playerIndex != item.playerIndex) resumePlaybackOnQueueClose = true
            onQueueDismissed()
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
            // Hidden under the sheet or the queue, the controls would take the system bars with
            // them and leave a bare picture behind.
            if (!moreOptionsShown.value && !queueShown.value) controlsVisible.value = false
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
                isPlaylist = source.isPlaylist,
                // The player has not been asked for anything yet, so every button starts inert
                // and the first state it emits says which of them are usable.
                hasNext = false,
                hasPrevious = false,
                canRewind = false,
                canFastForward = false,
                isShuffleEnabled = false,
                canShuffle = false,
                isFullScreen = false,
                isZoomChipShown = false,
                requestedOrientation = null,
                queueItems = emptyList(),
                currentQueueIndex = 0,
                queueTitle = null,
                isMoreOptionsShown = false,
                isQueueShown = false,
                isQueueInSelectMode = false,
                selectedQueueHandles = emptySet(),
                queueSearchQuery = null,
            )
        }
    }

    private fun resolveQueueTitle(source: VideoPlayerLaunchSource) {
        viewModelScope.launch {
            runCatching { videoQueueTitleMapper(source) }
                .onSuccess { queueTitle.value = it }
                .onFailure {
                    if (it !is CancellationException) {
                        Timber.e(it, "Failed to resolve the play queue title")
                    }
                }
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
     * Renders into [textureView], and asks the player's service to prepare the launch.
     *
     * The ask is made from here rather than from construction because there is nothing to watch
     * until the picture has somewhere to go. A surface arriving again — a configuration change
     * recreates it — asks again, which the service answers with nothing when it has already
     * prepared this launch, and with a rebuild when an earlier attempt failed.
     */
    fun onSurfaceReady(textureView: TextureView) {
        gateway.attachSurface(textureView)

        // Gated on the resolved decision rather than on the launch source, so that whether a
        // launch is playable is decided in exactly one place. Re-deriving it here would start
        // playback for a launch already rejected — an invalid handle, say, still carries a
        // content URI.
        if (resolvedState !is VideoPlayerUiState.Data) return

        gateway.prepareLaunch(launchId)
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
        // Not while the queue is open: closing it decides whether playback resumes.
        resumePlaybackOnReturn = state.playWhenReady && !queueShown.value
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
     * The streaming server goes down here only for a launch the service never took, which
     * [reclaimLaunchSource] explains. The server a queue build starts belongs to the service,
     * which stops it when it goes away.
     */
    override fun onCleared() {
        // Guarded separately so that a failure to release the player cannot also leave the
        // streaming server running for the rest of the process.
        runCatching { gateway.release() }
            .onFailure { Timber.e(it, "Failed to release the video player") }
        runCatching { audioPlayerInterruption.resume() }
            .onFailure { Timber.e(it, "Failed to resume the audio player") }
        reclaimLaunchSource()
        super.onCleared()
    }

    /**
     * Takes back whatever the service never took, and releases what came with it.
     *
     * The service takes the holder's entry when it prepares the launch, and owns the streaming
     * server from that moment. A launch the screen rejected, or one whose prepare never reached a
     * connected player, is never taken — so nothing has moved, and this route is still the owner.
     * Getting a source back here is exactly how we know that.
     *
     * Without this the entry would stay for the life of the process (the holder is a singleton
     * keyed by a fresh id per launch, holding the content URI and node handles it exists to
     * carry), and a server the launch handed over would never be stopped.
     *
     * A null is the ordinary case: the service took it, and owns the teardown.
     */
    private fun reclaimLaunchSource() {
        val reclaimed = runCatching { launchSourceHolder.consume(launchId) }
            .onFailure { Timber.e(it, "Failed to reclaim the launch source") }
            .getOrNull()
            ?: return
        if (!reclaimed.needStopHttpServer) return
        // On the application scope rather than [viewModelScope], which is already cancelled by the
        // time [onCleared] runs, so the suspending stop would never get to execute.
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

        /** How long the zoom chip stays on screen, matching the live player. */
        @VisibleForTesting
        val ZOOM_CHIP_HIDE_DELAY = 800.milliseconds
    }
}

private data class ScreenExtras(
    val title: VideoQueueTitle?,
    val selection: Set<Long>?,
    val search: String?,
    val isFullScreen: Boolean,
    val isZoomChipShown: Boolean,
    val requestedOrientation: VideoPlayerOrientation?,
)
