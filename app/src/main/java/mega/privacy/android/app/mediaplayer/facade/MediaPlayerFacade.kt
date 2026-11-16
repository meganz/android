package mega.privacy.android.app.mediaplayer.facade

import android.app.ActivityManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Player.STATE_ENDED
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.RepeatModeUtil.REPEAT_TOGGLE_MODE_ALL
import androidx.media3.common.util.RepeatModeUtil.REPEAT_TOGGLE_MODE_ONE
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.util.EventLogger
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import androidx.media3.ui.PlayerNotificationManager
import androidx.media3.ui.PlayerView
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.flowOf
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.mediaplayer.MediaMegaPlayer
import mega.privacy.android.app.mediaplayer.gateway.MediaPlayerGateway
import mega.privacy.android.app.mediaplayer.model.MediaPlaySources
import mega.privacy.android.app.mediaplayer.model.PlayerNotificationCreatedParams
import mega.privacy.android.app.mediaplayer.model.SpeedPlaybackItem
import mega.privacy.android.app.mediaplayer.service.MediaPlayerCallback
import mega.privacy.android.app.mediaplayer.service.MetadataExtractor
import mega.privacy.android.app.utils.Constants.INVALID_VALUE
import mega.privacy.android.domain.entity.mediaplayer.RepeatToggleMode
import mega.privacy.android.domain.monitoring.CrashReporter
import mega.privacy.android.feature.mediaplayer.data.mapper.ExoPlayerRepeatModeMapper
import mega.privacy.android.feature.mediaplayer.data.mapper.RepeatToggleModeByExoPlayerMapper
import mega.privacy.android.icon.pack.R
import mega.privacy.mobile.analytics.event.VideoBufferingExceeded_1_SecondEvent
import timber.log.Timber
import javax.inject.Inject

/**
 * The implementation of MediaPlayerGateway
 */
@OptIn(UnstableApi::class, ExperimentalApi::class)
class MediaPlayerFacade @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crashReporter: CrashReporter,
    private val repeatToggleModeMapper: RepeatToggleModeByExoPlayerMapper,
    private val exoPlayerRepeatModeMapper: ExoPlayerRepeatModeMapper,
    private val simpleCache: SimpleCache?,
) : MediaPlayerGateway {

    private lateinit var exoPlayer: ExoPlayer
    private var player: MediaMegaPlayer? = null
    private lateinit var trackSelector: DefaultTrackSelector
    private var playerNotificationManager: PlayerNotificationManager? = null
    private var notificationDismissed = false

    @Volatile
    private var isSubtitleHidden = false

    /** The play order to restore if a rebuild leaves the same media ids, with the ids it covers. */
    @Volatile
    private var playOrderBeforeSubtitle: Pair<ShuffleOrder, List<String>>? = null

    @Volatile
    private var hasSwitchTrackOnInit = false

    private val bandwidthMeter = DefaultBandwidthMeter.Builder(context).build()

    private val loggingTransferListener = LoggingTransferListener(bandwidthMeter)

    private val upstreamDataSourceFactory by lazy {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(5_000)
            .setReadTimeoutMs(5_000)
        DefaultDataSource.Factory(context, httpFactory).setTransferListener(loggingTransferListener)
    }

    private val cacheEventListener = object : CacheDataSource.EventListener {
        override fun onCachedBytesRead(cacheSizeBytes: Long, cachedBytesRead: Long) {
            Timber.d("[Cache] HIT: read ${cachedBytesRead / 1024} KB from disk (cache total: ${cacheSizeBytes / 1024 / 1024} MB)")
        }

        override fun onCacheIgnored(reason: Int) {
            val reasonText = when (reason) {
                CacheDataSource.CACHE_IGNORED_REASON_ERROR -> "cache read/write error, falling back to upstream"
                CacheDataSource.CACHE_IGNORED_REASON_UNSET_LENGTH -> "unset length, cache bypassed"
                else -> "unknown reason ($reason)"
            }
            Timber.d("[Cache] IGNORED: $reasonText")
        }
    }

    private val dataSourceFactory by lazy {
        val cache = simpleCache
        if (cache != null) {
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(upstreamDataSourceFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                .setEventListener(cacheEventListener)
        } else {
            upstreamDataSourceFactory
        }
    }

    private val mediaSourceFactory by lazy {
        ProgressiveMediaSource.Factory(dataSourceFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(2))
    }

    private var bufferingStartTime: Long = 0L
    private var hasLargeCluster = false
    private var playerCallback: MediaPlayerCallback? = null

    private fun buildLoadControl(): DefaultLoadControl {
        val isLowRam =
            context.getSystemService(ActivityManager::class.java)?.isLowRamDevice ?: false
        return if (isLowRam) {
            DefaultLoadControl.Builder()
                .setTargetBufferBytes(LOW_RAM_TARGET_BUFFER_BYTES)
                .setPrioritizeTimeOverSizeThresholds(false)
                .setBufferDurationsMs(
                    LOW_RAM_MIN_BUFFER_MS,
                    LOW_RAM_MAX_BUFFER_MS,
                    LOW_RAM_BUFFER_FOR_PLAYBACK_MS,
                    LOW_RAM_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
                )
                .build()
        } else {
            DefaultLoadControl() // Normal devices: use ExoPlayer default buffers (50 s)
        }
    }

    override fun createPlayer(
        shuffleEnabled: Boolean?,
        shuffleOrder: ShuffleOrder?,
        repeatToggleMode: RepeatToggleMode,
        nameChangeCallback: (title: String?, artist: String?, album: String?) -> Unit,
        mediaPlayerCallback: MediaPlayerCallback,
    ): ExoPlayer {
        this.playerCallback = mediaPlayerCallback
        trackSelector = DefaultTrackSelector(context)
        val renderersFactory = LegacySubtitleRenderersFactory(context).setExtensionRendererMode(
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        )
        exoPlayer = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(buildLoadControl())
            .setSeekBackIncrementMs(INCREMENT_TIME_IN_MS)
            .build().apply {
                addListener(MetadataExtractor { title, artist, album ->
                    crashReporter.log("playing item: ${player?.currentMediaItem?.mediaId}")
                    nameChangeCallback(title, artist, album)
                })
                addListener(object : Player.Listener {
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        mediaPlayerCallback.onMediaItemTransitionCallback(
                            handle = mediaItem?.mediaId,
                            isUpdateName = reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
                        )
                        hasSwitchTrackOnInit = false
                        hasLargeCluster = false
                    }

                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                        mediaPlayerCallback.onShuffleModeEnabledChangedCallback(shuffleModeEnabled)
                    }

                    override fun onRepeatModeChanged(repeatMode: Int) {
                        mediaPlayerCallback.onRepeatModeChangedCallback(
                            repeatToggleModeMapper(
                                repeatMode
                            )
                        )
                    }

                    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                        mediaPlayerCallback.onPlayWhenReadyChangedCallback(playWhenReady, reason)
                        if (playWhenReady && notificationDismissed) {
                            playerNotificationManager?.setPlayer(player)
                            notificationDismissed = false
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        startSavingBufferingState(playbackState)
                        mediaPlayerCallback.onPlaybackStateChangedCallback(playbackState)
                    }

                    override fun onPositionDiscontinuity(
                        oldPosition: Player.PositionInfo,
                        newPosition: Player.PositionInfo,
                        reason: Int,
                    ) {
                        when (reason) {
                            Player.DISCONTINUITY_REASON_SEEK,
                            Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT,
                            Player.DISCONTINUITY_REASON_AUTO_TRANSITION,
                            Player.DISCONTINUITY_REASON_SKIP,
                            Player.DISCONTINUITY_REASON_REMOVE,
                                -> if (oldPosition.mediaItemIndex == newPosition.mediaItemIndex) {
                                mediaPlayerCallback.onPlaybackPositionJumpedCallback()
                            } else {
                                mediaPlayerCallback.onMediaItemLeftCallback(
                                    handle = oldPosition.mediaItem?.mediaId,
                                    positionMs = oldPosition.positionMs,
                                )
                            }

                            else -> {}
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        Timber.e(error)
                        mediaPlayerCallback.onPlayerErrorCallback(error.errorCode)
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        super.onVideoSizeChanged(videoSize)
                        mediaPlayerCallback.onVideoSizeCallback(videoSize.width, videoSize.height)
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        val availableTrackTypes = (0 until exoPlayer.rendererCount).map {
                            exoPlayer.getRendererType(it)
                        }.filter { tracks.isTypeSelected(it) }

                        if (availableTrackTypes.any { it == C.TRACK_TYPE_TEXT }.not()
                            && tracks.isTypeSupported(C.TRACK_TYPE_TEXT)
                        ) {
                            switchRendererToTextTrackType()
                        }

                        if (tracks.containsType(C.TRACK_TYPE_VIDEO)
                            && !tracks.isTypeSelected(C.TRACK_TYPE_VIDEO)
                        ) {
                            mediaPlayerCallback.onVideoNotRenderedCallback()
                        }
                    }
                })
                addAnalyticsListener(object :
                    EventLogger("MediaPlayer") {
                    override fun logd(msg: String) {
                        Timber.d(msg)
                    }

                    override fun loge(msg: String) {
                        Timber.e(msg)
                    }
                })
                this.repeatMode = convertToRepeatMode(repeatToggleMode)
            }
        shuffleEnabled?.let {
            exoPlayer.shuffleModeEnabled = it
        }
        shuffleOrder?.let {
            exoPlayer.shuffleOrder = it
        }
        playOrderBeforeSubtitle = null
        player = MediaMegaPlayer(exoPlayer)
        playerNotificationManager?.setPlayer(player)
        return exoPlayer
    }

    private fun startSavingBufferingState(playbackState: Int) {
        when (playbackState) {
            Player.STATE_BUFFERING -> {
                bufferingStartTime = System.currentTimeMillis()
            }

            Player.STATE_READY -> {
                if (bufferingStartTime > 0) {
                    val bufferingDuration = System.currentTimeMillis() - bufferingStartTime
                    val bufferedAheadMs = exoPlayer.bufferedPosition - exoPlayer.currentPosition
                    // Large-cluster detection: for WebM/MKV files with large Matroska clusters,
                    // ExoPlayer must read an entire cluster (~50 s) before bufferedDurationUs
                    // becomes non-zero, so bufferedAheadMs at STATE_READY is ~50,000 ms instead
                    // of the normal ~2,500–5,000 ms target.
                    // We also require bufferingDuration to be long, because small files may be
                    // fully cached on disk — cluster parsing from cache is near-instant even for
                    // large clusters, so those seeks do not cause a noticeable delay.
                    if (!hasLargeCluster
                        && bufferedAheadMs > LARGE_CLUSTER_THRESHOLD_MS
                        && bufferingDuration > LARGE_CLUSTER_MIN_BUFFERING_MS
                    ) {
                        hasLargeCluster = true
                        Timber.d("LARGE_CLUSTER_DETECTED: bufferedAheadMs=$bufferedAheadMs, bufferingDuration=${bufferingDuration}ms")
                        playerCallback?.onLargeClusterSeekWarning()
                    }
                    if (bufferingDuration > 1000) {
                        logBufferingEvent(bufferingDuration)
                    }
                    bufferingStartTime = 0L
                }
            }
        }
    }

    private fun logBufferingEvent(duration: Long) {
        val seconds = duration / 1000.0
        Analytics.tracker.trackEvent(VideoBufferingExceeded_1_SecondEvent)
        Timber.d("Buffering > 1s detected: %.2f s".format(seconds))
    }

    private fun switchRendererToTextTrackType() {
        // Guard against running more than once: this method only enables the text renderer on
        // first track detection. Subsequent subtitle visibility changes are handled exclusively
        // by showSubtitle() / hideSubtitle() via trackSelector.parameters, so isSubtitleHidden
        // no longer needs to be checked here.
        if (hasSwitchTrackOnInit) return
        val mappedTrackInfo = trackSelector.currentMappedTrackInfo
        val mediaUri = exoPlayer.currentMediaItem?.localConfiguration?.uri
        if (mappedTrackInfo != null) {
            (0 until mappedTrackInfo.rendererCount).firstOrNull {
                mappedTrackInfo.getRendererType(it) == C.TRACK_TYPE_TEXT
            }?.let {
                Timber.d("SwitchTrackInfo: Switch renderer to text track type, the media uri: $mediaUri")
                val parameters = trackSelector.parameters.buildUpon()
                    .setRendererDisabled(it, false)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .build()
                trackSelector.setParameters(parameters)
            }
                ?: Timber.d("SwitchTrackInfo: There is no text track type found, the media uri: $mediaUri")
        } else {
            Timber.d("SwitchTrackInfo: There is no mapped track info found, the media uri: $mediaUri")
        }
        if (!hasSwitchTrackOnInit) {
            hasSwitchTrackOnInit = true
        }
    }

    override fun createPlayerControlNotification(playerNotificationParams: PlayerNotificationCreatedParams) {
        with(playerNotificationParams) {
            playerNotificationManager = PlayerNotificationManager.Builder(
                context,
                notificationId,
                channelId
            ).setChannelNameResourceId(channelNameResourceId)
                .setChannelDescriptionResourceId(channelDescriptionResourceId)
                .setMediaDescriptionAdapter(object :
                    PlayerNotificationManager.MediaDescriptionAdapter {
                    override fun getCurrentContentTitle(player: Player): String =
                        metadata.value?.title ?: metadata.value?.nodeName ?: ""

                    override fun createCurrentContentIntent(player: Player): PendingIntent? =
                        pendingIntent

                    override fun getCurrentContentText(player: Player): String =
                        metadata.value?.artist ?: ""

                    override fun getCurrentLargeIcon(
                        player: Player,
                        callback: PlayerNotificationManager.BitmapCallback,
                    ): Bitmap? {
                        val thumbnail = thumbnail.value
                        if (thumbnail == null || !thumbnail.exists()) {
                            return ContextCompat.getDrawable(
                                context,
                                R.drawable.ic_default_audio_cover
                            )?.toBitmap()
                        }
                        return BitmapFactory.decodeFile(
                            thumbnail.absolutePath,
                            BitmapFactory.Options()
                        )
                    }
                })
                .setNotificationListener(object : PlayerNotificationManager.NotificationListener {
                    override fun onNotificationPosted(
                        notificationId: Int,
                        notification: Notification,
                        ongoing: Boolean,
                    ) {
                        onNotificationPostedCallback(notificationId, notification, ongoing)
                    }

                    override fun onNotificationCancelled(
                        notificationId: Int,
                        dismissedByUser: Boolean,
                    ) {
                        if (dismissedByUser) {
                            playerNotificationManager?.setPlayer(null)
                            notificationDismissed = true
                            onNotificationCancelledCallback()
                        }
                    }
                })
                .build().apply {
                    setSmallIcon(smallIcon)
                    setUseChronometer(useChronometer)
                    setUseNextActionInCompactView(useNextActionInCompactView)
                    setUsePreviousActionInCompactView(usePreviousActionInCompactView)
                    setPlayer(player ?: ExoPlayer.Builder(context).build())
                }
        }
    }

    override fun getCurrentMediaItem(): MediaItem? = player?.currentMediaItem

    override fun getCurrentItemDuration(): Long = player?.duration ?: 0

    override fun mediaPlayerIsPlaying(): Boolean =
        player?.playWhenReady == true && player?.playbackState != STATE_ENDED

    override fun mediaPlayerRetry(isRetry: Boolean) {
        if (isRetry) {
            prepareIfIdle()
        }
    }

    override fun prepareIfIdle() {
        if (player?.playbackState == STATE_IDLE) {
            player?.prepare()
        }
    }

    override fun setShuffleOrder(newShuffleOrder: ShuffleOrder) {
        playOrderBeforeSubtitle = null
        if (exoPlayer.shuffleModeEnabled && newShuffleOrder.length > 2) {
            runCatching {
                exoPlayer.shuffleOrder = newShuffleOrder
            }.recover {
                Timber.e(it)
            }
        }
    }

    override fun setShuffleEnabled(enabled: Boolean) {
        if (!::exoPlayer.isInitialized) return
        playOrderBeforeSubtitle = null
        exoPlayer.shuffleModeEnabled = enabled
        if (enabled) {
            runCatching {
                exoPlayer.shuffleOrder = ShuffleOrder.DefaultShuffleOrder(
                    exoPlayer.mediaItemCount,
                    System.currentTimeMillis()
                )
            }.onFailure { Timber.e(it, "Failed to install a shuffle order") }
        }
    }

    override fun setPlaybackOrderIndices(order: List<Int>) {
        if (!::exoPlayer.isInitialized) return
        runCatching {
            val itemCount = exoPlayer.mediaItemCount
            if (exoPlayer.shuffleModeEnabled &&
                order.size == itemCount &&
                order.toSet().size == itemCount
            ) {
                val newOrder = ShuffleOrder.DefaultShuffleOrder(
                    order.toIntArray(),
                    System.currentTimeMillis()
                )
                exoPlayer.shuffleOrder = newOrder
                // A later rebuild re-adds the items at random slots; the stash is what puts
                // this order back.
                playOrderBeforeSubtitle = newOrder to currentMediaIds()
            } else {
                Timber.w(
                    "Play order not installed: shuffle=${exoPlayer.shuffleModeEnabled}, " +
                            "order=${order.size}, distinct=${order.toSet().size}, items=$itemCount"
                )
            }
        }.onFailure { Timber.e(it, "Failed to install the play order") }
    }

    override fun isShuffleEnabled(): Boolean =
        ::exoPlayer.isInitialized && exoPlayer.shuffleModeEnabled

    override fun playerItemCount(): Int =
        if (::exoPlayer.isInitialized) exoPlayer.mediaItemCount else 0

    override fun playbackOrderIndices(): List<Int> = buildList {
        if (!::exoPlayer.isInitialized) return@buildList
        val timeline = exoPlayer.currentTimeline
        if (timeline.isEmpty) return@buildList
        val shuffled = exoPlayer.shuffleModeEnabled
        var index = timeline.getFirstWindowIndex(shuffled)
        // REPEAT_MODE_OFF whatever the player's own mode is, so the walk ends at the last item.
        while (index != C.INDEX_UNSET) {
            add(index)
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffled)
        }
    }

    override fun getCurrentPlayingPosition(): Long = exoPlayer.currentPosition

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        player?.playWhenReady = playWhenReady
    }

    override fun getPlayWhenReady(): Boolean = player?.playWhenReady == true

    override fun mediaItemRemoved(index: Int): String? =
        player?.let { player ->
            crashReporter.log(
                "playingItem: ${player.currentMediaItem?.mediaId}, " +
                        "playing item index:${player.currentMediaItemIndex}, " +
                        "play sources size: ${player.mediaItemCount}, removed item: $index"
            )

            var result: String? = null
            if (index < player.mediaItemCount) {
                val nextIndex = player.nextMediaItemIndex
                crashReporter.log(
                    "nextIndex is $nextIndex, play sources size: ${player.mediaItemCount}"
                )
                if (nextIndex != C.INDEX_UNSET) {
                    if (nextIndex < player.mediaItemCount)
                        result = player.getMediaItemAt(nextIndex).mediaId
                }
                player.removeMediaItem(index)
                crashReporter.log("next media id: $result")
            }
            result
        }

    override fun playerPrepare() {
        player?.prepare()
    }

    override fun playerStop() {
        player?.stop()
    }

    override fun playerRelease() {
        playerCallback = null
        player?.release()
        if (::exoPlayer.isInitialized) {
            exoPlayer.release()
        }
        hasSwitchTrackOnInit = false
        playOrderBeforeSubtitle = null
    }

    override fun playerSeekTo(index: Int) {
        player?.seekTo(index, 0)
    }

    override fun playerSeekToPositionInMs(positionInMs: Long) {
        player?.seekTo(positionInMs)
    }

    private fun currentMediaIds() =
        (0 until exoPlayer.mediaItemCount).map { exoPlayer.getMediaItemAt(it).mediaId }

    override fun buildPlaySources(mediaPlaySources: MediaPlaySources) {
        with(mediaPlaySources) {
            runCatching {
                val stashed = playOrderBeforeSubtitle
                playOrderBeforeSubtitle = null

                val mediaSources = convertMediaItemsToMediaSources(mediaItems)

                if (newIndexForCurrentItem == INVALID_VALUE) {
                    exoPlayer.setMediaSources(mediaSources)
                } else {
                    val oldIndexForCurrentItem = exoPlayer.currentMediaItemIndex
                    val oldItemsCount = exoPlayer.mediaItemCount

                    if (oldIndexForCurrentItem >= -1 && oldItemsCount >= 0) {
                        // Ranges, not one call per item: the player rebuilds its timeline on
                        // every call, and a few thousand items exhaust the heap that way.
                        // Remove items after the current item
                        if (oldItemsCount > oldIndexForCurrentItem + 1) {
                            exoPlayer.removeMediaItems(oldIndexForCurrentItem + 1, oldItemsCount)
                        }
                        // Remove items before the current item
                        if (oldIndexForCurrentItem > 0) {
                            exoPlayer.removeMediaItems(0, oldIndexForCurrentItem)
                        }
                    }

                    if (newIndexForCurrentItem in mediaSources.indices) {
                        if (newIndexForCurrentItem > 0) {
                            exoPlayer.addMediaSources(
                                0,
                                mediaSources.subList(0, newIndexForCurrentItem)
                            )
                        }
                        if (mediaSources.size > newIndexForCurrentItem + 1) {
                            exoPlayer.addMediaSources(
                                mediaSources.subList(newIndexForCurrentItem + 1, mediaSources.size)
                            )
                        }
                    }
                }

                // Adding an item back gives it a random slot.
                val (oldOrder, oldIds) = stashed ?: return@runCatching
                if (currentMediaIds() == oldIds) {
                    exoPlayer.shuffleOrder = oldOrder
                    playOrderBeforeSubtitle = stashed
                }
            }.onFailure { e ->
                Timber.e(e, "Error building play sources")
                e.message?.let {
                    crashReporter.log(it)
                }
            }
        }
    }

    /**
     * Convert MediaItems to MediaSources using the custom MediaSource.Factory
     *
     * @param mediaItems List of MediaItems to convert
     * @return List of MediaSources
     */
    private fun convertMediaItemsToMediaSources(mediaItems: List<MediaItem>): List<MediaSource> {
        return mediaItems.map { mediaItem ->
            runCatching {
                mediaSourceFactory.createMediaSource(mediaItem)
            }.onFailure { e ->
                Timber.e(e, "Error creating MediaSource for mediaItem: ${mediaItem.mediaId}")
                e.message?.let {
                    crashReporter.log(it)
                }
            }.getOrThrow()
        }
    }

    override fun removeListener(listener: Player.Listener) {
        player?.removeListener(listener)
    }

    override fun invalidatePlayerNotification() {
        playerNotificationManager?.invalidate()
    }

    override fun setPlayerForNotification() {
        playerNotificationManager?.setPlayer(player)
    }

    override fun clearPlayerForNotification() {
        playerNotificationManager?.setPlayer(null)
    }

    override fun setRepeatToggleMode(repeatToggleMode: RepeatToggleMode) {
        exoPlayer.repeatMode = convertToRepeatMode(repeatToggleMode)
    }

    private fun convertToRepeatMode(repeatToggleMode: RepeatToggleMode) =
        exoPlayerRepeatModeMapper(repeatToggleMode)

    override fun addPlayerListener(listener: Player.Listener): Boolean {
        val target = player?.wrappedPlayer ?: run {
            Timber.d("Player listener not added: no player yet")
            return false
        }
        target.addListener(listener)
        return true
    }

    override fun removePlayerListener(listener: Player.Listener) {
        player?.wrappedPlayer?.removeListener(listener)
    }

    override fun getPlaybackState() = player?.playbackState

    override fun setupPlayerView(
        playerView: PlayerView,
        useController: Boolean,
        controllerShowTimeoutMs: Int,
        controllerHideOnTouch: Boolean,
        isAudioPlayer: Boolean,
        showShuffleButton: Boolean?,
    ) {
        with(playerView) {
            player = this@MediaPlayerFacade.player
            this.useController = useController
            this.controllerShowTimeoutMs = controllerShowTimeoutMs
            this.controllerHideOnTouch = controllerHideOnTouch
            if (isAudioPlayer) {
                setRepeatToggleModes(REPEAT_TOGGLE_MODE_ONE or REPEAT_TOGGLE_MODE_ALL)
            }
            showShuffleButton?.run {
                setShowShuffleButton(this)
            }
            showController()
        }
    }

    override fun addSubtitle(subtitleFileUrl: String) =
        player?.let { player ->
            val videoUri: Uri? = player.currentMediaItem?.localConfiguration?.uri
            val mediaId = player.currentMediaItem?.mediaId
            Timber.d("Adding subtitle: hasVideoUri=${videoUri != null}, mediaId=$mediaId")
            val uri = subtitleFileUrl.toUri()
            if (videoUri != null && mediaId != null) {
                val subtitle = MediaItem.SubtitleConfiguration.Builder(uri)
                    .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                val videoMediaItem = MediaItem.Builder()
                    .setUri(videoUri)
                    .setMediaId(mediaId)
                    .build()
                // Use MergingMediaSource + SingleSampleMediaSource so that the entire SRT
                // file is delivered as one sample from t=0. With legacy decoding enabled in
                // LegacySubtitleRenderersFactory, TextRenderer holds all parsed cues and
                // selects the correct one by timestamp for any seek position, correctly
                // handling backward seeks into the middle of a cue.
                val videoSource = mediaSourceFactory.createMediaSource(videoMediaItem)
                val subtitleSource = SingleSampleMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(subtitle, C.TIME_UNSET)
                val mergedSource = MergingMediaSource(false, true, videoSource, subtitleSource)
                val oldPosition = player.currentPosition
                playOrderBeforeSubtitle = if (exoPlayer.shuffleModeEnabled) {
                    exoPlayer.shuffleOrder to currentMediaIds()
                } else null
                playerStop()
                exoPlayer.setMediaSource(mergedSource, oldPosition)
                exoPlayer.prepare()
                player.play()
                showSubtitle()
                true
            } else {
                false
            }
        } == true


    override fun showSubtitle() {
        isSubtitleHidden = false
        if (!hasSwitchTrackOnInit) hasSwitchTrackOnInit = true
        trackSelector.parameters = DefaultTrackSelector.Parameters.Builder()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).build()
    }

    override fun hideSubtitle() {
        isSubtitleHidden = true
        trackSelector.parameters = DefaultTrackSelector.Parameters.Builder()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
    }

    override fun updatePlaybackSpeed(item: SpeedPlaybackItem) {
        player?.playbackParameters = PlaybackParameters(item.speed)
    }

    override fun updateMediaNotAllowPlayState(value: Boolean) {
        player?.updateMediaNotAllowPlayState(value)
    }

    override fun monitorMediaNotAllowPlayState() =
        player?.monitorMediaNotAllowPlayState() ?: flowOf(false)

    override fun setSurface(surface: Surface) {
        exoPlayer.setVideoSurface(surface)
    }

    override fun getCurrentPlaybackSpeed(): Float = player?.playbackParameters?.speed ?: 1f

    override fun playNext() {
        player?.seekToNext()
    }

    override fun playPrev() {
        player?.seekToPrevious()
    }

    // In media3 1.4+, subtitle decoding was moved to extraction time via
    // SubtitleTranscodingMediaPeriod. The new pipeline has a backward seek bug: seeking
    // into the middle of an active cue does not correctly restore the cue state.
    // Re-enabling legacy decoding keeps TextRenderer responsible for cue-timing selection,
    // which works correctly for any seek position. Can be removed once media3 fixes the
    // backward seek behavior in SubtitleTranscodingMediaPeriod / ReplacingCuesResolver.
    private class LegacySubtitleRenderersFactory(context: Context) :
        DefaultRenderersFactory(context) {

        override fun buildTextRenderers(
            context: Context,
            output: TextOutput,
            outputLooper: Looper,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>,
        ) {
            out.add(TextRenderer(output, outputLooper).apply {
                @Suppress("DEPRECATION")
                experimentalSetLegacyDecodingEnabled(true)
            })
        }

        override fun buildVideoRenderers(
            context: Context,
            extensionRendererMode: Int,
            mediaCodecSelector: MediaCodecSelector,
            enableDecoderFallback: Boolean,
            eventHandler: Handler,
            eventListener: VideoRendererEventListener,
            allowedVideoJoiningTimeMs: Long,
            out: ArrayList<Renderer>,
        ) {
            super.buildVideoRenderers(
                context,
                extensionRendererMode,
                mediaCodecSelector,
                enableDecoderFallback,
                eventHandler,
                eventListener,
                allowedVideoJoiningTimeMs,
                out,
            )
            // Mirrors DefaultRenderersFactory.buildVideoRenderers in media3 1.10.1, without its
            // experimental options, which are private to the factory, and without
            // buildSecondaryVideoRenderer, which MediaCodecVideoRenderer pre-warming needs.
            val index = out.indexOfFirst { it is MediaCodecVideoRenderer }
            if (index == -1) {
                Timber.w("No MediaCodecVideoRenderer to replace, the frame rate workaround is off")
                return
            }
            out[index] = FrameRateChangeVideoRenderer(
                MediaCodecVideoRenderer.Builder(context)
                    .setCodecAdapterFactory(codecAdapterFactory)
                    .setMediaCodecSelector(mediaCodecSelector)
                    .setAllowedJoiningTimeMs(allowedVideoJoiningTimeMs)
                    .setEnableDecoderFallback(enableDecoderFallback)
                    .setEventHandler(eventHandler)
                    .setEventListener(eventListener)
                    .setMaxDroppedFramesToNotify(MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY)
            )
        }
    }

    companion object {
        private const val INCREMENT_TIME_IN_MS = 15000L

        // If bufferedAheadMs exceeds this threshold after STATE_READY, the file
        // likely has oversized Matroska clusters. Normal files buffer ~5 s before
        // starting playback; a large-cluster file buffers a full cluster (~50 s).
        private const val LARGE_CLUSTER_THRESHOLD_MS = 15_000L
        private const val LARGE_CLUSTER_MIN_BUFFERING_MS = 10_000L

        // ExoPlayer buffer configuration for low-RAM devices (heap growth limit ≤ 128 MB).
        // Prioritizes byte-size limits over time-based buffers to avoid OOM during video playback.
        private const val LOW_RAM_TARGET_BUFFER_BYTES = 12 * 1024 * 1024 // 12 MB
        private const val LOW_RAM_MIN_BUFFER_MS = 15_000
        private const val LOW_RAM_MAX_BUFFER_MS = 30_000
        private const val LOW_RAM_BUFFER_FOR_PLAYBACK_MS = 2_500
        private const val LOW_RAM_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 5_000
    }
}
