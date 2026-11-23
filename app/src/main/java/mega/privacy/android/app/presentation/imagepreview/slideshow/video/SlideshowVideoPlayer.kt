package mega.privacy.android.app.presentation.imagepreview.slideshow.video

import android.net.Uri
import android.view.TextureView
import androidx.annotation.MainThread
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.app.presentation.imagepreview.ImageNodeContentUriResolver
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerStopUseCase
import mega.privacy.android.feature.mediaplayer.data.mapper.MediaCacheKeyMapper
import timber.log.Timber
import javax.inject.Inject

/**
 * Plays the video slides of the slideshow on a player this class owns.
 *
 * The owner calls [setUpcoming] with the video on screen and the upcoming videos. The player
 * holds only those videos, so that the next video is buffered before its slide is shown and
 * nothing is streamed for a video that is not near. The player is created for the first video,
 * so a slideshow that contains only images never creates a player.
 *
 * Not a singleton: the owner must call [release]. Every method must be called on the main thread.
 */
@MainThread
class SlideshowVideoPlayer @Inject constructor(
    private val exoPlayerFactory: SlideshowExoPlayerFactory,
    private val contentUriResolver: ImageNodeContentUriResolver,
    private val httpServerStopUseCase: HttpServerStopUseCase,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val mediaCacheKeyMapper: MediaCacheKeyMapper,
) {
    private val _state = MutableStateFlow(SlideshowVideoPlaybackState())
    val state: StateFlow<SlideshowVideoPlaybackState> = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var attachedSurface: TextureView? = null
    private var isSoundEnabled = true
    private var isReleased = false
    private var shouldStopHttpServer = false

    /**
     * The [MediaItem] of each video. A video is resolved only once because resolving can start
     * the streaming server, and because the disk cache is keyed by the resolved URL: a video
     * that is watched again must use the same URL to read its cache entries.
     */
    private val mediaItems = mutableMapOf<NodeId, MediaItem>()

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _state.update {
                it.copy(
                    currentNodeId = mediaItem?.nodeId,
                    isFirstFrameRendered = false,
                    aspectRatio = null,
                    endedNodeId = null,
                )
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update { it.copy(isBuffering = playbackState == Player.STATE_BUFFERING) }
            if (playbackState == Player.STATE_ENDED) markCurrentEnded()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            when (reason) {
                Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM -> markCurrentEnded()

                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS,
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY,
                    -> if (!playWhenReady) _state.update { it.copy(isPausedBySystem = true) }
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width <= 0 || videoSize.height <= 0) return
            val aspectRatio =
                videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            _state.update { it.copy(aspectRatio = aspectRatio) }
        }

        override fun onRenderedFirstFrame() {
            _state.update { it.copy(isFirstFrameRendered = true) }
        }

        override fun onSurfaceSizeChanged(width: Int, height: Int) {
            // The player reports an empty size when the surface is destroyed, for example when
            // the app goes to the background. The surface that replaces it starts empty.
            if (width == 0 && height == 0) {
                _state.update { it.copy(isFirstFrameRendered = false) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Timber.e(error, "Slideshow video failed to play")
            player?.currentMediaItem?.nodeId?.let(::markFailed)
        }
    }

    /**
     * Makes the player hold exactly [videos], in that order, without interrupting a video that
     * stays in front. An empty list stops the player and frees what it had loaded.
     *
     * @param videos at most two: the video to play first, then the one to preload after it
     * @param source where the slideshow's nodes come from, which decides how a video is resolved
     */
    suspend fun setUpcoming(videos: List<ImageNode>, source: ImagePreviewFetcherSource) {
        if (isReleased) return
        val wanted = videos.mapNotNull { mediaItemFor(it, source) }
        // `mediaItemFor` suspends, so stop here if the caller was cancelled during the resolve,
        // for example because the slideshow changed slide or the owner was cleared.
        currentCoroutineContext().ensureActive()
        if (isReleased) return
        val exoPlayer = player ?: if (wanted.isEmpty()) return else createPlayer()

        val held = List(exoPlayer.mediaItemCount) { exoPlayer.getMediaItemAt(it).mediaId }
        val wantedIds = wanted.map { it.mediaId }
        when {
            wantedIds == held -> Unit

            wanted.isEmpty() -> stop()

            held.firstOrNull() == wantedIds.first() -> exoPlayer.replaceAfterFirst(wanted)

            held.getOrNull(1) == wantedIds.first() -> {
                // Dropping the finished video brings the preloaded one to the front.
                exoPlayer.removeMediaItem(0)
                exoPlayer.replaceAfterFirst(wanted)
            }

            else -> {
                exoPlayer.playWhenReady = false
                exoPlayer.setMediaItems(wanted)
                exoPlayer.prepare()
            }
        }
    }

    /**
     * Plays [nodeId] if it is the video in front. A video that already played to its end stays
     * ended, so that a repeated call cannot restart it; use [replay] for that.
     */
    fun play(nodeId: NodeId) {
        val exoPlayer = player ?: return
        if (exoPlayer.currentMediaItem?.nodeId != nodeId) return
        if (_state.value.endedNodeId == nodeId) return
        _state.update { it.copy(isPausedBySystem = false) }
        if (exoPlayer.playbackState == Player.STATE_IDLE) exoPlayer.prepare()
        exoPlayer.play()
    }

    /**
     * Plays [nodeId] again from the start after it ended.
     */
    fun replay(nodeId: NodeId) {
        rewindVideoInFront()
        play(nodeId)
    }

    /**
     * Rewinds the video in front to its start and pauses it, unless it is the video on screen. A
     * video that the slideshow left at its end or before its end then plays from the start the
     * next time its slide is shown.
     *
     * @param onScreenNodeId the video slide on screen, null when the slide on screen is an image
     */
    fun rewindVideoNotOnScreen(onScreenNodeId: NodeId?) {
        val inFront = player?.currentMediaItem?.nodeId ?: return
        if (inFront != onScreenNodeId) rewindVideoInFront()
    }

    private fun rewindVideoInFront() {
        val exoPlayer = player ?: return
        val inFront = exoPlayer.currentMediaItem?.nodeId ?: return
        val hasEnded = _state.value.endedNodeId == inFront
        if (!hasEnded && exoPlayer.currentPosition <= 0) return
        _state.update { it.copy(endedNodeId = null) }
        exoPlayer.playWhenReady = false
        exoPlayer.seekTo(0)
    }

    fun pause() {
        player?.pause()
    }

    /**
     * Turns the sound of the player on or off. When the sound is off, the player also does not
     * request audio focus, so that music from another app continues to play during the video.
     */
    fun setSoundEnabled(isEnabled: Boolean) {
        isSoundEnabled = isEnabled
        player?.applySound()
    }

    fun attachSurface(textureView: TextureView) {
        if (isReleased) return
        attachedSurface = textureView
        // A new surface starts black until the player draws to it, even in the middle of a video.
        _state.update { it.copy(isFirstFrameRendered = false) }
        player?.setVideoTextureView(textureView)
    }

    /**
     * Detaches [textureView] only if it is the surface in use. A slide that is being removed
     * calls this after the next slide has attached its own surface, and must not detach that one.
     */
    fun clearSurface(textureView: TextureView) {
        if (attachedSurface === textureView) attachedSurface = null
        player?.clearVideoTextureView(textureView)
    }

    /**
     * Stops playback and drops everything loaded, keeping the player for the next video.
     */
    fun stop() {
        player?.run {
            stop()
            clearMediaItems()
        }
        _state.update { SlideshowVideoPlaybackState(failedNodeIds = it.failedNodeIds) }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        runCatching {
            player?.run {
                removeListener(listener)
                release()
            }
        }.onFailure { Timber.e(it, "Failed to release the slideshow video player") }
        player = null
        attachedSurface = null
        if (shouldStopHttpServer) {
            // Use `applicationScope` because the owner's scope is already cancelled here.
            applicationScope.launch {
                runCatching { httpServerStopUseCase() }
                    .onFailure { Timber.e(it, "Failed to stop the streaming server") }
            }
        }
    }

    private fun createPlayer(): ExoPlayer = exoPlayerFactory.create().also { exoPlayer ->
        exoPlayer.addListener(listener)
        exoPlayer.applySound()
        attachedSurface?.let(exoPlayer::setVideoTextureView)
        player = exoPlayer
    }

    private fun ExoPlayer.applySound() {
        volume = if (isSoundEnabled) 1f else 0f
        setAudioAttributes(SLIDESHOW_AUDIO_ATTRIBUTES, /* handleAudioFocus = */ isSoundEnabled)
    }

    private fun ExoPlayer.replaceAfterFirst(wanted: List<MediaItem>) {
        if (mediaItemCount > 1) removeMediaItems(1, mediaItemCount)
        wanted.getOrNull(1)?.let(::addMediaItem)
    }

    private suspend fun mediaItemFor(node: ImageNode, source: ImagePreviewFetcherSource): MediaItem? {
        mediaItems[node.id]?.let { return it }
        // `contentUriResolver` can start the streaming server, and it returns
        // `shouldStopHttpSever` as true only for the call that started the server. If a cancelled
        // caller lost that result, `release` would not stop the server, so the resolve runs in
        // `NonCancellable` and its result is always stored.
        return withContext(NonCancellable) { runCatching { contentUriResolver(node, source) } }
            .onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to resolve a slideshow video")
                markFailed(node.id)
            }
            .getOrNull()
            ?.let { contentUri ->
                if (contentUri is NodeContentUri.RemoteContentUri && contentUri.shouldStopHttpSever) {
                    shouldStopHttpServer = true
                }
                val uri = contentUri.toUri()
                MediaItem.Builder()
                    .setMediaId(node.id.longValue.toString())
                    .setUri(uri)
                    .setCustomCacheKey(uri?.let { mediaCacheKeyMapper(node.id.longValue, it) })
                    .build()
                    .also { mediaItems[node.id] = it }
            }
    }

    private fun NodeContentUri.toUri(): Uri? = when (this) {
        is NodeContentUri.LocalContentUri -> Uri.fromFile(file)
        is NodeContentUri.RemoteContentUri -> Uri.parse(url)
    }

    private fun markCurrentEnded() {
        _state.update { it.copy(endedNodeId = it.currentNodeId) }
    }

    private fun markFailed(nodeId: NodeId) {
        _state.update { it.copy(failedNodeIds = it.failedNodeIds + nodeId) }
    }

    private val MediaItem.nodeId: NodeId? get() = mediaId.toLongOrNull()?.let(::NodeId)
}
