package mega.privacy.android.app.mediaplayer.service

import android.os.Bundle
import androidx.annotation.MainThread
import androidx.annotation.OptIn
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.continuewhereleftoff.CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.PLAYBACK_INFO_SAVE_INTERVAL_MS
import mega.privacy.android.domain.entity.continuewhereleftoff.RecentlyUsedType
import mega.privacy.android.domain.entity.continuewhereleftoff.isPlayedThrough
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetTickerUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveRecentlyUsedMediaItemIfQualifiesUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerStopUseCase
import mega.privacy.android.domain.usecase.mediaplayer.PlayedPastThresholdTracker
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoResumePositionUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.MonitorVideoShuffleEnabledUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.SavePlaybackTimesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.SaveVideoPlaybackInfoUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.SetVideoShuffleEnabledUseCase
import mega.privacy.android.domain.usecase.videosection.SaveVideoRecentlyWatchedUseCase
import mega.privacy.android.feature.mediaplayer.videoplayer.data.VideoPlayQueueBuilder
import mega.privacy.android.feature.mediaplayer.videoplayer.data.model.VideoPlayQueue
import mega.privacy.android.feature.mediaplayer.videoplayer.navigation.VideoPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import timber.log.Timber

/**
 * Hosts the revamped video player's [ExoPlayer] and everything that outlives the screen: the play
 * queue built for a launch, and the streaming server that building it may start.
 *
 * **Bind-only, and silent.** Nothing sends this service a start Intent: callers reach it through a
 * `MediaController` built from its `SessionToken`, and ask it to prepare a launch with the
 * [COMMAND_PREPARE_LAUNCH] session command. Notifications are suppressed by [onUpdateNotification]
 * alone, which is Media3's only route to its notification manager. The audio player is a started
 * foreground service and needs its placeholder-notification machinery for the
 * `startForegroundService` contract; none of that belongs here.
 *
 * The manifest entry still declares the `MediaSessionService` intent filter even though nothing
 * dispatches that action to it: `SessionToken` resolves a `ComponentName` by querying the manifest
 * for that action, and without it the token cannot be constructed at all.
 *
 * Playback still stops when the player screen goes away, because Media3 destroys a bound service
 * once no controller is attached and its sessions are released. No notification, no foreground,
 * no background playback — yet. What has changed is ownership: the queue and the streaming server
 * belong here rather than to a ViewModel, so adding background playback later is a change to this
 * service's lifecycle alone.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class VideoPlayerService : MediaSessionService() {

    @Inject
    lateinit var launchSourceHolder: VideoPlayerLaunchSourceHolder

    @Inject
    lateinit var playQueueBuilder: VideoPlayQueueBuilder

    @Inject
    lateinit var httpServerStopUseCase: HttpServerStopUseCase

    @Inject
    lateinit var monitorVideoShuffleEnabledUseCase: MonitorVideoShuffleEnabledUseCase

    @Inject
    lateinit var setVideoShuffleEnabledUseCase: SetVideoShuffleEnabledUseCase

    @Inject
    lateinit var getVideoResumePositionUseCase: GetVideoResumePositionUseCase

    @Inject
    lateinit var getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase

    @Inject
    lateinit var saveVideoPlaybackInfoUseCase: SaveVideoPlaybackInfoUseCase

    @Inject
    lateinit var savePlaybackTimesUseCase: SavePlaybackTimesUseCase

    @Inject
    lateinit var getTickerUseCase: GetTickerUseCase

    @Inject
    lateinit var saveRecentlyUsedMediaItemIfQualifiesUseCase:
        SaveRecentlyUsedMediaItemIfQualifiesUseCase

    @Inject
    lateinit var saveVideoRecentlyWatchedUseCase: SaveVideoRecentlyWatchedUseCase

    /**
     * Stopping the streaming server has to finish after this service is gone, so it cannot run on
     * [lifecycleScope], which is cancelled before `onDestroy` returns.
     */
    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    /** The queue being built. Held so a second prepare replaces the first rather than racing it. */
    private var queueJob: Job? = null

    /** Which launch this service has already prepared, so a reconnect does not rebuild the queue. */
    private var preparedLaunchId: String? = null

    /**
     * The controller that asked for [preparedLaunchId], so that its disconnect can be told apart
     * from any other controller leaving. Media3 connects controllers of its own for the
     * notification and the system UI, so counting what is left attached would not say whether the
     * screen is gone.
     */
    private var preparingController: MediaSession.ControllerInfo? = null

    /**
     * The launch last taken from the holder, with the id it was taken for.
     *
     * The holder gives a source out once, so without keeping it a build that fails has nothing
     * left to retry from: the entry is gone and the screen stays black for good. Held as one
     * value because the id is only meaningful as the one this source belongs to.
     */
    private var takenLaunch: Pair<String, VideoPlayerLaunchSource>? = null

    /**
     * Whether this service is responsible for stopping the streaming server when it goes away.
     *
     * Two things can have started it: whoever resolved the content URI, which the launch reports
     * with `needStopHttpServer`, and building the queue, which needs the server to resolve the
     * siblings' streams.
     */
    private var ownsStreamingServer = false

    /** The shuffle setting the user last chose; null until it is read or the user changes it. */
    private var shuffleSetting: Boolean? = null

    /** The latest save of [shuffleSetting]. Each save waits for the one before it. */
    private var saveShuffleJob: Job? = null

    /**
     * Whether saved positions are read from the database. Resolved once in `onCreate`, as the live
     * player does; until it resolves, the DataStore record, which is always written, is read.
     */
    private var readPositionsFromDatabase = false

    /**
     * Saved positions in milliseconds by media id, read ahead so that `onMediaItemTransition` seeks
     * inside the callback, before the item plays from 0.
     */
    private var savedPositions: Map<String, Long> = emptyMap()

    /** The read of [savedPositions] for the queue the player holds. */
    private var positionsJob: Job? = null

    /** The read for an item that [savedPositions] does not hold yet. */
    private var resumeJob: Job? = null

    private val resumeListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            resumeJob?.cancel()
            if (mediaItem == null || !resumesOnTransition(reason)) return
            val currentPlayer = player ?: return
            if (seekToSavedPosition(currentPlayer, mediaItem.mediaId, savedPositions)) return
            resumeJob = lifecycleScope.launch {
                val position = resumePositionMs(mediaItem.mediaId)
                savedPositions = savedPositions + (mediaItem.mediaId to position)
                if (position > 0 && currentPlayer.currentMediaItem?.mediaId == mediaItem.mediaId) {
                    currentPlayer.seekTo(position)
                }
            }
        }
    }

    /**
     * Reads ahead the saved positions of [mediaItems] that [savedPositions] does not hold yet,
     * nearest to [currentIndex] first, so that the next and the previous item are ready soonest.
     */
    private fun readSavedPositionsAhead(mediaItems: List<MediaItem>, currentIndex: Int) {
        positionsJob?.cancel()
        positionsJob = lifecycleScope.launch {
            readOrderAround(currentIndex, mediaItems.size)
                .map { mediaItems[it].mediaId }
                .filter { it !in savedPositions }
                .chunked(READ_AHEAD_CHUNK_SIZE)
                .forEach { mediaIds ->
                    val positions = savedPositionsOf(mediaIds.mapNotNull(::videoHandleOf))
                    // Keep what a save added during the read: it is newer than the read value.
                    savedPositions = mediaIds.associateWith { mediaId ->
                        videoHandleOf(mediaId)?.let { positions[it] } ?: 0L
                    } + savedPositions
                }
        }
    }

    private fun clearSavedPositions() {
        positionsJob?.cancel()
        positionsJob = null
        resumeJob?.cancel()
        resumeJob = null
        savedPositions = emptyMap()
    }

    /** Which item of this launch was played past the minimum threshold. Reset for each launch. */
    private var playedPastThresholdTracker = PlayedPastThresholdTracker()

    /** The snapshot last sent to [saveJob], so an unchanged one is not saved again. */
    private var lastSavedPlaybackInfo: MediaPlaybackInfo? = null

    /**
     * The latest save of a position or of Continue where you left off. Each save waits for the one
     * before it, so the list update runs after the position save of the same moment.
     */
    private var saveJob: Job? = null

    /**
     * The last snapshot taken of the current item, with its `mediaId`. When the player leaves an
     * item, the item is saved with the `totalDuration` of this snapshot, because the player already
     * reports the duration of the next item.
     */
    private var lastTrackedSnapshot: Pair<String, MediaPlaybackInfo>? = null

    /** The video playlist of the current launch, saved with each recently watched video. */
    private var launchCollectionId = 0L
    private var launchCollectionTitle: String? = null

    // The live player saves the video on every media item transition, whatever the reason.
    private val recentlyWatchedListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val handle = videoHandleOf(mediaItem?.mediaId) ?: return
            val watchedAt = System.currentTimeMillis().milliseconds.inWholeSeconds
            val collectionId = launchCollectionId
            val collectionTitle = launchCollectionTitle
            applicationScope.launch {
                runCatching {
                    saveVideoRecentlyWatchedUseCase(
                        handle = handle,
                        timestamp = watchedAt,
                        collectionId = collectionId,
                        collectionTitle = collectionTitle,
                    )
                }.onFailure { Timber.e(it, "Failed to save the recently watched video") }
            }
        }
    }

    private val savePositionListener = object : Player.Listener {
        // Saves on every pause: by the user, the screen going to the background, unplugged
        // headphones or lost audio focus.
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady) savePlaybackPosition()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val save = discontinuitySave(
                oldIndex = oldPosition.mediaItemIndex,
                newIndex = newPosition.mediaItemIndex,
                reason = reason,
            )
            when (save) {
                DiscontinuitySave.CurrentItem -> savePlaybackPosition()
                DiscontinuitySave.LeftItem ->
                    saveLeftItem(oldPosition.mediaItem?.mediaId, oldPosition.positionMs)

                null -> Unit
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_ENDED) return
            savePlaybackPosition()
            saveRecentlyUsedItem()
        }
    }

    // Updates the list when the app goes to the background, as the live player does when its
    // screen does.
    private val appBackgroundObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) = saveRecentlyUsedItem()
    }

    /**
     * Adds the current item to Continue where you left off, or removes it, with the rule of
     * [SaveRecentlyUsedMediaItemIfQualifiesUseCase].
     */
    @MainThread
    private fun saveRecentlyUsedItem() {
        val item = player?.let(::recentlyUsedVideo) ?: return
        val previousSave = saveJob
        saveJob = applicationScope.launch {
            previousSave?.join()
            runCatching {
                saveRecentlyUsedMediaItemIfQualifiesUseCase(
                    nodeHandle = item.handle,
                    type = RecentlyUsedType.Video,
                    fileName = item.fileName,
                    durationMs = item.durationMs,
                    positionMs = item.positionMs,
                )
            }.onFailure { Timber.e(it, "Failed to update Continue where you left off") }
        }
    }

    /**
     * Saves the position of the current item with the rules of the live player.
     *
     * @param periodic whether this is the periodic save, which skips a position at or before
     * [CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS]
     */
    @MainThread
    private fun savePlaybackPosition(periodic: Boolean = false) {
        val currentPlayer = player ?: return
        val mediaId = currentPlayer.currentMediaItem?.mediaId ?: return
        val info = playbackSnapshot(currentPlayer, mediaId) ?: return
        lastTrackedSnapshot = mediaId to info
        playedPastThresholdTracker.track(info)
        if (periodic && !savesPeriodically(info)) return
        saveSnapshot(mediaId, info)
    }

    /** Saves [positionMs] as the playback position of the item with [mediaId] that was left. */
    @MainThread
    private fun saveLeftItem(mediaId: String?, positionMs: Long) {
        val leftMediaId = mediaId ?: return
        val info = leftItemSnapshot(lastTrackedSnapshot, leftMediaId, positionMs) ?: return
        lastTrackedSnapshot = null
        saveSnapshot(leftMediaId, info)
    }

    @MainThread
    private fun saveSnapshot(mediaId: String, info: MediaPlaybackInfo) {
        val isStartOfUnplayedItem = playedPastThresholdTracker.isStartOfUnplayedItem(info)
        if (!isSnapshotToSave(info, lastSavedPlaybackInfo, isStartOfUnplayedItem)) return
        lastSavedPlaybackInfo = info
        savedPositions = savedPositions + (mediaId to resumePositionAfterSave(info))
        val previousSave = saveJob
        // The application scope, so the save of a closing player still completes.
        saveJob = applicationScope.launch {
            previousSave?.join()
            runCatching { saveVideoPlaybackInfoUseCase(info) }
                .onFailure { Timber.e(it, "Failed to save the video playback position") }
            runCatching { savePlaybackTimesUseCase() }
                .onFailure { Timber.e(it, "Failed to write the video playback positions") }
        }
    }

    private val shuffleListener = object : Player.Listener {
        // A playlist change is a new or shorter queue, which may now need shuffle on or off.
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            if (reason != Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) return
            player?.let { applyShuffleSetting(it, shuffleSetting) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            val currentPlayer = player ?: return
            val toSave =
                shuffleSettingToSave(currentPlayer, shuffleModeEnabled, shuffleSetting) ?: return
            shuffleSetting = toSave
            val previousSave = saveShuffleJob
            // The application scope, so leaving the player right after the tap keeps the save.
            saveShuffleJob = applicationScope.launch {
                previousSave?.join()
                runCatching { setVideoShuffleEnabledUseCase(toSave) }
                    .onFailure { Timber.e(it, "Failed to save the video shuffle setting") }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Media3 defaults to five seconds back against fifteen forward. The live player sets the
        // back increment so the two buttons move the same distance, and the icons say fifteen.
        val exoPlayer = ExoPlayer.Builder(this)
            .setSeekBackIncrementMs(SEEK_INCREMENT.inWholeMilliseconds)
            .setSeekForwardIncrementMs(SEEK_INCREMENT.inWholeMilliseconds)
            // Asking ExoPlayer to handle audio focus is what makes a call, another app or the
            // audio player stop this one, and the other way round. The audio player service is
            // built the same way. Becoming-noisy pauses when the headphones are pulled out.
            .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exoPlayer.addListener(shuffleListener)
        exoPlayer.addListener(resumeListener)
        exoPlayer.addListener(savePositionListener)
        exoPlayer.addListener(recentlyWatchedListener)
        player = exoPlayer
        ProcessLifecycleOwner.get().lifecycle.addObserver(appBackgroundObserver)
        lifecycleScope.launch {
            getTickerUseCase(PLAYBACK_INFO_SAVE_INTERVAL_MS)
                .catch { Timber.e(it, "Failed to run the periodic video position save") }
                .collect { savePlaybackPosition(periodic = true) }
        }
        lifecycleScope.launch {
            val savedSetting = monitorVideoShuffleEnabledUseCase()
                .catch { Timber.e(it, "Failed to read the video shuffle setting") }
                .firstOrNull() ?: false
            // A tap made while the read was suspended must win over the value read before it.
            if (shuffleSetting == null) shuffleSetting = savedSetting
            player?.let { applyShuffleSetting(it, shuffleSetting) }
        }
        lifecycleScope.launch {
            readPositionsFromDatabase =
                runCatching { getFeatureFlagValueUseCase(ApiFeatures.VideoPlaybackFromDatabase) }
                    .onFailure { Timber.e(it, "Failed to read the video playback source flag") }
                    .getOrDefault(false)
        }
        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setId(SESSION_ID)
            .setCallback(SessionCallback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    /**
     * Deliberately does not call `super`, which is the only route to Media3's notification manager
     * and to the `startForegroundService` it uses to promote this service. Overriding it here is
     * what keeps the player silent.
     */
    override fun onUpdateNotification(session: MediaSession, startInForeground: Boolean) = Unit

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(appBackgroundObserver)
        savePlaybackPosition()
        saveRecentlyUsedItem()
        queueJob?.cancel()
        queueJob = null
        clearSavedPositions()
        preparingController = null
        // Released separately so a failure to release one cannot leave the other held.
        runCatching { mediaSession?.release() }
            .onFailure { Timber.e(it, "Failed to release the video player's MediaSession") }
        mediaSession = null
        runCatching { player?.release() }
            .onFailure { Timber.e(it, "Failed to release the video player") }
        player = null
        stopStreamingServerIfOwned()
        super.onDestroy()
    }

    /**
     * Builds the queue for [launchId] and hands it to the player.
     *
     * The builder emits twice — the tapped video on its own so playback can start, then the whole
     * queue around it — and both emissions come through here. Playback is requested on the first
     * one the player actually takes: asking again on a later one would override a pause the user
     * made while the siblings were still being gathered.
     *
     * Asking for a launch already prepared does nothing, so the owner may ask as often as it
     * likes. A build that failed leaves nothing prepared, which is what makes the next ask retry.
     */
    @MainThread
    private fun prepareLaunch(launchId: String): Boolean {
        if (preparedLaunchId == launchId) return true
        val source = sourceFor(launchId) ?: run {
            Timber.w("No launch source stored for $launchId")
            return false
        }
        preparedLaunchId = launchId
        if (source.needStopHttpServer) ownsStreamingServer = true
        savePlaybackPosition()
        saveRecentlyUsedItem()
        playedPastThresholdTracker = PlayedPastThresholdTracker()
        lastSavedPlaybackInfo = null
        lastTrackedSnapshot = null
        launchCollectionId = source.collectionId ?: 0L
        launchCollectionTitle = source.collectionTitle
        clearSavedPositions()

        queueJob?.cancel()
        var hasPlayed = false
        var hasApplied = false
        queueJob = lifecycleScope.launch {
            // Read before `playQueueBuilder` starts, because it can start the streaming server:
            // if the player closes while the collector waits, the emission that reports
            // `startedStreamingServer` is dropped.
            val firstMediaId = firstMediaIdOf(source)
            val firstPositionMs = resumePositionMs(firstMediaId)
            firstMediaId?.let { savedPositions = savedPositions + (it to firstPositionMs) }
            playQueueBuilder(source)
                .catch { Timber.e(it, "Failed to build the video play queue") }
                .collect { queue ->
                    // Playback is requested on the first queue the player actually takes, so a
                    // failure on the first emission leaves the next one still asking for it.
                    val startPlayback = !hasPlayed
                    val startsOnFirstItem =
                        queue.mediaItems.getOrNull(queue.currentIndex)?.mediaId == firstMediaId
                    val startPositionMs = if (startsOnFirstItem) firstPositionMs else 0L
                    if (applyQueue(queue, startPlayback, startPositionMs)) {
                        readSavedPositionsAhead(queue.mediaItems, queue.currentIndex)
                        hasApplied = true
                        if (startPlayback) hasPlayed = true
                    }
                }
            // Released again so the next ask rebuilds, whether the builder failed or every queue
            // it produced failed to reach the player. Nothing else retries, and leaving it
            // latched strands the screen on black for good. Only this job's own launch is
            // released: the builder completes on the IO dispatcher, so this line runs a dispatch
            // later and a newer launch may already be latched by then.
            if (!hasApplied && preparedLaunchId == launchId) preparedLaunchId = null
        }
        return true
    }

    /**
     * The launch for [launchId], taken from the holder the first time and kept after that so a
     * rebuild has something to work from.
     */
    @MainThread
    private fun sourceFor(launchId: String): VideoPlayerLaunchSource? {
        takenLaunch?.let { (takenId, source) -> if (takenId == launchId) return source }
        return launchSourceHolder.consume(launchId)?.also { takenLaunch = launchId to it }
    }

    /** The saved position of the item with [mediaId], or 0 when it has none or cannot be read. */
    private suspend fun resumePositionMs(mediaId: String?): Long {
        val handle = videoHandleOf(mediaId) ?: return 0L
        return savedPositionsOf(listOf(handle))[handle] ?: 0L
    }

    /** The saved positions in milliseconds of [handles], or an empty map if they cannot be read. */
    private suspend fun savedPositionsOf(handles: List<Long>): Map<Long, Long> {
        if (handles.isEmpty()) return emptyMap()
        return try {
            getVideoResumePositionUseCase(handles, readPositionsFromDatabase)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to read the saved video positions")
            emptyMap()
        }
    }

    /** The media id the queue builder gives the video that was tapped. */
    private fun firstMediaIdOf(source: VideoPlayerLaunchSource): String? =
        source.handle.toString()
            .takeUnless { source.sourceType == VideoPlayerLaunchSourceType.External }

    /** @return whether the player took the queue. */
    @MainThread
    private fun applyQueue(
        queue: VideoPlayQueue,
        startPlayback: Boolean,
        startPositionMs: Long,
    ): Boolean {
        // Recorded before anything else can fail: the server is already running by this point, and
        // losing the fact that this player started it leaves it up for the rest of the process.
        if (queue.startedStreamingServer) ownsStreamingServer = true
        val currentPlayer = player ?: return false
        return runCatching {
            applyVideoSources(currentPlayer, queue.mediaItems, queue.currentIndex, startPositionMs)
            if (startPlayback) currentPlayer.play()
        }
            .onFailure { Timber.e(it, "Failed to hand the play queue to the player") }
            .isSuccess
    }

    /**
     * Drops the launch once the screen that asked for it is gone.
     *
     * Media3 destroys this service when no controller is left attached, but it does so
     * asynchronously after the unbind, and the queue is built on [lifecycleScope] rather than on
     * the screen's scope. Left to run, a build still in flight would reach [applyQueue] inside
     * that window and start playing to nobody. Before the queue moved here it was cancelled with
     * the screen, so nothing had to close this window.
     *
     * The streaming server is deliberately not released here: whoever started it still needs it
     * stopped, which [onDestroy] does.
     */
    @MainThread
    private fun abandonLaunch() {
        savePlaybackPosition()
        saveRecentlyUsedItem()
        preparingController = null
        queueJob?.cancel()
        queueJob = null
        clearSavedPositions()
        // Cleared so a controller that connects later rebuilds from the launch still held in
        // takenLaunch rather than finding this one latched and showing black.
        preparedLaunchId = null
        // Emptied as well as paused. The session stays active until the service is destroyed, and
        // it is this process's most recent one, so a headset or bluetooth play button still routes
        // here — with no notification to stop it, because this service publishes none. Nothing
        // plays from an empty timeline.
        runCatching {
            player?.pause()
            player?.clearMediaItems()
        }.onFailure { Timber.e(it, "Failed to stop the video player after the screen left") }
    }

    @MainThread
    private fun stopStreamingServerIfOwned() {
        if (!ownsStreamingServer) return
        ownsStreamingServer = false
        applicationScope.launch {
            runCatching { httpServerStopUseCase() }
                .onFailure { Timber.e(it, "Failed to stop the streaming server") }
        }
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult =
            if (controller.packageName == packageName) {
                // The default result does not carry custom commands, so prepare would be rejected
                // before it reached onCustomCommand.
                MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(
                        MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                            .add(SessionCommand(COMMAND_PREPARE_LAUNCH, Bundle.EMPTY))
                            .build()
                    )
                    .build()
            } else {
                MediaSession.ConnectionResult.reject()
            }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction != COMMAND_PREPARE_LAUNCH) {
                return super.onCustomCommand(session, controller, customCommand, args)
            }
            val launchId = args.getString(KEY_LAUNCH_ID)
            if (launchId.isNullOrEmpty()) {
                Timber.w("Prepare command carried no launch id")
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE))
            }
            preparingController = controller
            val result = if (prepareLaunch(launchId)) {
                SessionResult.RESULT_SUCCESS
            } else {
                SessionResult.RESULT_ERROR_BAD_VALUE
            }
            return Futures.immediateFuture(SessionResult(result))
        }

        override fun onDisconnected(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ) {
            if (controller == preparingController) abandonLaunch()
        }
    }

    internal companion object {
        /** Custom session command asking this service to build and play the queue for a launch. */
        const val COMMAND_PREPARE_LAUNCH = "mega.video_player.PREPARE_LAUNCH"

        /** Bundle key carrying the launch id of [COMMAND_PREPARE_LAUNCH]. */
        const val KEY_LAUNCH_ID = "launch_id"

        /**
         * Distinguishes this session from the audio player's.
         *
         * Media3 requires session IDs to be unique within a process and defaults them to the
         * empty string, so two services that both take the default cannot coexist: the second
         * one throws in its constructor. `AudioPlayerService` is already created before this
         * one whenever the Compose mini player is on screen, because its `MediaController`
         * binds with `BIND_AUTO_CREATE` even with nothing playing.
         */
        private const val SESSION_ID = "video_player"

        /**
         * What the live player's rewind and fast-forward buttons move by.
         *
         * The buttons say so too: `VideoPlayerTransportControls` draws `FifteenBackward` and
         * `FifteenForward` and labels them "15 seconds". Change this and those have to follow.
         */
        private val SEEK_INCREMENT = 15.seconds
    }
}

/**
 * Grows the timeline around the item already playing when it can, and replaces it otherwise.
 *
 * `setMediaItems` resets the player to idle even when the item it lands on is the one already on
 * screen, which costs a re-buffer and a visible stall. The full queue normally arrives while the
 * tapped video is playing alone, so the siblings go in around it with `addMediaItems` instead and
 * nothing on screen changes. The replacement path is still needed for the first call, and for a
 * rebuild that moves the player onto a different item.
 *
 * Top-level rather than a member so the branch it picks can be tested against a mock [Player],
 * the way [buildAudioMediaSourceFactory] is for the audio player. It reads nothing but its
 * arguments. [VideoPlayerService] calls it on the main thread.
 */
@VisibleForTesting
internal fun applyVideoSources(
    target: Player,
    mediaItems: List<MediaItem>,
    startIndex: Int,
    startPositionMs: Long = 0L,
) {
    if (mediaItems.isEmpty()) return
    val index = startIndex.coerceIn(0, mediaItems.lastIndex)
    // Clamping keeps the player alive, but an index this far off is a caller bug — a stale one
    // from a queue that has since been rebuilt, say — and silently starting the wrong video would
    // hide it.
    if (index != startIndex) {
        Timber.w("Start index $startIndex is outside a queue of ${mediaItems.size}; using $index")
    }
    if (target.mediaItemCount == 1 &&
        target.currentMediaItem?.mediaId == mediaItems[index].mediaId &&
        target.playbackState != Player.STATE_IDLE
    ) {
        if (index > 0) target.addMediaItems(0, mediaItems.subList(0, index))
        val afterCurrent = index + 1
        if (afterCurrent < mediaItems.size) {
            target.addMediaItems(afterCurrent, mediaItems.subList(afterCurrent, mediaItems.size))
        }
        return
    }
    // A clamped index lands on another item, which the position does not belong to.
    target.setMediaItems(mediaItems, index, if (index == startIndex) startPositionMs else 0L)
    target.prepare()
}

/**
 * Puts the shuffle mode of [target] in line with [setting], as the live player does: on when the
 * setting is on and the queue has at least [MINIMUM_SHUFFLE_QUEUE_SIZE] items, off otherwise.
 * Nothing changes before the setting is read or while the player holds no queue.
 */
@VisibleForTesting
internal fun applyShuffleSetting(target: Player, setting: Boolean?) {
    if (setting == null || target.mediaItemCount == 0) return
    val shouldShuffle = setting && target.mediaItemCount >= MINIMUM_SHUFFLE_QUEUE_SIZE
    if (target.shuffleModeEnabled != shouldShuffle) target.shuffleModeEnabled = shouldShuffle
}

/**
 * The setting to save now that the shuffle mode of [target] is [enabled], or null when there is
 * nothing to save. A change on a queue too short to shuffle came from [applyShuffleSetting] rather
 * than from the user, and must not be saved, so that a longer queue is shuffled again.
 */
@VisibleForTesting
internal fun shuffleSettingToSave(target: Player, enabled: Boolean, setting: Boolean?): Boolean? =
    enabled.takeIf { target.mediaItemCount >= MINIMUM_SHUFFLE_QUEUE_SIZE && it != setting }

/** The smallest queue the live player shuffles. */
private const val MINIMUM_SHUFFLE_QUEUE_SIZE = 3

/**
 * The node handle that a queue item is saved under, or null for an item that has none, such as a
 * video from another app, whose media id is not a number.
 */
@VisibleForTesting
internal fun videoHandleOf(mediaId: String?): Long? =
    mediaId?.toLongOrNull()?.takeIf { it != MediaPlaybackInfo.INVALID_MEDIA_HANDLE }

/** Indices of a queue of [size] from [index] outward: index, index + 1, index - 1, … */
@VisibleForTesting
internal fun readOrderAround(index: Int, size: Int): List<Int> {
    if (size <= 0) return emptyList()
    val start = index.coerceIn(0, size - 1)
    return buildList {
        add(start)
        var step = 1
        while (start + step < size || start - step >= 0) {
            if (start + step < size) add(start + step)
            if (start - step >= 0) add(start - step)
            step++
        }
    }
}

/**
 * Seeks [target] to the position [savedPositions] holds for [mediaId], when it holds one.
 *
 * @return whether [savedPositions] held the item, so that no read is needed
 */
@VisibleForTesting
internal fun seekToSavedPosition(
    target: Player,
    mediaId: String,
    savedPositions: Map<String, Long>,
): Boolean {
    val position = savedPositions[mediaId] ?: return false
    if (position > 0) target.seekTo(position)
    return true
}

/**
 * Whether moving to an item for [reason] resumes it from its saved position, as the live player
 * does. The first item takes its position from `setMediaItems`, and a repeat restarts the same
 * item from 0.
 */
@VisibleForTesting
internal fun resumesOnTransition(reason: Int): Boolean =
    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
        reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK

/**
 * The snapshot of the item with [mediaId] that [target] plays, or null when [mediaId] has no node
 * handle or the duration of [target] is not known yet.
 */
@VisibleForTesting
internal fun playbackSnapshot(target: Player, mediaId: String): MediaPlaybackInfo? {
    val handle = videoHandleOf(mediaId) ?: return null
    val duration = target.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return null
    return MediaPlaybackInfo(
        mediaHandle = handle,
        totalDuration = duration,
        currentPosition = target.currentPosition,
        mediaType = MediaType.Video,
    )
}

/**
 * The position that a read returns after [info] is saved: 0 when the save drops it, because it is
 * at or before [CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS] or the item is played through.
 */
@VisibleForTesting
internal fun resumePositionAfterSave(info: MediaPlaybackInfo): Long =
    if (
        info.currentPosition <= CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS ||
        isPlayedThrough(info.totalDuration - info.currentPosition)
    ) 0L else info.currentPosition

/** What Continue where you left off needs to know about the current item. */
internal data class RecentlyUsedVideo(
    val handle: Long,
    val fileName: String,
    val durationMs: Long,
    val positionMs: Long,
)

/**
 * The current item of [target] for Continue where you left off, or null when [target] has no
 * current item or the item has no node handle. [RecentlyUsedVideo.fileName] is the `displayTitle`,
 * which the queue sets to the node name.
 */
@VisibleForTesting
internal fun recentlyUsedVideo(target: Player): RecentlyUsedVideo? {
    val item = target.currentMediaItem ?: return null
    val handle = videoHandleOf(item.mediaId) ?: return null
    return RecentlyUsedVideo(
        handle = handle,
        fileName = item.mediaMetadata.displayTitle?.toString().orEmpty(),
        durationMs = target.duration,
        positionMs = target.currentPosition,
    )
}

/**
 * The snapshot of the item with [mediaId] that the player has left at [positionMs], with the
 * `totalDuration` of [tracked], or null when [tracked] is null or belongs to another item.
 */
@VisibleForTesting
internal fun leftItemSnapshot(
    tracked: Pair<String, MediaPlaybackInfo>?,
    mediaId: String,
    positionMs: Long,
): MediaPlaybackInfo? =
    tracked?.takeIf { it.first == mediaId }?.second?.copy(currentPosition = positionMs)

/**
 * Whether the periodic save saves [info]. A position at or before
 * [CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS] is skipped, as in the live player.
 */
@VisibleForTesting
internal fun savesPeriodically(info: MediaPlaybackInfo): Boolean =
    info.currentPosition > CWLO_MINIMUM_PLAYBACK_THRESHOLD_MS

/**
 * Whether [info] is saved. It is not saved when it is the start of an item that has not played
 * past the threshold ([isStartOfUnplayedItem]), or when it is the same as [lastSaved].
 */
@VisibleForTesting
internal fun isSnapshotToSave(
    info: MediaPlaybackInfo,
    lastSaved: MediaPlaybackInfo?,
    isStartOfUnplayedItem: Boolean,
): Boolean = !isStartOfUnplayedItem && info != lastSaved

/** The item that a position change saves. */
internal enum class DiscontinuitySave { CurrentItem, LeftItem }

/**
 * The item to save after a position change with [reason] from the item at [oldIndex] to the item
 * at [newIndex], or null when the live player does not save after [reason].
 */
@VisibleForTesting
internal fun discontinuitySave(oldIndex: Int, newIndex: Int, reason: Int): DiscontinuitySave? =
    when {
        reason !in SAVED_DISCONTINUITY_REASONS -> null
        oldIndex == newIndex -> DiscontinuitySave.CurrentItem
        else -> DiscontinuitySave.LeftItem
    }

/**
 * The position changes after which the live player saves the position: a seek, a skip or a move
 * to another item.
 */
private val SAVED_DISCONTINUITY_REASONS = setOf(
    Player.DISCONTINUITY_REASON_SEEK,
    Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT,
    Player.DISCONTINUITY_REASON_AUTO_TRANSITION,
    Player.DISCONTINUITY_REASON_SKIP,
    Player.DISCONTINUITY_REASON_REMOVE,
)

/**
 * How many saved positions one read-ahead step reads, so that `savedPositions` gets the nearest
 * items without waiting for the whole queue.
 */
private const val READ_AHEAD_CHUNK_SIZE = 20
