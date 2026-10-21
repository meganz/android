package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import android.net.Uri
import android.view.TextureView
import androidx.media3.common.MediaItem
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerStopUseCase
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioPlayerInterruptionGateway
import mega.privacy.android.feature.mediaplayer.data.gateway.VideoMediaControllerGateway
import mega.privacy.android.feature.mediaplayer.data.model.VideoControllerState
import mega.privacy.android.feature.mediaplayer.videoplayer.data.VideoPlayQueueBuilder
import mega.privacy.android.feature.mediaplayer.videoplayer.data.model.VideoPlayQueue
import mega.privacy.android.feature.mediaplayer.videoplayer.navigation.VideoPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerUiState
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class VideoPlayerViewModelTest {

    private val launchSourceHolder = mock<VideoPlayerLaunchSourceHolder>()
    private val gateway = mock<VideoMediaControllerGateway>()
    private val textureView = mock<TextureView>()
    private val httpServerStopUseCase = mock<HttpServerStopUseCase>()
    private val playQueueBuilder = mock<VideoPlayQueueBuilder>()
    private val audioPlayerInterruption = mock<AudioPlayerInterruptionGateway>()

    private lateinit var playerState: MutableStateFlow<VideoControllerState>
    private lateinit var underTest: VideoPlayerViewModel

    @BeforeEach
    fun setUp() {
        reset(
            launchSourceHolder,
            gateway,
            textureView,
            httpServerStopUseCase,
            playQueueBuilder,
            audioPlayerInterruption,
        )
        playerState = MutableStateFlow(VideoControllerState())
        whenever(gateway.playerState).thenReturn(playerState)
        whenever(playQueueBuilder(any())).thenReturn(flowOf(queueOf(TEST_HANDLE)))
    }

    private fun mediaItem(handle: Long) =
        MediaItem.Builder().setMediaId(handle.toString()).build()

    private fun queueOf(vararg handles: Long, currentIndex: Int = 0) = VideoPlayQueue(
        mediaItems = handles.map(::mediaItem),
        currentIndex = currentIndex,
    )

    private fun TestScope.initViewModel() {
        underTest = VideoPlayerViewModel(
            launchId = LAUNCH_ID,
            launchSourceHolder = launchSourceHolder,
            gateway = gateway,
            audioPlayerInterruption = audioPlayerInterruption,
            playQueueBuilder = playQueueBuilder,
            httpServerStopUseCase = httpServerStopUseCase,
            applicationScope = this,
        )
    }

    /**
     * How many items arrive, and which, depends on how the player state was seeded and on what
     * the state flow conflates away before the first `awaitItem`, so a test that changes
     * `playWhenReady` waits for the value it cares about rather than counting items. Reaching the
     * matching item is itself the assertion; it is returned for tests that also check the rest of
     * the state that arrived with it.
     */
    private suspend fun ReceiveTurbine<VideoPlayerUiState>.awaitUntilPlayWhenReady(
        expected: Boolean,
    ): VideoPlayerUiState.Data = awaitUntilData { it.playWhenReady == expected }

    /** The general form of [awaitUntilPlayWhenReady], for the other fields a test waits on. */
    private suspend fun ReceiveTurbine<VideoPlayerUiState>.awaitUntilData(
        predicate: (VideoPlayerUiState.Data) -> Boolean,
    ): VideoPlayerUiState.Data {
        while (true) {
            val item = awaitItem()
            if (item is VideoPlayerUiState.Data && predicate(item)) return item
        }
    }

    /** Clearing the store is what calls the ViewModel's protected `onCleared`. */
    private fun clearViewModel() {
        ViewModelStore().apply { put("underTest", underTest) }.clear()
    }

    private fun launchSource(
        contentUri: Uri? = mock(),
        handle: Long = TEST_HANDLE,
        fileName: String? = TEST_FILE_NAME,
        sourceType: VideoPlayerLaunchSourceType = VideoPlayerLaunchSourceType.VideoBrowse,
        needStopHttpServer: Boolean = false,
    ) = VideoPlayerLaunchSource(
        contentUri = contentUri,
        handle = handle,
        fileName = fileName,
        sourceType = sourceType,
        needStopHttpServer = needStopHttpServer,
    )

    private suspend fun assertRejected() {
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(VideoPlayerUiState.InvalidLaunchSource)
        }
    }

    @Test
    fun `test that uiState emits Data when the holder returns a launch source`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state).isInstanceOf(VideoPlayerUiState.Data::class.java)
            with(state as VideoPlayerUiState.Data) {
                assertThat(currentPlayingHandle).isEqualTo(TEST_HANDLE)
                assertThat(currentPlayingItemName).isEqualTo(TEST_FILE_NAME)
                assertThat(launchSourceType).isEqualTo(VideoPlayerLaunchSourceType.VideoBrowse)
            }
        }
    }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the holder returns nothing`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(null)
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(VideoPlayerUiState.InvalidLaunchSource)
        }
    }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the launch source type is Invalid`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID))
                .thenReturn(launchSource(sourceType = VideoPlayerLaunchSourceType.Invalid))
            initViewModel()

            assertRejected()
        }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the content URI is missing`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource(contentUri = null))
        initViewModel()

        assertRejected()
    }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the node handle is invalid`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID))
            .thenReturn(launchSource(handle = INVALID_HANDLE))
        initViewModel()

        assertRejected()
    }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the file name is missing`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource(fileName = null))
        initViewModel()

        assertRejected()
    }

    @Test
    fun `test that uiState emits Data when the launch source type is Unknown`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID))
            .thenReturn(launchSource(sourceType = VideoPlayerLaunchSourceType.Unknown))
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitItem()).isInstanceOf(VideoPlayerUiState.Data::class.java)
        }
    }

    @Test
    fun `test that the launch source is consumed with the id the ViewModel was created with`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test { awaitItem() }

            verify(launchSourceHolder).consume(LAUNCH_ID)
        }

    @Test
    fun `test that the launch source is consumed once however often the state is collected`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test { awaitItem() }
            underTest.uiState.test { awaitItem() }

            // The holder hands a source out once, so a second read would come back empty and the
            // player would close itself mid-session.
            verify(launchSourceHolder).consume(LAUNCH_ID)
        }

    @Test
    fun `test that onSurfaceReady attaches the surface`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.onSurfaceReady(textureView)

        verify(gateway).attachSurface(textureView)
    }

    @Test
    fun `test that onSurfaceReady plays the queue the builder emits`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        val queue = queueOf(TEST_HANDLE)
        whenever(playQueueBuilder(any())).thenReturn(flowOf(queue))
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        verify(gateway).setPlaySources(queue.mediaItems, 0)
        verify(gateway).play()
    }

    @Test
    fun `test that onSurfaceReady builds the queue from the launch source`() = runTest {
        val source = launchSource()
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(source)
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        verify(playQueueBuilder).invoke(source)
    }

    @Test
    fun `test that each queue the builder emits is handed to the player`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        val single = queueOf(TEST_HANDLE)
        val full = queueOf(11L, TEST_HANDLE, 13L, currentIndex = 1)
        whenever(playQueueBuilder(any())).thenReturn(flowOf(single, full))
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        verify(gateway).setPlaySources(single.mediaItems, 0)
        verify(gateway).setPlaySources(full.mediaItems, 1)
    }

    @Test
    fun `test that play is requested only for the first queue the builder emits`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        whenever(playQueueBuilder(any()))
            .thenReturn(flowOf(queueOf(TEST_HANDLE), queueOf(11L, TEST_HANDLE, currentIndex = 1)))
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        // Asking again on the full queue would override a pause the user made while the siblings
        // were still being gathered.
        verify(gateway, times(1)).play()
    }

    @Test
    fun `test that onSurfaceReady does not build the queue again when the surface is recreated`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.onSurfaceReady(textureView)
            underTest.onSurfaceReady(textureView)
            advanceUntilIdle()

            // A configuration change recreates the surface. Building again would restart the
            // video from the beginning.
            verify(playQueueBuilder, times(1)).invoke(any())
            verify(gateway, times(1)).play()
            verify(gateway, times(2)).attachSurface(textureView)
        }

    @Test
    fun `test that a failing queue build leaves the player alone`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        whenever(playQueueBuilder(any()))
            .thenReturn(flow { throw IllegalStateException("the queue could not be built") })
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        verify(gateway, never()).setPlaySources(any(), any())
    }

    @Test
    fun `test that a failing queue build leaves the next surface free to try again`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        whenever(playQueueBuilder(any()))
            .thenReturn(flow { throw IllegalStateException("the queue could not be built") })
            .thenReturn(flowOf(queueOf(TEST_HANDLE)))
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()
        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        // Nothing else retries, so latching on the failed attempt would strand the screen on
        // black for good.
        verify(gateway).setPlaySources(any(), any())
        verify(gateway).play()
    }

    @Test
    fun `test that playback is still requested when the first queue was rejected`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        whenever(playQueueBuilder(any()))
            .thenReturn(flowOf(queueOf(TEST_HANDLE), queueOf(TEST_HANDLE, NEXT_HANDLE)))
        whenever(gateway.setPlaySources(any(), any()))
            .thenThrow(IllegalStateException("player rejected the queue"))
            .thenAnswer { }
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        // The first queue never reached the player, so the second one is still the first it
        // accepted — asking it to play is what actually starts playback.
        verify(gateway).play()
    }

    @Test
    fun `test that onSurfaceReady does not play when the launch source is unusable`() = runTest {
        // A rejected launch can still carry a content URI, so the decision has to come from the
        // resolved state rather than from the URI being present.
        whenever(launchSourceHolder.consume(LAUNCH_ID))
            .thenReturn(launchSource(handle = INVALID_HANDLE))
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        verify(playQueueBuilder, never()).invoke(any())
        verify(gateway, never()).setPlaySources(any(), any())
        verify(gateway, never()).play()
    }

    @Test
    fun `test that onSurfaceReleased clears the surface`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.onSurfaceReleased()

        verify(gateway).clearSurface()
    }

    @Test
    fun `test that onPlayPauseClick pauses when playback is running`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()
        playerState.value = VideoControllerState(playWhenReady = true)

        // Clicked while the state is collected: the ViewModel reads the value the button was
        // drawn from, which only stands while something is subscribed.
        underTest.uiState.test {
            awaitUntilPlayWhenReady(true)
            underTest.onPlayPauseClick()
        }

        verify(gateway).pause()
        verify(gateway, never()).play()
    }

    @Test
    fun `test that onPlayPauseClick plays when playback is paused`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()
        playerState.value = VideoControllerState(playWhenReady = false)

        underTest.uiState.test {
            awaitUntilPlayWhenReady(false)
            underTest.onPlayPauseClick()
        }

        verify(gateway).play()
        verify(gateway, never()).pause()
    }

    @Test
    fun `test that onPlayPauseClick does nothing when the launch source is unusable`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(null)
        initViewModel()

        underTest.uiState.test {
            while (awaitItem() !is VideoPlayerUiState.InvalidLaunchSource) Unit
            underTest.onPlayPauseClick()
        }

        verify(gateway, never()).play()
        verify(gateway, never()).pause()
    }

    @Test
    fun `test that onSeekTo moves the player to the position`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()
        playerState.value = VideoControllerState(durationMs = TEST_DURATION_MS)

        underTest.uiState.test {
            awaitUntilData { it.durationMs == TEST_DURATION_MS }
            underTest.onSeekTo(TEST_POSITION_MS)
        }

        verify(gateway).seekTo(TEST_POSITION_MS)
    }

    @Test
    fun `test that onSeekTo clamps a position past the end of the item`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()
        playerState.value = VideoControllerState(durationMs = TEST_DURATION_MS)

        underTest.uiState.test {
            awaitUntilData { it.durationMs == TEST_DURATION_MS }
            underTest.onSeekTo(TEST_DURATION_MS * 4)
        }

        verify(gateway).seekTo(TEST_DURATION_MS)
    }

    @Test
    fun `test that onSeekTo does nothing before the player reports a duration`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        // Seeking within an item of unknown length would land somewhere arbitrary; the bar has
        // nothing to drag along yet either.
        underTest.uiState.test {
            awaitUntilData { it.durationMs == 0L }
            underTest.onSeekTo(TEST_POSITION_MS)
        }

        verify(gateway, never()).seekTo(any())
    }

    @Test
    fun `test that onSeekTo does nothing when the launch source is unusable`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(null)
        initViewModel()

        underTest.uiState.test {
            while (awaitItem() !is VideoPlayerUiState.InvalidLaunchSource) Unit
            underTest.onSeekTo(TEST_POSITION_MS)
        }

        verify(gateway, never()).seekTo(any())
    }

    @Test
    fun `test that the transport controls reach the player once the launch resolves`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { true }
            underTest.onRewindClick()
            underTest.onFastForwardClick()
            underTest.onPreviousClick()
            underTest.onNextClick()
        }

        // Forwarded untouched: the increment and the clamping belong to the player, and so does
        // the decision about what previous means when there is no queue behind it.
        verify(gateway).seekBack()
        verify(gateway).seekForward()
        verify(gateway).skipToPrevious()
        verify(gateway).skipToNext()
    }

    @Test
    fun `test that the transport controls do nothing when the launch source is unusable`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(null)
            initViewModel()

            underTest.uiState.test {
                while (awaitItem() !is VideoPlayerUiState.InvalidLaunchSource) Unit
                underTest.onRewindClick()
                underTest.onFastForwardClick()
                underTest.onPreviousClick()
                underTest.onNextClick()
            }

            verify(gateway, never()).seekBack()
            verify(gateway, never()).seekForward()
            verify(gateway, never()).skipToPrevious()
            verify(gateway, never()).skipToNext()
        }

    @Test
    fun `test that uiState carries the position and duration the player reports`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(
                currentPositionMs = TEST_POSITION_MS,
                durationMs = TEST_DURATION_MS,
            )

            with(awaitUntilData { it.durationMs == TEST_DURATION_MS }) {
                assertThat(currentPositionMs).isEqualTo(TEST_POSITION_MS)
            }
        }
    }

    @Test
    fun `test that uiState carries whether the user has playback running`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilPlayWhenReady(expected = false)

            playerState.value = VideoControllerState(playWhenReady = true)

            awaitUntilPlayWhenReady(expected = true)
        }
    }

    @Test
    fun `test that uiState keeps playWhenReady set while the player rebuffers`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilPlayWhenReady(expected = false)

            // The button has to keep saying "pause" through a rebuffer: the user never asked for
            // playback to stop, so a tap must still mean pause.
            playerState.value = VideoControllerState(playWhenReady = true, isBuffering = true)

            assertThat(awaitUntilPlayWhenReady(expected = true).isLoading).isTrue()
        }
    }

    @Test
    fun `test that uiState carries the video size the player reports`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            assertThat((awaitItem() as VideoPlayerUiState.Data).videoWidth).isEqualTo(0)

            playerState.value = VideoControllerState(videoWidth = 1920, videoHeight = 1080)

            with(awaitItem() as VideoPlayerUiState.Data) {
                assertThat(videoWidth).isEqualTo(1920)
                assertThat(videoHeight).isEqualTo(1080)
            }
        }
    }

    @Test
    fun `test that uiState is loading until the player is ready`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            // Idle: prepared but no frame decoded yet, which is what the spinner covers.
            assertThat((awaitItem() as VideoPlayerUiState.Data).isLoading).isTrue()

            playerState.value = VideoControllerState(isReady = true)
            assertThat((awaitItem() as VideoPlayerUiState.Data).isLoading).isFalse()

            // Re-buffering mid-playback puts it back.
            playerState.value = VideoControllerState(isBuffering = true)
            assertThat((awaitItem() as VideoPlayerUiState.Data).isLoading).isTrue()
        }
    }

    @Test
    fun `test that uiState is not loading once the item has ended`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitItem()

            // Ended leaves isReady false as well, so a plain negation would spin forever on the
            // last frame.
            playerState.value = VideoControllerState(isEnded = true)

            assertThat((awaitItem() as VideoPlayerUiState.Data).isLoading).isFalse()
        }
    }

    @Test
    fun `test that the player is released when the ViewModel is cleared`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        clearViewModel()

        verify(gateway).release()
    }

    @Test
    fun `test that the streaming server is stopped when the launch handed its ownership over`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID))
                .thenReturn(launchSource(needStopHttpServer = true))
            initViewModel()

            clearViewModel()
            advanceUntilIdle()

            verify(httpServerStopUseCase).invoke()
        }

    @Test
    fun `test that the streaming server is left running when the launch did not own it`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID))
                .thenReturn(launchSource(needStopHttpServer = false))
            initViewModel()

            clearViewModel()
            advanceUntilIdle()

            // Something else started it and is still using it — a local file needs no server at
            // all, and stopping one we were not given would break whoever did start it.
            verify(httpServerStopUseCase, never()).invoke()
        }

    @Test
    fun `test that the streaming server is stopped when building the queue started it`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID))
            .thenReturn(launchSource(needStopHttpServer = false))
        whenever(playQueueBuilder(any())).thenReturn(
            flowOf(queueOf(TEST_HANDLE).copy(startedStreamingServer = true))
        )
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()
        clearViewModel()
        advanceUntilIdle()

        // The launch did not own the server, but resolving the siblings' streams needed one and
        // this player is what started it.
        verify(httpServerStopUseCase).invoke()
    }

    @Test
    fun `test that uiState follows the player onto the next item in the queue`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(
                currentMediaHandle = NEXT_HANDLE,
                currentMediaName = NEXT_FILE_NAME,
            )

            val state = awaitUntilData { it.currentPlayingHandle == NEXT_HANDLE }
            assertThat(state.currentPlayingItemName).isEqualTo(NEXT_FILE_NAME)
        }
    }

    @Test
    fun `test that uiState shows the launched video until the player reports an item`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            val state = awaitUntilData { true }
            assertThat(state.currentPlayingHandle).isEqualTo(TEST_HANDLE)
            assertThat(state.currentPlayingItemName).isEqualTo(TEST_FILE_NAME)
        }
    }

    @Test
    fun `test that the audio player is paused while the video player exists`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())

        initViewModel()

        verify(audioPlayerInterruption).pause()
    }

    @Test
    fun `test that the audio player is resumed when the video player goes away`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        clearViewModel()

        verify(audioPlayerInterruption).resume()
    }

    @Test
    fun `test that the audio player is paused before playback starts`() = runTest {
        // The order is what makes the resume work. Playback takes audio focus, which pauses the
        // audio player as well, and a command that arrives after that finds it already paused,
        // records nothing, and leaves it silent for good.
        val queue = queueOf(TEST_HANDLE)
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        whenever(playQueueBuilder(any())).thenReturn(flowOf(queue))
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        inOrder(audioPlayerInterruption, gateway) {
            verify(audioPlayerInterruption).pause()
            verify(gateway).setPlaySources(queue.mediaItems, 0)
            verify(gateway).play()
        }
    }

    @Test
    fun `test that the audio player is paused even when the launch is rejected`() = runTest {
        // The live player pauses in onCreate, before it knows whether there is anything to play,
        // and resumes in onDestroy. Leaving the audio playing here would be a difference the user
        // can hear.
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource(fileName = null))

        initViewModel()

        verify(audioPlayerInterruption).pause()
    }

    /**
     * Backgrounding reads the state the screen last showed, so the click-style tests above apply
     * here too: the value only stands while something is collecting.
     */
    private suspend fun backgroundWith(playWhenReady: Boolean) {
        playerState.value = VideoControllerState(playWhenReady = playWhenReady)
        underTest.uiState.test {
            awaitUntilPlayWhenReady(playWhenReady)
            underTest.onScreenBackgrounded()
        }
    }

    @Test
    fun `test that onScreenBackgrounded pauses without user intent when playback is running`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            backgroundWith(playWhenReady = true)

            verify(gateway).pauseWithoutUserIntent()
            // The plain pause is what the button uses, and it is the one Media3 attributes to the
            // user — reaching for it here is the bug this whole path exists to avoid.
            verify(gateway, never()).pause()
        }

    @Test
    fun `test that onScreenBackgrounded does not pause when playback is already paused`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            backgroundWith(playWhenReady = false)

            verify(gateway, never()).pauseWithoutUserIntent()
            verify(gateway, never()).pause()
        }

    @Test
    fun `test that onScreenForegrounded resumes playback that was running when the screen went away`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()
            backgroundWith(playWhenReady = true)

            underTest.onScreenForegrounded()

            verify(gateway).play()
        }

    @Test
    fun `test that onScreenForegrounded does not resume playback the user had paused before leaving`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()
            backgroundWith(playWhenReady = false)

            underTest.onScreenForegrounded()

            verify(gateway, never()).play()
        }

    @Test
    fun `test that onScreenForegrounded resumes only the return that followed a backgrounded playback`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()
            backgroundWith(playWhenReady = true)

            underTest.onScreenForegrounded()
            // A second start without an intervening stop: the screen is already showing, and
            // playback may since have been paused by the user.
            underTest.onScreenForegrounded()

            verify(gateway, times(1)).play()
        }

    @Test
    fun `test that onScreenBackgrounded does nothing when the launch was rejected`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource(fileName = null))
        initViewModel()

        underTest.onScreenBackgrounded()
        underTest.onScreenForegrounded()

        verify(gateway, never()).pauseWithoutUserIntent()
        verify(gateway, never()).play()
    }

    @Test
    fun `test that the title falls back to the file name when the item carries no title tag`() =
        runTest {
            whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                // A name the launch did not carry, so the assertion cannot be satisfied by the
                // resolved launch state before the player has reported anything. This is also
                // the real case: the queue moving on to a sibling the launch knew nothing about.
                playerState.value = VideoControllerState(currentMediaName = NEXT_FILE_NAME)
                val state = awaitUntilData { it.currentPlayingItemName == NEXT_FILE_NAME }
                assertThat(state.currentPlayingItemTitle).isEqualTo(NEXT_FILE_NAME)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the title tag is shown when the item carries one`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(
                currentMediaName = NEXT_FILE_NAME,
                title = TEST_TITLE_TAG,
            )
            // Awaited on the name rather than the title, so a lost title tag fails on the
            // assertion below and says so, instead of timing out with nothing to read.
            val state = awaitUntilData { it.currentPlayingItemName == NEXT_FILE_NAME }
            assertThat(state.currentPlayingItemTitle).isEqualTo(TEST_TITLE_TAG)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the controls are on screen when the player opens`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitUntilData { true }.areControlsVisible).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the controls hide once the picture has been moving for the delay`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.areControlsVisible }
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS + 1)
            assertThat(awaitUntilData { !it.areControlsVisible }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the controls stay on screen while playback is paused`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = false, isReady = true)
            awaitUntilPlayWhenReady(false)
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS * 2)
            // The latest state after the delay has passed: still on screen, so no countdown ran.
            val latest = expectMostRecentItem() as VideoPlayerUiState.Data
            assertThat(latest.areControlsVisible).isTrue()
        }
    }

    @Test
    fun `test that the controls stay on screen while the player buffers`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            // playWhenReady on its own is not enough: the spinner lives in the play/pause button,
            // so hiding the strip mid-load would take the only sign of progress with it.
            playerState.value = VideoControllerState(playWhenReady = true, isBuffering = true)
            awaitUntilData { it.isLoading }
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS * 2)
            val latest = expectMostRecentItem() as VideoPlayerUiState.Data
            assertThat(latest.areControlsVisible).isTrue()
        }
    }

    @Test
    fun `test that onPlayerTap hides the controls when they are on screen`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { it.areControlsVisible }
            underTest.onPlayerTap()
            assertThat(awaitUntilData { !it.areControlsVisible }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPlayerTap does not schedule a hide while playback is paused`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = false, isReady = true)
            awaitUntilPlayWhenReady(false)
            // Hide by hand, then bring them back: showing them must not start a countdown while
            // the picture is standing still.
            underTest.onPlayerTap()
            awaitUntilData { !it.areControlsVisible }
            underTest.onPlayerTap()
            awaitUntilData { it.areControlsVisible }

            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS * 2)
            // No further emission at all, and the state still says visible: nothing scheduled a
            // hide. Read from the state rather than the queue, which is empty for that reason.
            expectNoEvents()
            val current = underTest.uiState.value as VideoPlayerUiState.Data
            assertThat(current.areControlsVisible).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPlayerTap does not schedule a hide once playback has ended`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            // The end of an item leaves playWhenReady set — the player stops, the intent does
            // not — so the countdown has to read the motion rather than the intent. Without that
            // the controls could never be brought back for good on the last frame.
            playerState.value = VideoControllerState(playWhenReady = true, isEnded = true)
            // The ended state is the first one that is not loading, so this waits for it rather
            // than matching the resolved launch, whose isPlaying is false as well.
            awaitUntilData { !it.isLoading }
            underTest.onPlayerTap()
            awaitUntilData { !it.areControlsVisible }
            underTest.onPlayerTap()
            awaitUntilData { it.areControlsVisible }

            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS * 2)
            expectNoEvents()
            val current = underTest.uiState.value as VideoPlayerUiState.Data
            assertThat(current.areControlsVisible).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that seeking by a step gives the controls the full delay again`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.areControlsVisible }

            // Most of the way through the countdown, then a seek press. Pressing one of these
            // several times in a row must not run out of time part way through.
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            underTest.onRewindClick()
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            underTest.onFastForwardClick()
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            // Read from the state rather than the queue: combine emits once per source, so the
            // queue holds duplicates that say nothing about whether a hide has happened.
            assertThat((underTest.uiState.value as VideoPlayerUiState.Data).areControlsVisible)
                .isTrue()

            // And the countdown is still live: it fires once a whole delay has passed with no
            // further press.
            advanceTimeBy(1_000)
            assertThat(awaitUntilData { !it.areControlsVisible }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that scrubbing gives the controls the full delay again`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(
                playWhenReady = true,
                isReady = true,
                durationMs = TEST_DURATION_MS,
            )
            awaitUntilData { it.durationMs == TEST_DURATION_MS }

            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            underTest.onSeekTo(TEST_POSITION_MS)
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            assertThat((underTest.uiState.value as VideoPlayerUiState.Data).areControlsVisible)
                .isTrue()

            advanceTimeBy(1_000)
            assertThat(awaitUntilData { !it.areControlsVisible }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that seeking by a step does not show the controls when they are hidden`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.areControlsVisible }
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS + 1)
            awaitUntilData { !it.areControlsVisible }

            // A seek can still arrive from a hardware key or a headset while the controls are
            // away, and it must not put them back on screen.
            underTest.onRewindClick()
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS * 2)
            expectNoEvents()
            assertThat((underTest.uiState.value as VideoPlayerUiState.Data).areControlsVisible)
                .isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onPlayerTap restarts the delay when it brings the controls back`() = runTest {
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.areControlsVisible }
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS + 1)
            awaitUntilData { !it.areControlsVisible }

            underTest.onPlayerTap()
            awaitUntilData { it.areControlsVisible }
            // Most of the way through a fresh delay: nothing yet, which would not hold if the
            // countdown had carried on from where the first one left off.
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            expectNoEvents()
            // And it still fires once the whole delay has passed since the tap.
            advanceTimeBy(1_000)
            assertThat(awaitUntilData { !it.areControlsVisible }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        const val LAUNCH_ID = "launch-id"
        const val TEST_HANDLE = 123456L
        const val TEST_FILE_NAME = "video.mp4"
        const val TEST_TITLE_TAG = "The California Coast"
        const val NEXT_HANDLE = 654321L
        const val NEXT_FILE_NAME = "next-video.mp4"
        const val TEST_DURATION_MS = 225_000L
        const val TEST_POSITION_MS = 72_000L

        val CONTROLS_AUTO_HIDE_DELAY_MS =
            VideoPlayerViewModel.CONTROLS_AUTO_HIDE_DELAY.inWholeMilliseconds
    }
}
