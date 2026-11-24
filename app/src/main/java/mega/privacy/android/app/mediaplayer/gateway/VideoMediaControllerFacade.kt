package mega.privacy.android.app.mediaplayer.gateway

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.TextureView
import androidx.annotation.MainThread
import androidx.annotation.OptIn
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mega.privacy.android.app.mediaplayer.service.VideoPlayerService
import mega.privacy.android.domain.qualifier.MainDispatcher
import mega.privacy.android.feature.mediaplayer.data.gateway.VideoMediaControllerGateway
import mega.privacy.android.feature.mediaplayer.data.model.PlayerIndex
import mega.privacy.android.feature.mediaplayer.data.model.VideoControllerState
import mega.privacy.android.feature.mediaplayer.data.model.VideoQueueItem
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * [VideoMediaControllerGateway] backed by a Media3 [MediaController] bound to [VideoPlayerService],
 * which owns the player.
 *
 * Turns the player's callbacks into a single [VideoControllerState] stream.
 *
 * **The connection is asynchronous**, so a command can arrive before there is a controller to send
 * it to. Three of them cannot simply be dropped: what to play, whether to play it, and where to
 * draw it. Losing any one leaves a player that never starts or never shows a picture, with nothing
 * to retry it, so they are held and applied once the controller arrives.
 *
 * Not a singleton: each owner gets its own controller and must call [release]. The controllers do
 * share one player, though — it belongs to the service, not to this class. Two screens can
 * therefore overlap while the outgoing one is torn down, which is why the surface is detached by
 * identity rather than with the blanket `clearVideoSurface()`: that one clears whatever the player
 * currently holds, which by then may be the incoming screen's.
 */
@OptIn(UnstableApi::class)
internal class VideoMediaControllerFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
) : VideoMediaControllerGateway {

    private val gatewayScope = CoroutineScope(SupervisorJob() + mainDispatcher)

    private val _playerState = MutableStateFlow(VideoControllerState())
    override val playerState: Flow<VideoControllerState> = _playerState.asStateFlow()

    @VisibleForTesting
    internal var controller: MediaController? = null

    @VisibleForTesting
    internal var controllerFuture: ListenableFuture<MediaController>? = null
    private var positionPollingJob: Job? = null

    /**
     * Once released there is no connection left to apply anything to, so the commands that would
     * otherwise cache their argument return instead of leaving it to be collected with the facade.
     */
    private var isReleased = false

    private var pendingPlay = false

    /**
     * A launch asked for before the controller connected. Held rather than dropped: the owner asks
     * to prepare as soon as it resolves its launch, which is normally before the connection is up.
     */
    private var pendingLaunchId: String? = null

    /**
     * Set for the one `onPlayWhenReadyChanged` that [pauseWithoutUserIntent] is about to cause, so
     * that pause alone is not read as the user's. Both the request and the callback run on the
     * application looper, so the callback that clears it is always the one the request produced.
     */
    private var suppressUserPauseAttribution = false
    private var pendingSurface: TextureView? = null

    /** The view this instance handed to the player, so only that one is ever detached. */
    private var attachedSurface: TextureView? = null

    @VisibleForTesting
    internal val playerListener = object : Player.Listener {

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            updateState {
                copy(
                    title = mediaMetadata.title?.toString(),
                    artist = mediaMetadata.artist?.toString(),
                    album = mediaMetadata.albumTitle?.toString(),
                )
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            val wasSuppressed = suppressUserPauseAttribution
            suppressUserPauseAttribution = false
            updateState {
                copy(
                    playWhenReady = playWhenReady,
                    pausedByUserRequest = !playWhenReady &&
                            reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST &&
                            !wasSuppressed,
                )
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startPositionPolling()
            } else {
                // Sampled once more on the way out: the poll can be up to its own interval behind,
                // and this is the value that stands until playback resumes.
                samplePosition()
                stopPositionPolling()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateState {
                copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isEnded = playbackState == Player.STATE_ENDED,
                    isReady = playbackState == Player.STATE_READY,
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val queueIndex = controller?.displayQueueIndex()
            updateState {
                copy(
                    currentMediaHandle = mediaItem?.mediaId?.toLongOrNull(),
                    currentMediaName = mediaItem?.mediaMetadata?.displayTitle?.toString(),
                    transitionUpdatesName = reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT,
                    currentQueueIndex = queueIndex ?: currentQueueIndex,
                )
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            controller?.let { updateQueueFrom(it) }
        }

        // The timeline does not change when shuffle is switched, but the order it is walked in does.
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            controller?.let { updateQueueFrom(it) }
        }

        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
            val ctrl = controller ?: return
            updateCommandsFrom(ctrl)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val ctrl = controller ?: return
            // The event can be a replay of an older discontinuity after a playlist change.
            val positionMs = ctrl.currentPosition.coerceAtLeast(0L)
            // Read before the update for the reason samplePosition gives: the block re-runs under
            // contention, and a re-run would pair this position with a later duration reading.
            // A player that does not know the length yet answers `C.TIME_UNSET`, which is
            // negative. Dropped rather than floored to zero, so the fallback below keeps the
            // length already known instead of replacing it with "unknown".
            val sampledDurationMs = ctrl.duration.takeIf { it > 0L }
            // Polling only runs while playing; without this, a seek while paused snaps the
            // UI back to the stale position as soon as the scrubber is released.
            updateState {
                copy(
                    currentPositionMs = positionMs,
                    durationMs = sampledDurationMs ?: durationMs,
                )
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            // A zero size is reported between items and would collapse the video frame to nothing.
            if (videoSize.width == 0 || videoSize.height == 0) return
            updateState { copy(videoWidth = videoSize.width, videoHeight = videoSize.height) }
        }

        override fun onPlayerError(error: PlaybackException) {
            Timber.e(error, "Video player error")
        }
    }

    init {
        connect()
    }

    private fun connect() {
        val sessionToken = runCatching {
            SessionToken(context, ComponentName(context, VideoPlayerService::class.java))
        }.getOrElse {
            Timber.e(it, "Failed to create SessionToken for VideoPlayerService")
            onConnectionLost()
            return
        }
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        Futures.addCallback(
            future,
            object : FutureCallback<MediaController> {
                override fun onSuccess(result: MediaController) =
                    onControllerConnected(future, result)

                override fun onFailure(t: Throwable) = onControllerConnectionFailed(future, t)
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    /**
     * Installs [result] as the live controller, unless [future] is no longer the connection being
     * waited on, which happens when [release] cleared it. A stale result is released on the spot so
     * it cannot leak or hold the service open for a player nobody is watching.
     */
    @MainThread
    @VisibleForTesting
    internal fun onControllerConnected(
        future: ListenableFuture<MediaController>,
        result: MediaController,
    ) {
        if (future !== controllerFuture) {
            runCatching { result.release() }
                .onFailure { Timber.e(it, "Failed to release a superseded MediaController") }
            return
        }
        controller = result
        result.addListener(playerListener)
        // Media3 replays no callbacks to a listener it has just been given, so a controller
        // that connects to a player already holding a queue would otherwise never hear which
        // commands it accepts.
        updateCommandsFrom(result)
        updateQueueFrom(result)
        applyPending(result)
    }

    /**
     * Records a failed connection for the live [future] only, so a failure belonging to a
     * connection that has already been superseded or released cannot blank out a working one.
     */
    @MainThread
    @VisibleForTesting
    internal fun onControllerConnectionFailed(
        future: ListenableFuture<MediaController>,
        t: Throwable,
    ) {
        if (future !== controllerFuture) return
        Timber.e(t, "Failed to connect MediaController to VideoPlayerService")
        onConnectionLost()
    }

    /**
     * Nothing retries the connection, so the held commands are dropped rather than kept for a
     * controller that is not coming, and the owner is told the screen will stay black.
     */
    private fun onConnectionLost() {
        if (isReleased) return
        pendingPlay = false
        pendingSurface = null
        pendingLaunchId = null
        suppressUserPauseAttribution = false
        updateState { copy(isPlayerUnavailable = true) }
    }

    private fun applyPending(ctrl: MediaController) {
        pendingSurface?.let { ctrl.setVideoTextureView(it) }
        pendingSurface = null
        // Before the play request: the service answers this by building the queue and starting
        // playback itself, so a play applied first would be replaced by it.
        pendingLaunchId?.let { sendPrepareLaunch(ctrl, it) }
        pendingLaunchId = null
        if (pendingPlay) ctrl.play()
        pendingPlay = false
    }

    private fun sendPrepareLaunch(ctrl: MediaController, launchId: String) {
        val command = SessionCommand(VideoPlayerService.COMMAND_PREPARE_LAUNCH, Bundle.EMPTY)
        val args = Bundle().apply { putString(VideoPlayerService.KEY_LAUNCH_ID, launchId) }
        val future = runCatching { ctrl.sendCustomCommand(command, args) }
            .onFailure { Timber.e(it, "Failed to ask the service to prepare launch $launchId") }
            .getOrNull() ?: return
        // The service answers a launch it cannot resolve with an error code rather than an
        // exception. Reading it is the only way that answer is visible at all; the screen is left
        // on its loading state either way, which is the error handling this player still owes.
        Futures.addCallback(
            future,
            object : FutureCallback<SessionResult> {
                override fun onSuccess(result: SessionResult) {
                    if (result.resultCode != SessionResult.RESULT_SUCCESS) {
                        Timber.w("Service rejected prepare for launch $launchId: ${result.resultCode}")
                    }
                }

                override fun onFailure(t: Throwable) =
                    Timber.e(t, "Prepare command for launch $launchId failed")
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun updateState(transform: VideoControllerState.() -> VideoControllerState) {
        _playerState.update { it.transform() }
    }

    /**
     * The queue the screen shows, taken from the player's own timeline so that a row always has an
     * item behind it and the rows are in the order the player will play them.
     */
    private fun updateQueueFrom(ctrl: MediaController) {
        val order = ctrl.playbackOrderIndices()
        val items = order.map { index ->
            val item = ctrl.getMediaItemAt(index)
            VideoQueueItem(
                name = item.mediaMetadata.displayTitle?.toString(),
                handle = item.mediaId.toLongOrNull(),
                durationMs = item.mediaMetadata.durationMs,
                playerIndex = PlayerIndex(index),
            )
        }
        val current = order.playingRow(ctrl.currentMediaItemIndex)
        val isShuffleEnabled = ctrl.shuffleModeEnabled
        updateState {
            copy(
                queueItems = items,
                currentQueueIndex = current,
                isShuffleEnabled = isShuffleEnabled,
            )
        }
    }

    /** Where the playing item sits in the queue the screen shows. */
    private fun MediaController.displayQueueIndex(): Int =
        playbackOrderIndices().playingRow(currentMediaItemIndex)

    private fun List<Int>.playingRow(playerIndex: Int): Int =
        indexOf(playerIndex).coerceAtLeast(0)

    /**
     * The player's item indices in the order it will play them, which is the shuffled order when
     * shuffle is on.
     */
    private fun MediaController.playbackOrderIndices(): List<Int> = buildList {
        val timeline = currentTimeline
        if (timeline.isEmpty) return@buildList
        var index = timeline.getFirstWindowIndex(shuffleModeEnabled)
        // REPEAT_MODE_OFF whatever the player's own mode is, so the walk ends at the last item.
        while (index != C.INDEX_UNSET) {
            add(index)
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffleModeEnabled)
        }
    }

    /**
     * The four transport buttons follow the player's own command availability, which is what
     * Media3's `PlayerControlView` greys the live player's buttons on.
     */
    private fun updateCommandsFrom(ctrl: MediaController) {
        val canSeekInItem = ctrl.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
        val hasNext = ctrl.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT)
        val hasPrevious = ctrl.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS)
        val canRewind = canSeekInItem && ctrl.isCommandAvailable(Player.COMMAND_SEEK_BACK)
        val canFastForward = canSeekInItem && ctrl.isCommandAvailable(Player.COMMAND_SEEK_FORWARD)
        updateState {
            copy(
                hasNext = hasNext,
                hasPrevious = hasPrevious,
                canRewind = canRewind,
                canFastForward = canFastForward,
            )
        }
    }

    /**
     * Position and duration are not pushed by the player, so they are sampled while playing. The
     * poll stops on pause so a paused player costs nothing.
     */
    private fun startPositionPolling() {
        if (positionPollingJob?.isActive == true) return
        positionPollingJob = gatewayScope.launch {
            while (isActive) {
                samplePosition()
                delay(POSITION_POLLING_INTERVAL)
            }
        }
    }

    private fun samplePosition() {
        val ctrl = controller ?: return
        // Read before the update, so the block stays pure: it re-runs under contention, and a
        // re-run would otherwise re-query the player and pair a position with a duration read at
        // a different instant.
        val positionMs = ctrl.currentPosition.coerceAtLeast(0L)
        // Same reasoning as in onPositionDiscontinuity: an unknown length is dropped rather than
        // floored, so a sample taken before the player knows it cannot erase it.
        val sampledDurationMs = ctrl.duration.takeIf { it > 0L }
        updateState {
            copy(
                currentPositionMs = positionMs,
                durationMs = sampledDurationMs ?: durationMs,
            )
        }
    }

    private fun stopPositionPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = null
    }

    @MainThread
    override fun prepareLaunch(launchId: String) {
        if (isReleased) return
        val ctrl = controller
        if (ctrl == null) {
            pendingLaunchId = launchId
            return
        }
        sendPrepareLaunch(ctrl, launchId)
    }

    @MainThread
    override fun play() {
        if (isReleased) return
        val ctrl = controller
        if (ctrl == null) {
            pendingPlay = true
            return
        }
        ctrl.play()
    }

    @MainThread
    override fun pause() {
        if (isReleased) return
        val ctrl = controller
        if (ctrl == null) {
            // Nothing to pause yet, but a play held for the connection would start the moment it
            // arrives, against the user's last instruction.
            pendingPlay = false
            return
        }
        ctrl.pause()
    }

    @MainThread
    override fun pauseWithoutUserIntent() {
        if (isReleased) return
        val ctrl = controller
        if (ctrl == null) {
            pendingPlay = false
            return
        }
        // Media3 answers USER_REQUEST for this pause like any other, so the callback cannot tell
        // it apart. Cleared in the callback rather than here: the controller delivers it on the
        // application looper, so it has not run by the time pause() returns.
        suppressUserPauseAttribution = true
        ctrl.pause()
    }

    @MainThread
    override fun seekTo(positionMs: Long) {
        if (isReleased) return
        val ctrl = controller ?: return
        ctrl.seekTo(positionMs)
    }

    @MainThread
    override fun seekBack() {
        if (isReleased) return
        val ctrl = controller ?: return
        ctrl.seekBack()
    }

    @MainThread
    override fun seekForward() {
        if (isReleased) return
        val ctrl = controller ?: return
        ctrl.seekForward()
    }

    @MainThread
    override fun skipToNext() {
        if (isReleased) return
        val ctrl = controller ?: return
        ctrl.seekToNext()
    }

    @MainThread
    override fun seekToItem(index: PlayerIndex) {
        if (isReleased) return
        val ctrl = controller ?: return
        if (index.value !in 0 until ctrl.mediaItemCount) return
        ctrl.seekTo(index.value, 0L)
    }

    @MainThread
    override fun removeItems(indices: Set<PlayerIndex>) {
        if (isReleased) return
        val ctrl = controller ?: return
        val playing = ctrl.currentMediaItemIndex
        val count = ctrl.mediaItemCount
        val targets = indices.map { it.value }.filter { it in 0 until count && it != playing }
        // From the highest index down, so that a removal does not move an index that is still to go.
        // One call for each run of neighbours, because every call rebuilds the queue.
        descendingRuns(targets).forEach { run -> ctrl.removeMediaItems(run.first, run.last + 1) }
    }

    @MainThread
    override fun moveItem(from: PlayerIndex, to: PlayerIndex) {
        if (isReleased) return
        val ctrl = controller ?: return
        val held = 0 until ctrl.mediaItemCount
        if (from == to || from.value !in held || to.value !in held) return
        ctrl.moveMediaItem(from.value, to.value)
    }

    @MainThread
    override fun setShuffleEnabled(enabled: Boolean) {
        if (isReleased) return
        controller?.shuffleModeEnabled = enabled
    }

    private fun descendingRuns(indices: List<Int>): List<IntRange> =
        indices.sortedDescending().fold(mutableListOf<IntRange>()) { runs, index ->
            val current = runs.lastOrNull()
            if (current != null && current.first == index + 1) {
                runs[runs.lastIndex] = index..current.last
            } else {
                runs += index..index
            }
            runs
        }

    @MainThread
    override fun skipToPrevious() {
        if (isReleased) return
        val ctrl = controller ?: return
        ctrl.seekToPrevious()
    }

    @MainThread
    override fun attachSurface(textureView: TextureView) {
        if (isReleased) return
        val ctrl = controller
        if (ctrl == null) {
            pendingSurface = textureView
            return
        }
        attachedSurface = textureView
        ctrl.setVideoTextureView(textureView)
    }

    @MainThread
    override fun clearSurface() {
        if (isReleased) return
        pendingSurface = null
        detachSurface()
    }

    /**
     * Detaches by identity: the player is shared, so the blanket `clearVideoSurface()` would take
     * down whichever surface it currently holds, including a successor screen's.
     */
    private fun detachSurface() {
        val view = attachedSurface ?: return
        attachedSurface = null
        controller?.clearVideoTextureView(view)
    }

    @MainThread
    override fun release() {
        if (isReleased) return
        isReleased = true
        stopPositionPolling()
        pendingPlay = false
        pendingSurface = null
        pendingLaunchId = null
        // Each step is guarded on its own: a throw in any one of them would otherwise skip the
        // rest of the teardown, including the scope cancellation at the end.
        runCatching { controller?.removeListener(playerListener) }
            .onFailure { Timber.e(it, "Failed to remove the player listener") }
        // Detached before the connection is released, so the service cannot be left holding the
        // owner's TextureView.
        runCatching { detachSurface() }
            .onFailure { Timber.e(it, "Failed to detach the video surface") }
        // Releases the connection rather than the player: the service owns the player and ends
        // itself once no controller is left attached.
        runCatching { controllerFuture?.let { MediaController.releaseFuture(it) } }
            .onFailure { Timber.e(it, "Failed to release the video player's MediaController") }
        controller = null
        controllerFuture = null
        gatewayScope.cancel()
    }

    companion object {
        private val POSITION_POLLING_INTERVAL = 500.milliseconds
    }
}
