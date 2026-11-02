package mega.privacy.android.app.mediaplayer.gateway

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import jakarta.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mega.privacy.android.app.mediaplayer.service.AudioPlayerService
import mega.privacy.android.domain.qualifier.MainDispatcher
import mega.privacy.android.feature.mediaplayer.data.AudioQueueItemFactory
import mega.privacy.android.feature.mediaplayer.data.MediaHandleStore
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioMediaControllerGateway
import mega.privacy.android.feature.mediaplayer.data.model.AudioControllerState
import mega.privacy.android.feature.mediaplayer.data.model.AudioQueueItem
import mega.privacy.android.feature.mediaplayer.data.model.EmbeddedArtwork
import timber.log.Timber
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds

/**
 * [AudioMediaControllerGateway] implementation backed by a Media3 [MediaController].
 *
 * Connects to [AudioPlayerService] via a [MediaController], translates all [Player.Listener]
 * callbacks into [AudioControllerState] emissions, and polls position/duration every
 * [POSITION_POLLING_INTERVAL].
 *
 * A connection is only opened while [AudioPlayerService] runs, because connecting creates the
 * service. An owner that outlives the sessions it shows must therefore reconnect when the next
 * session starts.
 *
 * One instance serves every owner. The connection follows the session rather than any owner: the
 * disconnect that ends a session releases it.
 */
@Singleton
internal class AudioMediaControllerFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
    private val mediaHandleStore: MediaHandleStore,
    private val audioQueueItemFactory: AudioQueueItemFactory,
) : AudioMediaControllerGateway {

    private val gatewayScope = CoroutineScope(SupervisorJob() + mainDispatcher)

    // StateFlow instead of SharedFlow(replay = 1): tryEmit on a suspending SharedFlow can
    // silently drop a snapshot when a collector is slow; a StateFlow write never fails and
    // conflation is safe because every emission is a full snapshot.
    private val _playerState = MutableStateFlow<AudioControllerState?>(null)
    override val playerState: Flow<AudioControllerState> = _playerState.filterNotNull()

    @VisibleForTesting
    internal var controller: MediaController? = null

    @VisibleForTesting
    internal var controllerFuture: ListenableFuture<MediaController>? = null
    private var positionPollingJob: Job? = null
    private var currentState = AudioControllerState()
    private var isReconnecting = false

    init {
        connect()
    }

    private fun connect() {
        // Media3 binds the session service with BIND_AUTO_CREATE, so a connection attempt while
        // no session runs creates AudioPlayerService for a player the user never opened. The
        // mini player is composed on every screen, so it would reach here on every app launch.
        // AudioPlayerService.start() marks the service as running before the system creates it,
        // so the launch path in startService() is not blocked by this.
        if (!AudioPlayerService.isRunning) {
            // Logged because this is the only way the guard shows up: a reconnect that arrives
            // before the service is marked as running is dropped here, and the symptom is a mini
            // player that never appears.
            Timber.d("Not connecting a MediaController, AudioPlayerService is not running")
            return
        }
        val sessionToken = runCatching {
            SessionToken(context, ComponentName(context, AudioPlayerService::class.java))
        }.getOrElse {
            Timber.e(it, "Failed to create SessionToken for AudioPlayerService")
            return
        }
        controllerFuture =
            MediaController.Builder(context, sessionToken)
                .setListener(object : MediaController.Listener {
                    override fun onDisconnected(controller: MediaController) {
                        // Skip idle emission and future cleanup when we initiated the disconnect
                        // ourselves via reconnectController(), or when the disconnect belongs to
                        // a controller that has already been superseded. In both cases the live
                        // future is already stored in controllerFuture and must not be released.
                        if (isReconnecting) return
                        if (controller !== this@AudioMediaControllerFacade.controller) return
                        releaseController()
                    }
                })
                .buildAsync().also { future ->
                    Futures.addCallback(
                        future,
                        object : FutureCallback<MediaController> {
                            override fun onSuccess(result: MediaController) {
                                onControllerConnected(future, result)
                            }

                            override fun onFailure(t: Throwable) {
                                onControllerConnectionFailed(future, t)
                            }
                        },
                        ContextCompat.getMainExecutor(context),
                    )
                }
    }

    /**
     * Installs [result] as the live controller, unless [future] is no longer the connection we
     * are waiting for: release() cleared it, or reconnectController() replaced it. A stale
     * result is released on the spot so it cannot leak or clobber the live controller.
     */
    @VisibleForTesting
    internal fun onControllerConnected(
        future: ListenableFuture<MediaController>,
        result: MediaController,
    ) {
        if (future !== controllerFuture) {
            result.release()
            return
        }
        val suppressIdle = isReconnecting
        isReconnecting = false
        controller = result
        result.addListener(playerListener)
        syncAndEmit(result, suppressIdle = suppressIdle)
        startPositionPolling()
    }

    /**
     * Records a failed connection attempt for the live [future] only. releaseFuture() on the
     * previous future during a reconnect fails it with a cancellation that is delivered before
     * the new connection completes; letting it clear [isReconnecting] would drop the idle
     * suppression the reconnect relies on.
     */
    @VisibleForTesting
    internal fun onControllerConnectionFailed(
        future: ListenableFuture<MediaController>,
        t: Throwable,
    ) {
        if (future !== controllerFuture) return
        isReconnecting = false
        // Dropped so it cannot pass for an attempt still in flight.
        controllerFuture = null
        Timber.e(t, "Failed to connect MediaController to AudioPlayerService")
    }

    private fun syncAndEmit(c: MediaController, suppressIdle: Boolean = false) {
        val mediaId = c.currentMediaItem?.mediaId
        val embeddedArtwork = mediaId?.let { currentState.embeddedArtworkFor(c.mediaMetadata, it) }

        // When suppressIdle is true the player may transiently report STATE_IDLE while the
        // service is setting up a new playlist. Suppressing it prevents a false-idle emission
        // from cancelling the sleep timer during an intentional track switch.
        currentState = AudioControllerState(
            isPlaying = c.isPlaying,
            currentPositionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = c.duration.coerceAtLeast(0L),
            repeatMode = c.repeatMode,
            shuffleEnabled = c.shuffleModeEnabled,
            mediaItemCount = c.mediaItemCount,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            isIdle = !suppressIdle && c.playbackState == Player.STATE_IDLE,
            title = AudioQueueItemFactory.resolveTitle(c.mediaMetadata),
            artist = c.mediaMetadata.artist?.toString(),
            artworkUri = c.mediaMetadata.artworkUri?.toString(),
            embeddedArtwork = embeddedArtwork,
            currentMediaItemId = mediaId,
            playbackSpeed = c.playbackParameters.speed,
            currentMediaItemHandle = mediaId?.let {
                mediaHandleStore.getHandle(
                    it
                )
            },
            queueItems = buildQueueItems(c),
            currentQueueIndex = c.displayQueueIndex(),
            hasNext = c.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT),
        )
        _playerState.value = currentState
    }

    private fun AudioControllerState.embeddedArtworkFor(
        metadata: MediaMetadata,
        mediaId: String,
    ): EmbeddedArtwork? = metadata.artworkData?.takeIf { it.isNotEmpty() }
        ?.let { EmbeddedArtwork(mediaId = mediaId, bytes = it) }
        ?: embeddedArtwork?.takeIf { it.mediaId == mediaId }

    /**
     * Timeline indices in playback order. With shuffle off this is simply 0..n-1; with shuffle
     * on it is the order the player will actually follow, which is what the queue displays.
     */
    private fun MediaController.playbackOrderIndices(): List<Int> = buildList {
        val timeline = currentTimeline
        if (timeline.isEmpty) return@buildList
        var index = timeline.getFirstWindowIndex(shuffleModeEnabled)
        while (index != C.INDEX_UNSET) {
            add(index)
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffleModeEnabled)
        }
    }

    /**
     * The playing item's position within the displayed (playback-order) queue. Media3 returns
     * -1 when no item is active; clamp to 0 as a safe sentinel.
     */
    private fun MediaController.displayQueueIndex(): Int =
        playbackOrderIndices().indexOf(currentMediaItemIndex).coerceAtLeast(0)

    private fun buildQueueItems(c: MediaController): List<AudioQueueItem> =
        audioQueueItemFactory.buildQueueItems(
            c.playbackOrderIndices().map { it to c.getMediaItemAt(it) }
        )

    private fun updateState(update: AudioControllerState.() -> AudioControllerState) {
        currentState = currentState.update()
        _playerState.value = currentState
    }

    @VisibleForTesting
    internal val playerListener: Player.Listener = object : Player.Listener {

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateState { copy(isPlaying = isPlaying) }
            if (isPlaying) startPositionPolling() else stopPositionPolling()
        }

        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
            updateState { copy(hasNext = availableCommands.contains(Player.COMMAND_SEEK_TO_NEXT)) }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            val ctrl = controller
            val mediaId = ctrl?.currentMediaItem?.mediaId
            val newQueueItems = if (
                ctrl != null && mediaId != null &&
                audioQueueItemFactory.cacheParsedMetadata(mediaId, mediaMetadata)
            ) {
                // Re-derive the queue so the parsed title/artist show on the item immediately.
                buildQueueItems(ctrl)
            } else {
                // Nothing the queue displays changed (e.g. artwork-only update) — keep the list.
                null
            }
            updateState {
                copy(
                    title = AudioQueueItemFactory.resolveTitle(mediaMetadata),
                    artist = mediaMetadata.artist?.toString(),
                    artworkUri = mediaMetadata.artworkUri?.toString(),
                    embeddedArtwork = mediaId?.let { embeddedArtworkFor(mediaMetadata, it) },
                    queueItems = newQueueItems ?: queueItems,
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = controller ?: return
            // Position/duration are refreshed here too: polling only runs while playing, so a
            // track change while paused would otherwise keep showing the previous item's numbers.
            updateState {
                copy(
                    currentMediaItemId = mediaItem?.mediaId,
                    // Measured: the controller still reports the previous track's metadata here.
                    embeddedArtwork = embeddedArtwork?.takeIf { it.mediaId == mediaItem?.mediaId },
                    currentMediaItemHandle = mediaItem?.mediaId?.let { mediaHandleStore.getHandle(it) },
                    currentQueueIndex = ctrl.displayQueueIndex(),
                    currentPositionMs = ctrl.currentPosition.coerceAtLeast(0L),
                    durationMs = ctrl.duration.coerceAtLeast(0L),
                    lastItemTransitionWasAuto = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
                )
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            val knownDuration = if (state == Player.STATE_READY) {
                controller?.duration?.coerceAtLeast(0L)
            } else {
                null
            }
            updateState {
                copy(
                    isBuffering = state == Player.STATE_BUFFERING,
                    isIdle = state == Player.STATE_IDLE,
                    durationMs = knownDuration ?: durationMs,
                )
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            // The displayed order follows the playback order, so toggling shuffle reorders the
            // whole queue, not just the flag.
            val ctrl = controller
            updateState {
                copy(
                    shuffleEnabled = shuffleModeEnabled,
                    queueItems = ctrl?.let { buildQueueItems(it) } ?: queueItems,
                    currentQueueIndex = ctrl?.displayQueueIndex() ?: currentQueueIndex,
                )
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            updateState { copy(repeatMode = repeatMode) }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            val ctrl = controller ?: return
            val newQueueItems = buildQueueItems(ctrl)
            val newQueueIndex = ctrl.displayQueueIndex()
            // Drop cached tag metadata for items no longer in the queue (e.g. playlist replaced).
            audioQueueItemFactory.pruneCache(newQueueItems.mapTo(hashSetOf()) { it.mediaId })
            updateState {
                copy(
                    mediaItemCount = ctrl.mediaItemCount,
                    queueItems = newQueueItems,
                    currentQueueIndex = newQueueIndex,
                )
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            updateState { copy(playbackSpeed = playbackParameters.speed) }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            // Polling only runs while playing; without this, a seek while paused snaps the
            // UI back to the stale position as soon as the scrubber is released.
            updateState {
                copy(
                    currentPositionMs = newPosition.positionMs.coerceAtLeast(0L),
                    durationMs = controller?.duration?.coerceAtLeast(0L) ?: durationMs,
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Timber.e(error, "AudioPlayer player error")
        }
    }

    private fun startPositionPolling() {
        if (positionPollingJob?.isActive == true) return
        positionPollingJob = gatewayScope.launch {
            while (isActive) {
                val ctrl = controller
                if (ctrl != null) {
                    updateState {
                        copy(
                            currentPositionMs = ctrl.currentPosition.coerceAtLeast(0L),
                            durationMs = ctrl.duration.coerceAtLeast(0L),
                        )
                    }
                }
                delay(POSITION_POLLING_INTERVAL)
            }
        }
    }

    private fun stopPositionPolling() {
        positionPollingJob?.cancel()
        positionPollingJob = null
    }

    override fun startService(intent: Intent) {
        val extras = intent.extras ?: return
        val serviceIntent = Intent(context, AudioPlayerService::class.java).putExtras(extras)
        serviceIntent.setDataAndType(intent.data, intent.type)
        runCatching { AudioPlayerService.start(context, serviceIntent) }
            .onFailure { Timber.e(it, "Failed to start AudioPlayerService") }
        reconnectController()
    }

    override fun reconnectIfDisconnected() {
        if (controller != null || controllerFuture != null) return
        reconnectController()
    }

    @VisibleForTesting
    internal fun reconnectController() {
        isReconnecting = true
        stopPositionPolling()
        controller?.removeListener(playerListener)
        val futureToRelease = controllerFuture
        controllerFuture = null
        controller = null
        runCatching { futureToRelease?.let { MediaController.releaseFuture(it) } }
            .onFailure { Timber.e(it, "Failed to release MediaController before reconnect") }
        connect()
    }

    override fun play() {
        controller?.play()
    }

    override fun pause() {
        controller?.pause()
    }

    override fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
    }

    override fun skipToNext() {
        controller?.seekToNext()
    }

    override fun skipToPrevious() {
        controller?.seekToPrevious()
    }

    override fun skipToPreviousMediaItem() {
        controller?.seekToPreviousMediaItem()
    }

    override fun setShuffleEnabled(enabled: Boolean) {
        controller?.setShuffleModeEnabled(enabled)
    }

    override fun setPlaybackSpeed(speed: Float) {
        controller?.setPlaybackSpeed(speed)
    }

    override fun seekToMediaItem(index: Int) {
        val ctrl = controller ?: return
        if (index !in 0 until ctrl.mediaItemCount) return
        ctrl.seekToDefaultPosition(index)
        // Seeking never touches playWhenReady, so without this a queue tap while paused (the
        // normal state once continuous playback has auto-paused at a track end) would switch
        // the track silently instead of playing it.
        ctrl.play()
    }

    override fun moveMediaItem(fromIndex: Int, toIndex: Int) {
        val ctrl = controller ?: return
        if (fromIndex == toIndex) return
        if (fromIndex !in 0 until ctrl.mediaItemCount) return
        if (toIndex !in 0 until ctrl.mediaItemCount) return
        ctrl.moveMediaItem(fromIndex, toIndex)
    }

    override fun stop() {
        controller?.stop()
    }

    override fun endSession() {
        // Routed through the service rather than the controller: Player.stop() leaves the
        // queue and the session alive, and the mini player stays on screen with it. The
        // service's own stop command is the path the mini player's close button already
        // takes, and it ends the session for every screen at once.
        AudioPlayerService.stopAudioPlayer(context)
    }

    /**
     * Closes the live connection and drops what belonged to the session behind it: the tag cache
     * goes with the queue it was parsed from, and the emitted state keeps only the flags that say
     * the session is over.
     */
    @VisibleForTesting
    internal fun releaseController() {
        stopPositionPolling()
        audioQueueItemFactory.clearCache()
        controller?.removeListener(playerListener)
        // Null the fields before releasing so the pending onSuccess callback (if any) can detect
        // post-release delivery via the controllerFuture == null guard and immediately drop the
        // stale controller without touching our already-cleared state.
        val futureToRelease = controllerFuture
        controllerFuture = null
        controller = null
        runCatching { futureToRelease?.let { MediaController.releaseFuture(it) } }
            .onFailure { Timber.e(it, "Failed to release MediaController") }
        currentState = AudioControllerState(isIdle = true, isSessionEnded = true)
        _playerState.value = currentState
    }

    companion object {
        private val POSITION_POLLING_INTERVAL = 500.milliseconds
    }
}
