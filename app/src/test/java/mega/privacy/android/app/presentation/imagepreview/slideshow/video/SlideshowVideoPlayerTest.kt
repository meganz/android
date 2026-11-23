package mega.privacy.android.app.presentation.imagepreview.slideshow.video

import android.net.Uri
import android.view.TextureView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.presentation.imagepreview.ImageNodeContentUriResolver
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerStopUseCase
import mega.privacy.android.feature.mediaplayer.data.mapper.MediaCacheKeyMapper
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class SlideshowVideoPlayerTest {

    private lateinit var underTest: SlideshowVideoPlayer

    /**
     * The media items that the mocked player holds. The playlist stubs update this list, so that
     * the class under test reads back the playlist that it built.
     */
    private val heldItems = mutableListOf<MediaItem>()
    private var playbackState = Player.STATE_IDLE
    private var positionMs = 0L

    private lateinit var player: ExoPlayer
    private val exoPlayerFactory = mock<SlideshowExoPlayerFactory>()
    private val contentUriResolver = mock<ImageNodeContentUriResolver>()
    private val httpServerStopUseCase = mock<HttpServerStopUseCase>()
    private val mediaCacheKeyMapper = mock<MediaCacheKeyMapper>()
    private val applicationScope = TestScope(UnconfinedTestDispatcher())

    private val source = ImagePreviewFetcherSource.TIMELINE
    private val video1 = videoNode(1L)
    private val video2 = videoNode(2L)
    private val video3 = videoNode(3L)

    @BeforeEach
    fun setUp() {
        heldItems.clear()
        playbackState = Player.STATE_IDLE
        positionMs = 0L
        player = mock {
            on { currentPosition } doAnswer { positionMs }
            on { mediaItemCount } doAnswer { heldItems.size }
            on { getMediaItemAt(any()) } doAnswer { heldItems[it.getArgument(0)] }
            on { currentMediaItem } doAnswer { heldItems.firstOrNull() }
            on { getPlaybackState() } doAnswer { playbackState }
            on { setMediaItems(any<List<MediaItem>>()) } doAnswer {
                heldItems.clear()
                heldItems.addAll(it.getArgument<List<MediaItem>>(0))
                Unit
            }
            on { addMediaItem(any<MediaItem>()) } doAnswer {
                heldItems.add(it.getArgument(0))
                Unit
            }
            on { removeMediaItem(any()) } doAnswer {
                heldItems.removeAt(it.getArgument(0))
                Unit
            }
            on { removeMediaItems(any(), any()) } doAnswer {
                heldItems.subList(it.getArgument(0), it.getArgument(1)).clear()
                Unit
            }
            on { clearMediaItems() } doAnswer {
                heldItems.clear()
                Unit
            }
        }
        whenever(exoPlayerFactory.create()).thenReturn(player)
        underTest = SlideshowVideoPlayer(
            exoPlayerFactory = exoPlayerFactory,
            contentUriResolver = contentUriResolver,
            httpServerStopUseCase = httpServerStopUseCase,
            applicationScope = applicationScope,
            mediaCacheKeyMapper = mediaCacheKeyMapper,
        )
    }

    @Test
    fun `test that setUpcoming does not create a player when there is no video`() = runTest {
        underTest.setUpcoming(emptyList(), source)

        verifyNoInteractions(exoPlayerFactory)
    }

    @Test
    fun `test that setUpcoming prepares the first video paused`() = runTest {
        stubRemote(video1)

        underTest.setUpcoming(listOf(video1), source)

        assertThat(heldIds()).containsExactly("1")
        val inOrder = inOrder(player)
        inOrder.verify(player).playWhenReady = false
        inOrder.verify(player).setMediaItems(any<List<MediaItem>>())
        inOrder.verify(player).prepare()
        verify(player, never()).play()
    }

    @Test
    fun `test that setUpcoming changes nothing when the player already holds the same videos`() =
        runTest {
            stubRemote(video1, video2)
            underTest.setUpcoming(listOf(video1, video2), source)
            clearInvocations(player)

            underTest.setUpcoming(listOf(video1, video2), source)

            verify(player, never()).setMediaItems(any<List<MediaItem>>())
            verify(player, never()).addMediaItem(any<MediaItem>())
            verify(player, never()).removeMediaItem(any())
            verify(player, never()).prepare()
        }

    @Test
    fun `test that setUpcoming adds the next video without replacing the one in front`() =
        runTest {
            stubRemote(video1, video2)
            underTest.setUpcoming(listOf(video1), source)
            clearInvocations(player)

            underTest.setUpcoming(listOf(video1, video2), source)

            assertThat(heldIds()).containsExactly("1", "2").inOrder()
            verify(player, never()).setMediaItems(any<List<MediaItem>>())
        }

    @Test
    fun `test that setUpcoming replaces the video after the one in front when it changes`() =
        runTest {
            stubRemote(video1, video2, video3)
            underTest.setUpcoming(listOf(video1, video2), source)
            clearInvocations(player)

            underTest.setUpcoming(listOf(video1, video3), source)

            assertThat(heldIds()).containsExactly("1", "3").inOrder()
            verify(player, never()).setMediaItems(any<List<MediaItem>>())
        }

    @Test
    fun `test that setUpcoming drops the finished video when the preloaded one comes up`() =
        runTest {
            stubRemote(video1, video2, video3)
            underTest.setUpcoming(listOf(video1, video2), source)
            clearInvocations(player)

            underTest.setUpcoming(listOf(video2, video3), source)

            assertThat(heldIds()).containsExactly("2", "3").inOrder()
            verify(player).removeMediaItem(0)
            verify(player, never()).setMediaItems(any<List<MediaItem>>())
        }

    @Test
    fun `test that setUpcoming replaces everything when the video in front is not wanted`() =
        runTest {
            stubRemote(video1, video3)
            underTest.setUpcoming(listOf(video1), source)
            clearInvocations(player)

            underTest.setUpcoming(listOf(video3), source)

            assertThat(heldIds()).containsExactly("3")
            verify(player).setMediaItems(any<List<MediaItem>>())
            verify(player).prepare()
        }

    @Test
    fun `test that setUpcoming stops the player and drops its videos when none is wanted`() =
        runTest {
            stubRemote(video1)
            underTest.setUpcoming(listOf(video1), source)

            underTest.setUpcoming(emptyList(), source)

            assertThat(heldIds()).isEmpty()
            verify(player).stop()
            verify(player).clearMediaItems()
        }

    @Test
    fun `test that setUpcoming resolves a video only once`() = runTest {
        stubRemote(video1)
        underTest.setUpcoming(listOf(video1), source)
        underTest.setUpcoming(emptyList(), source)

        underTest.setUpcoming(listOf(video1), source)

        verify(contentUriResolver, times(1)).invoke(video1, source)
    }

    @Test
    fun `test that setUpcoming marks a video as failed when it cannot be resolved`() = runTest {
        whenever(contentUriResolver(video1, source)).thenThrow(IllegalStateException())

        underTest.setUpcoming(listOf(video1), source)

        assertThat(underTest.state.value.failedNodeIds).containsExactly(NodeId(1L))
        verifyNoInteractions(exoPlayerFactory)
    }

    @Test
    fun `test that setUpcoming does nothing after release`() = runTest {
        stubRemote(video1)
        underTest.release()

        underTest.setUpcoming(listOf(video1), source)

        verifyNoInteractions(exoPlayerFactory)
    }

    @Test
    fun `test that play starts the video in front and prepares an idle player`() = runTest {
        stubRemote(video1)
        underTest.setUpcoming(listOf(video1), source)
        clearInvocations(player)

        underTest.play(NodeId(1L))

        verify(player).prepare()
        verify(player).play()
    }

    @Test
    fun `test that play does nothing when the video is not the one in front`() = runTest {
        stubRemote(video1, video2)
        underTest.setUpcoming(listOf(video1, video2), source)

        underTest.play(NodeId(2L))

        verify(player, never()).play()
    }

    @Test
    fun `test that state reports the video as ended when the player pauses at the end of the item`() =
        runTest {
            val listener = prepareAndGetListener(video1)

            listener.onPlayWhenReadyChanged(
                false,
                Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM,
            )

            assertThat(underTest.state.value.endedNodeId).isEqualTo(NodeId(1L))
        }

    @Test
    fun `test that state reports the video as ended when the player reaches the ended state`() =
        runTest {
            val listener = prepareAndGetListener(video1)

            listener.onPlaybackStateChanged(Player.STATE_ENDED)

            assertThat(underTest.state.value.endedNodeId).isEqualTo(NodeId(1L))
        }

    @Test
    fun `test that state does not report the video as ended when the user pauses it`() = runTest {
        val listener = prepareAndGetListener(video1)

        listener.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)

        assertThat(underTest.state.value.endedNodeId).isNull()
    }

    @Test
    fun `test that play does not restart a video that ended`() = runTest {
        val listener = prepareAndGetListener(video1)
        listener.onPlaybackStateChanged(Player.STATE_ENDED)
        clearInvocations(player)

        underTest.play(NodeId(1L))

        verify(player, never()).play()
        verify(player, never()).seekTo(any())
    }

    @Test
    fun `test that replay plays an ended video from the start`() = runTest {
        val listener = prepareAndGetListener(video1)
        listener.onPlaybackStateChanged(Player.STATE_ENDED)
        clearInvocations(player)

        underTest.replay(NodeId(1L))

        val inOrder = inOrder(player)
        inOrder.verify(player).seekTo(0)
        inOrder.verify(player).play()
        assertThat(underTest.state.value.endedNodeId).isNull()
    }

    @Test
    fun `test that rewindVideoNotOnScreen puts an ended video back at its start without playing it`() =
        runTest {
            val listener = prepareAndGetListener(video1)
            listener.onPlaybackStateChanged(Player.STATE_ENDED)
            clearInvocations(player)

            underTest.rewindVideoNotOnScreen(onScreenNodeId = null)

            verify(player).playWhenReady = false
            verify(player).seekTo(0)
            verify(player, never()).play()
            assertThat(underTest.state.value.endedNodeId).isNull()
        }

    @Test
    fun `test that rewindVideoNotOnScreen puts a video left part way through back at its start`() =
        runTest {
            prepareAndGetListener(video1)
            positionMs = 4_000L
            clearInvocations(player)

            underTest.rewindVideoNotOnScreen(onScreenNodeId = null)

            verify(player).seekTo(0)
        }

    @Test
    fun `test that rewindVideoNotOnScreen leaves the video on screen alone`() = runTest {
        val listener = prepareAndGetListener(video1)
        listener.onPlaybackStateChanged(Player.STATE_ENDED)
        positionMs = 4_000L
        clearInvocations(player)

        underTest.rewindVideoNotOnScreen(onScreenNodeId = NodeId(1L))

        verify(player, never()).seekTo(any())
        assertThat(underTest.state.value.endedNodeId).isEqualTo(NodeId(1L))
    }

    @Test
    fun `test that rewindVideoNotOnScreen does not seek a video that is already at its start`() =
        runTest {
            prepareAndGetListener(video1)
            clearInvocations(player)

            underTest.rewindVideoNotOnScreen(onScreenNodeId = null)

            verify(player, never()).seekTo(any())
        }

    @Test
    fun `test that state reports a system pause when the player loses audio focus`() = runTest {
        val listener = prepareAndGetListener(video1)

        listener.onPlayWhenReadyChanged(
            false,
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS,
        )

        assertThat(underTest.state.value.isPausedBySystem).isTrue()
        assertThat(underTest.state.value.endedNodeId).isNull()
    }

    @Test
    fun `test that state reports a system pause when the audio output is disconnected`() =
        runTest {
            val listener = prepareAndGetListener(video1)

            listener.onPlayWhenReadyChanged(
                false,
                Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY,
            )

            assertThat(underTest.state.value.isPausedBySystem).isTrue()
        }

    @Test
    fun `test that play clears a system pause`() = runTest {
        val listener = prepareAndGetListener(video1)
        listener.onPlayWhenReadyChanged(
            false,
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS,
        )

        underTest.play(NodeId(1L))

        assertThat(underTest.state.value.isPausedBySystem).isFalse()
    }

    @Test
    fun `test that setUpcoming does not mark a video as failed when it is cancelled during the resolve`() =
        runTest {
            val resolved = CompletableDeferred<NodeContentUri>()
            whenever(contentUriResolver(video1, source)).doSuspendableAnswer { resolved.await() }

            val job = launch { underTest.setUpcoming(listOf(video1), source) }
            runCurrent()
            job.cancel()
            resolved.complete(NodeContentUri.RemoteContentUri("http://127.0.0.1:4443/1.mp4", true))
            job.join()

            assertThat(underTest.state.value.failedNodeIds).isEmpty()
            verifyNoInteractions(exoPlayerFactory)
        }

    @Test
    fun `test that a resolve that finished after a cancellation is kept and still stops the streaming server`() =
        runTest {
            val resolved = CompletableDeferred<NodeContentUri>()
            whenever(contentUriResolver(video1, source)).doSuspendableAnswer { resolved.await() }
            val job = launch { underTest.setUpcoming(listOf(video1), source) }
            runCurrent()
            job.cancel()
            resolved.complete(NodeContentUri.RemoteContentUri("http://127.0.0.1:4443/1.mp4", true))
            job.join()

            underTest.setUpcoming(listOf(video1), source)
            underTest.release()

            verify(contentUriResolver, times(1)).invoke(video1, source)
            assertThat(heldIds()).containsExactly("1")
            verify(httpServerStopUseCase).invoke()
        }

    @Test
    fun `test that stop keeps the videos that failed`() = runTest {
        val listener = prepareAndGetListener(video1)
        listener.onPlayerError(mock<PlaybackException>())

        underTest.stop()

        assertThat(underTest.state.value.failedNodeIds).containsExactly(NodeId(1L))
        assertThat(underTest.state.value.currentNodeId).isNull()
    }

    @Test
    fun `test that release still stops the streaming server when releasing the player fails`() =
        runTest {
            stubRemote(video1, shouldStopHttpServer = true)
            underTest.setUpcoming(listOf(video1), source)
            doThrow(IllegalStateException()).whenever(player).release()

            underTest.release()

            verify(httpServerStopUseCase).invoke()
        }

    @Test
    fun `test that state marks the video in front as failed when the player reports an error`() =
        runTest {
            val listener = prepareAndGetListener(video1)

            listener.onPlayerError(mock<PlaybackException>())

            assertThat(underTest.state.value.failedNodeIds).containsExactly(NodeId(1L))
        }

    @Test
    fun `test that state reports the first frame and resets it when the video changes`() =
        runTest {
            val listener = prepareAndGetListener(video1)

            listener.onRenderedFirstFrame()
            assertThat(underTest.state.value.isFirstFrameRendered).isTrue()

            listener.onMediaItemTransition(heldItems.first(), Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
            assertThat(underTest.state.value.isFirstFrameRendered).isFalse()
        }

    @Test
    fun `test that state reports the aspect ratio of the video and resets it when the video changes`() =
        runTest {
            val listener = prepareAndGetListener(video1)

            listener.onVideoSizeChanged(VideoSize(1920, 1080))
            assertThat(underTest.state.value.aspectRatio).isWithin(0.001f).of(16f / 9f)

            listener.onMediaItemTransition(heldItems.first(), Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
            assertThat(underTest.state.value.aspectRatio).isNull()
        }

    @Test
    fun `test that state keeps the aspect ratio when the player reports an empty video size`() =
        runTest {
            val listener = prepareAndGetListener(video1)
            listener.onVideoSizeChanged(VideoSize(1920, 1080))

            listener.onVideoSizeChanged(VideoSize(0, 0))

            assertThat(underTest.state.value.aspectRatio).isWithin(0.001f).of(16f / 9f)
        }

    @Test
    fun `test that state resets the first frame when the surface is destroyed`() = runTest {
        val listener = prepareAndGetListener(video1)
        listener.onRenderedFirstFrame()

        listener.onSurfaceSizeChanged(0, 0)

        assertThat(underTest.state.value.isFirstFrameRendered).isFalse()
    }

    @Test
    fun `test that state keeps the first frame when the surface changes size`() = runTest {
        val listener = prepareAndGetListener(video1)
        listener.onRenderedFirstFrame()

        listener.onSurfaceSizeChanged(1080, 1920)

        assertThat(underTest.state.value.isFirstFrameRendered).isTrue()
    }

    @Test
    fun `test that attachSurface resets the first frame and binds the surface`() = runTest {
        val listener = prepareAndGetListener(video1)
        listener.onRenderedFirstFrame()
        val surface = mock<TextureView>()

        underTest.attachSurface(surface)

        verify(player).setVideoTextureView(surface)
        assertThat(underTest.state.value.isFirstFrameRendered).isFalse()
    }

    @Test
    fun `test that a surface attached before the first video is bound when the player is created`() =
        runTest {
            val surface = mock<TextureView>()
            underTest.attachSurface(surface)
            stubRemote(video1)

            underTest.setUpcoming(listOf(video1), source)

            verify(player).setVideoTextureView(surface)
        }

    @Test
    fun `test that a surface attached after release is not bound to a player created later`() =
        runTest {
            underTest.release()

            underTest.attachSurface(mock<TextureView>())

            assertThat(underTest.state.value.isFirstFrameRendered).isFalse()
            verifyNoInteractions(exoPlayerFactory)
        }

    @Test
    fun `test that clearSurface detaches only the given surface`() = runTest {
        prepareAndGetListener(video1)
        val surface = mock<TextureView>()

        underTest.clearSurface(surface)

        verify(player).clearVideoTextureView(surface)
        verify(player, never()).clearVideoSurface()
    }

    @Test
    fun `test that setSoundEnabled mutes the player and leaves audio focus alone when sound is off`() =
        runTest {
            prepareAndGetListener(video1)
            clearInvocations(player)

            underTest.setSoundEnabled(false)

            verify(player).volume = 0f
            verify(player).setAudioAttributes(any<AudioAttributes>(), eq(false))
        }

    @Test
    fun `test that a player created after sound was turned off starts muted`() = runTest {
        underTest.setSoundEnabled(false)
        stubRemote(video1)

        underTest.setUpcoming(listOf(video1), source)

        verify(player).volume = 0f
        verify(player).setAudioAttributes(any<AudioAttributes>(), eq(false))
    }

    @Test
    fun `test that release releases the player and stops the streaming server it started`() =
        runTest {
            stubRemote(video1, shouldStopHttpServer = true)
            underTest.setUpcoming(listOf(video1), source)

            underTest.release()

            verify(player).release()
            verify(httpServerStopUseCase).invoke()
        }

    @Test
    fun `test that release leaves the streaming server running when another owner started it`() =
        runTest {
            stubRemote(video1, shouldStopHttpServer = false)
            underTest.setUpcoming(listOf(video1), source)

            underTest.release()

            verify(player).release()
            verifyNoInteractions(httpServerStopUseCase)
        }

    @Test
    fun `test that release leaves the streaming server alone when only local files were played`() =
        runTest {
            whenever(contentUriResolver(video1, source))
                .thenReturn(NodeContentUri.LocalContentUri(File("video.mp4")))
            underTest.setUpcoming(listOf(video1), source)

            underTest.release()

            verifyNoInteractions(httpServerStopUseCase)
        }

    @Test
    fun `test that setUpcoming sets the node cache key on a streamed video`() = runTest {
        stubRemote(video1)
        val uri = mock<Uri>()
        whenever(mediaCacheKeyMapper(1L, uri)).thenReturn("key-1")

        mockStatic(Uri::class.java).use {
            whenever(Uri.parse("http://127.0.0.1:4443/1.mp4")).thenReturn(uri)
            underTest.setUpcoming(listOf(video1), source)
        }

        assertThat(heldItems.single().localConfiguration?.customCacheKey).isEqualTo("key-1")
    }

    private suspend fun prepareAndGetListener(video: ImageNode): Player.Listener {
        stubRemote(video)
        underTest.setUpcoming(listOf(video), source)
        val captor = argumentCaptor<Player.Listener>()
        verify(player).addListener(captor.capture())
        return captor.firstValue.also {
            it.onMediaItemTransition(
                heldItems.first(),
                Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED,
            )
        }
    }

    private suspend fun stubRemote(vararg videos: ImageNode, shouldStopHttpServer: Boolean = true) {
        videos.forEach { video ->
            // Read `video.id` from the mock before the `whenever` call below, because Mockito
            // fails when a mock is called inside an unfinished stubbing.
            val contentUri = NodeContentUri.RemoteContentUri(
                url = "http://127.0.0.1:4443/${video.id.longValue}.mp4",
                shouldStopHttpSever = shouldStopHttpServer,
            )
            whenever(contentUriResolver(video, source)).thenReturn(contentUri)
        }
    }

    private fun heldIds() = heldItems.map { it.mediaId }

    private fun videoNode(id: Long) = mock<ImageNode> {
        on { this.id } doReturn NodeId(id)
    }
}
