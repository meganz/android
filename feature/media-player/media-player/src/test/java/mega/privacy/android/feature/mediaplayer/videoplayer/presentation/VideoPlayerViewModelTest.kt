package mega.privacy.android.feature.mediaplayer.videoplayer.presentation

import android.net.Uri
import android.view.TextureView
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.analytics.tracker.AnalyticsTracker
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.call.IsParticipatingInChatCallUseCase
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerStopUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.MonitorVideoShuffleEnabledUseCase
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioPlayerInterruptionGateway
import mega.privacy.android.feature.mediaplayer.data.gateway.VideoMediaControllerGateway
import mega.privacy.android.feature.mediaplayer.data.model.PlayerIndex
import mega.privacy.android.feature.mediaplayer.data.model.VideoControllerState
import mega.privacy.android.feature.mediaplayer.data.model.VideoQueueItem
import mega.privacy.android.feature.mediaplayer.videoplayer.navigation.VideoPlayerLaunchSourceHolder
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.mapper.VideoQueueTitleMapper
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerOrientation
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerUiState
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoQueueTitle
import mega.privacy.mobile.analytics.core.event.identifier.EventIdentifier
import mega.privacy.mobile.analytics.event.VideoPlayerFullScreenPressedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerOpenedWithShuffleOnEvent
import mega.privacy.mobile.analytics.event.VideoPlayerOriginalPressedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerRotateToLandscapePressedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerRotateToPortraitPressedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerShuffleDisabledEvent
import mega.privacy.mobile.analytics.event.VideoPlayerShuffleEnabledEvent
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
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
    private val videoQueueTitleMapper = mock<VideoQueueTitleMapper>()
    private val httpServerStopUseCase = mock<HttpServerStopUseCase>()
    private val isParticipatingInChatCallUseCase = mock<IsParticipatingInChatCallUseCase>()
    private val textureView = mock<TextureView>()
    private val audioPlayerInterruption = mock<AudioPlayerInterruptionGateway>()
    private val monitorVideoShuffleEnabledUseCase = mock<MonitorVideoShuffleEnabledUseCase>()

    // A list, because the extension's own events are a set and would hide an event tracked twice.
    private val trackedEvents = mutableListOf<EventIdentifier>()

    @RegisterExtension
    val analyticsExtension = AnalyticsTestExtension(
        tracker = object : AnalyticsTracker {
            override fun trackEvent(eventIdentifier: EventIdentifier) {
                trackedEvents.add(eventIdentifier)
            }
        },
    )

    private lateinit var playerState: MutableStateFlow<VideoControllerState>
    private lateinit var underTest: VideoPlayerViewModel

    @BeforeEach
    fun setUp() {
        reset(
            launchSourceHolder,
            gateway,
            videoQueueTitleMapper,
            textureView,
            audioPlayerInterruption,
            httpServerStopUseCase,
            isParticipatingInChatCallUseCase,
            monitorVideoShuffleEnabledUseCase,
        )
        playerState = MutableStateFlow(VideoControllerState())
        whenever(gateway.playerState).thenReturn(playerState)
        whenever(monitorVideoShuffleEnabledUseCase()).thenReturn(flowOf(false))
        trackedEvents.clear()
    }

    private fun TestScope.initViewModel() {
        underTest = VideoPlayerViewModel(
            launchId = LAUNCH_ID,
            launchSourceHolder = launchSourceHolder,
            gateway = gateway,
            videoQueueTitleMapper = videoQueueTitleMapper,
            audioPlayerInterruption = audioPlayerInterruption,
            httpServerStopUseCase = httpServerStopUseCase,
            isParticipatingInChatCallUseCase = isParticipatingInChatCallUseCase,
            monitorVideoShuffleEnabledUseCase = monitorVideoShuffleEnabledUseCase,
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
        isPlaylist: Boolean = true,
    ) = VideoPlayerLaunchSource(
        contentUri = contentUri,
        handle = handle,
        fileName = fileName,
        sourceType = sourceType,
        needStopHttpServer = needStopHttpServer,
        isPlaylist = isPlaylist,
    )

    private suspend fun assertRejected() {
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(VideoPlayerUiState.InvalidLaunchSource)
        }
    }

    @Test
    fun `test that uiState emits Data when the holder returns a launch source`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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

    @ParameterizedTest(name = "isPlaylist = {0}")
    @ValueSource(booleans = [true, false])
    fun `test that uiState takes isPlaylist from the launch source`(isPlaylist: Boolean) = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID))
            .thenReturn(launchSource(isPlaylist = isPlaylist))
        initViewModel()

        underTest.uiState.test {
            assertThat((awaitItem() as VideoPlayerUiState.Data).isPlaylist).isEqualTo(isPlaylist)
        }
    }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the holder returns nothing`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(null)
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(VideoPlayerUiState.InvalidLaunchSource)
        }
    }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the launch source type is Invalid`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID))
                .thenReturn(launchSource(sourceType = VideoPlayerLaunchSourceType.Invalid))
            initViewModel()

            assertRejected()
        }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the content URI is missing`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource(contentUri = null))
        initViewModel()

        assertRejected()
    }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the node handle is invalid`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID))
            .thenReturn(launchSource(handle = INVALID_HANDLE))
        initViewModel()

        assertRejected()
    }

    @Test
    fun `test that uiState emits InvalidLaunchSource when the file name is missing`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource(fileName = null))
        initViewModel()

        assertRejected()
    }

    @Test
    fun `test that uiState emits Data when the launch source type is Unknown`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID))
            .thenReturn(launchSource(sourceType = VideoPlayerLaunchSourceType.Unknown))
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitItem()).isInstanceOf(VideoPlayerUiState.Data::class.java)
        }
    }

    @Test
    fun `test that the launch source is read with the id the ViewModel was created with`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test { awaitItem() }

            verify(launchSourceHolder).peek(LAUNCH_ID)
        }

    @Test
    fun `test that the launch source is read once however often the state is collected`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test { awaitItem() }
            underTest.uiState.test { awaitItem() }

            // The holder hands a source out once, so a second read would come back empty and the
            // player would close itself mid-session.
            verify(launchSourceHolder).peek(LAUNCH_ID)
        }

    @Test
    fun `test that onSurfaceReady attaches the surface`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.onSurfaceReady(textureView)

        verify(gateway).attachSurface(textureView)
    }

    @Test
    fun `test that onSurfaceReady asks again when the surface is recreated`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.onSurfaceReady(textureView)
            underTest.onSurfaceReady(textureView)
            advanceUntilIdle()

            // Asking twice is deliberate: the service answers the second ask with nothing when it
            // has already prepared this launch, and with a rebuild when the first attempt failed.
            // Latching it here instead would leave a failed build with nothing to retry it.
            verify(gateway, times(2)).prepareLaunch(LAUNCH_ID)
            verify(gateway, times(2)).attachSurface(textureView)
        }

    @Test
    fun `test that onSurfaceReady does not play when the launch source is unusable`() = runTest {
        // A rejected launch can still carry a content URI, so the decision has to come from the
        // resolved state rather than from the URI being present.
        whenever(launchSourceHolder.peek(LAUNCH_ID))
            .thenReturn(launchSource(handle = INVALID_HANDLE))
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        verify(gateway, never()).prepareLaunch(any())
    }

    @Test
    fun `test that the launch source is reclaimed from the holder on clear`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        clearViewModel()
        advanceUntilIdle()

        // The service takes the entry when it prepares the launch, but a rejected launch, or one
        // whose prepare never reached a connected player, is never taken. The holder is a
        // process-wide singleton, so an entry nothing removes stays for the life of the process.
        verify(launchSourceHolder).consume(LAUNCH_ID)
    }

    @Test
    fun `test that the launch source is reclaimed even when the launch was rejected`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID))
            .thenReturn(launchSource(handle = INVALID_HANDLE))
        initViewModel()

        clearViewModel()
        advanceUntilIdle()

        // A rejected launch never reaches the service at all, so this is the only thing that
        // takes its entry away.
        verify(launchSourceHolder).consume(LAUNCH_ID)
    }

    @Test
    fun `test that a launch the service never took stops the streaming server`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID))
            .thenReturn(launchSource(needStopHttpServer = true))
        whenever(launchSourceHolder.consume(LAUNCH_ID))
            .thenReturn(launchSource(needStopHttpServer = true))
        initViewModel()

        clearViewModel()
        advanceUntilIdle()

        // Getting a source back means the service never took it, so nothing moved and this route
        // is still the owner of what the launch handed over.
        verify(httpServerStopUseCase).invoke()
    }

    @Test
    fun `test that a launch the service took leaves the streaming server to it`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID))
            .thenReturn(launchSource(needStopHttpServer = true))
        // Null is what the holder returns once the service has taken the entry.
        whenever(launchSourceHolder.consume(LAUNCH_ID)).thenReturn(null)
        initViewModel()

        clearViewModel()
        advanceUntilIdle()

        verify(httpServerStopUseCase, never()).invoke()
    }

    @Test
    fun `test that a reclaimed launch with no server to stop leaves it alone`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID))
            .thenReturn(launchSource(needStopHttpServer = false))
        whenever(launchSourceHolder.consume(LAUNCH_ID))
            .thenReturn(launchSource(needStopHttpServer = false))
        initViewModel()

        clearViewModel()
        advanceUntilIdle()

        // Something else started it and is still using it — a local file needs no server at all,
        // and stopping one we were not given would break whoever did start it.
        verify(httpServerStopUseCase, never()).invoke()
    }

    @Test
    fun `test that onSurfaceReleased clears the surface`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.onSurfaceReleased()

        verify(gateway).clearSurface()
    }

    @Test
    fun `test that onPlayPauseClick pauses when playback is running`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(null)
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(null)
        initViewModel()

        underTest.uiState.test {
            while (awaitItem() !is VideoPlayerUiState.InvalidLaunchSource) Unit
            underTest.onSeekTo(TEST_POSITION_MS)
        }

        verify(gateway, never()).seekTo(any())
    }

    @Test
    fun `test that the transport controls reach the player once the launch resolves`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(null)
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilPlayWhenReady(expected = false)

            playerState.value = VideoControllerState(playWhenReady = true)

            awaitUntilPlayWhenReady(expected = true)
        }
    }

    @Test
    fun `test that uiState keeps playWhenReady set while the player rebuffers`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        clearViewModel()

        verify(gateway).release()
    }

    @Test
    fun `test that uiState follows the player onto the next item in the queue`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            val state = awaitUntilData { true }
            assertThat(state.currentPlayingHandle).isEqualTo(TEST_HANDLE)
            assertThat(state.currentPlayingItemName).isEqualTo(TEST_FILE_NAME)
        }
    }

    @Test
    fun `test that the audio player is paused while the video player exists`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())

        initViewModel()

        verify(audioPlayerInterruption).pause()
    }

    @Test
    fun `test that the audio player is resumed when the video player goes away`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        clearViewModel()

        verify(audioPlayerInterruption).resume()
    }

    @Test
    fun `test that the audio player is paused before playback starts`() = runTest {
        // The order is what makes the resume work. Playback takes audio focus, which pauses the
        // audio player as well, and a command that arrives after that finds it already paused,
        // records nothing, and leaves it silent for good.
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.onSurfaceReady(textureView)
        advanceUntilIdle()

        inOrder(audioPlayerInterruption, gateway) {
            verify(audioPlayerInterruption).pause()
            verify(gateway).prepareLaunch(LAUNCH_ID)
        }
    }

    @Test
    fun `test that the audio player is paused even when the launch is rejected`() = runTest {
        // The live player pauses in onCreate, before it knows whether there is anything to play,
        // and resumes in onDestroy. Leaving the audio playing here would be a difference the user
        // can hear.
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource(fileName = null))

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
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            backgroundWith(playWhenReady = false)

            verify(gateway, never()).pauseWithoutUserIntent()
            verify(gateway, never()).pause()
        }

    @Test
    fun `test that onScreenForegrounded resumes playback that was running when the screen went away`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()
            backgroundWith(playWhenReady = true)

            underTest.onScreenForegrounded()

            verify(gateway).play()
        }

    @Test
    fun `test that onScreenForegrounded does not resume playback the user had paused before leaving`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()
            backgroundWith(playWhenReady = false)

            underTest.onScreenForegrounded()

            verify(gateway, never()).play()
        }

    @Test
    fun `test that onScreenForegrounded resumes only the return that followed a backgrounded playback`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource(fileName = null))
        initViewModel()

        underTest.onScreenBackgrounded()
        underTest.onScreenForegrounded()

        verify(gateway, never()).pauseWithoutUserIntent()
        verify(gateway, never()).play()
    }

    @Test
    fun `test that the title falls back to the file name when the item carries no title tag`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitUntilData { true }.areControlsVisible).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the controls hide once the picture has been moving for the delay`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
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

    @Test
    fun `test that the transport buttons follow what the player will accept`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(
                hasNext = true,
                hasPrevious = true,
                canRewind = true,
                canFastForward = true,
            )
            val enabled = awaitUntilData { it.hasNext }
            assertThat(enabled.hasPrevious).isTrue()
            assertThat(enabled.canRewind).isTrue()
            assertThat(enabled.canFastForward).isTrue()

            // The last item of a queue: everything but a move forward stays available.
            playerState.value = VideoControllerState(
                hasNext = false,
                hasPrevious = true,
                canRewind = true,
                canFastForward = true,
            )
            val atEnd = awaitUntilData { !it.hasNext }
            assertThat(atEnd.hasPrevious).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the transport buttons start inert before the player answers`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            val first = awaitUntilData { true }
            assertThat(first.hasNext).isFalse()
            assertThat(first.hasPrevious).isFalse()
            assertThat(first.canRewind).isFalse()
            assertThat(first.canFastForward).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the more options sheet opens and closes`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { true }
            underTest.onMoreOptionsClick()
            assertThat(awaitUntilData { it.isMoreOptionsShown }).isNotNull()

            underTest.onMoreOptionsDismissed()
            assertThat(awaitUntilData { !it.isMoreOptionsShown }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the controls stay on screen while the more options sheet is open`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.isPlaying }

            underTest.onMoreOptionsClick()
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS * 2)

            val state = expectMostRecentItem() as VideoPlayerUiState.Data
            assertThat(state.isMoreOptionsShown).isTrue()
            assertThat(state.areControlsVisible).isTrue()
        }
    }

    @Test
    fun `test that onMoreOptionsDismissed restarts the countdown when the video is playing`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
                awaitUntilData { it.isPlaying }

                underTest.onMoreOptionsClick()
                advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS * 2)
                underTest.onMoreOptionsDismissed()
                advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS + 1)

                assertThat(awaitUntilData { !it.areControlsVisible }).isNotNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the queue reaches the ui state in the order the player holds it`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(
                queueItems = listOf(queueItem(0, "first.mp4"), queueItem(1, "second.mp4")),
                currentQueueIndex = 1,
            )
            val state = awaitUntilData { it.queueItems.isNotEmpty() }
            assertThat(state.queueItems.map { it.name })
                .containsExactly("first.mp4", "second.mp4").inOrder()
            assertThat(state.currentQueueIndex).isEqualTo(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that opening the more options sheet brings back controls that were hidden`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                awaitUntilData { true }
                underTest.onPlayerTap()
                awaitUntilData { !it.areControlsVisible }

                underTest.onMoreOptionsClick()

                assertThat(awaitUntilData { it.isMoreOptionsShown && it.areControlsVisible })
                    .isNotNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that uiState carries the queue title when the launch resolves to one`() = runTest {
        val source = launchSource()
        val title = VideoQueueTitle.Text("Holiday")
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(source)
        whenever(videoQueueTitleMapper(source)).thenReturn(title)
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitUntilData { it.queueTitle == title }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that uiState has no queue title when resolving it fails`() = runTest {
        val source = launchSource()
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(source)
        whenever(videoQueueTitleMapper(source)).thenThrow(RuntimeException())
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitUntilData { true }.queueTitle).isNull()
            cancelAndIgnoreRemainingEvents()
        }
        verify(videoQueueTitleMapper).invoke(source)
    }

    @Test
    fun `test that opening the queue brings back controls that were hidden`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { true }
            underTest.onPlayerTap()
            awaitUntilData { !it.areControlsVisible }

            underTest.onPlayQueueClick()

            assertThat(awaitUntilData { it.isQueueShown && it.areControlsVisible }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @ParameterizedTest(name = "queue open: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that onPlayerTap leaves the controls alone under the queue or the sheet`(
        queueOpen: Boolean,
    ) = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { true }
            if (queueOpen) underTest.onPlayQueueClick() else underTest.onMoreOptionsClick()
            awaitUntilData { it.isQueueShown || it.isMoreOptionsShown }

            underTest.onPlayerTap()
            advanceUntilIdle()

            expectNoEvents()
            assertThat((underTest.uiState.value as VideoPlayerUiState.Data).areControlsVisible)
                .isTrue()
        }
    }

    @Test
    fun `test that onQueueDismissed closes the queue and restarts the countdown when playing`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
                awaitUntilData { it.isPlaying }
                underTest.onPlayQueueClick()
                advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS * 2)

                underTest.onQueueDismissed()
                assertThat(awaitUntilData { !it.isQueueShown }.areControlsVisible).isTrue()
                advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS + 1)

                assertThat(awaitUntilData { !it.areControlsVisible }).isNotNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the controls stay on screen while the queue is open`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.isPlaying }

            underTest.onPlayQueueClick()
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS * 2)

            val state = expectMostRecentItem() as VideoPlayerUiState.Data
            assertThat(state.isQueueShown).isTrue()
            assertThat(state.areControlsVisible).isTrue()
        }
    }

    @Test
    fun `test that onPlayQueueClick pauses playback without user intent when playing`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.isPlaying }

            underTest.onPlayQueueClick()

            verify(gateway).pauseWithoutUserIntent()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueDismissed resumes the playback that opening the queue paused`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
                awaitUntilData { it.isPlaying }
                underTest.onPlayQueueClick()
                awaitUntilData { it.isQueueShown }

                underTest.onQueueDismissed()
                underTest.onQueueDismissed()

                verify(gateway, times(1)).play()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the queue leaves playback alone when it was already paused`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { !it.playWhenReady }

            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }
            underTest.onQueueDismissed()

            verify(gateway, never()).pauseWithoutUserIntent()
            verify(gateway, never()).play()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun threeItemQueue(playing: Int = 0) = VideoControllerState(
        queueItems = listOf(
            queueItem(0, "first.mp4"),
            queueItem(1, "second.mp4"),
            queueItem(2, "third.mp4"),
        ),
        currentQueueIndex = playing,
    )

    @Test
    fun `test that onQueueSelectClick puts the open queue in select mode`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()

            underTest.onQueueSelectClick()

            val state = awaitUntilData { it.isQueueInSelectMode }
            assertThat(state.selectedQueueHandles).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueSelectClick does nothing when the queue is closed`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { true }

            underTest.onQueueSelectClick()
            underTest.onPlayQueueClick()

            assertThat(awaitUntilData { it.isQueueShown }.isQueueInSelectMode).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueItemClick selects and unselects the item in select mode`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()

            underTest.onQueueItemClick(queueItem(1, "second.mp4"))
            underTest.onQueueItemClick(queueItem(2, "third.mp4"))
            assertThat(awaitUntilData { it.selectedQueueHandles.size == 2 }.selectedQueueHandles)
                .containsExactly(2L, 3L)

            underTest.onQueueItemClick(queueItem(1, "second.mp4"))
            assertThat(awaitUntilData { it.selectedQueueHandles.size == 1 }.selectedQueueHandles)
                .containsExactly(3L)
            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway, never()).seekToItem(any())
    }

    @Test
    fun `test that onQueueItemClick does not select the playing item`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue(playing = 1)
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()

            underTest.onQueueItemClick(queueItem(1, "second.mp4"))
            underTest.onQueueItemClick(queueItem(0, "first.mp4"))

            assertThat(awaitUntilData { it.selectedQueueHandles.isNotEmpty() }.selectedQueueHandles)
                .containsExactly(1L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueRemoveClick removes the selected items and leaves select mode`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                playerState.value = threeItemQueue()
                awaitUntilData { it.queueItems.size == 3 }
                underTest.onPlayQueueClick()
                underTest.onQueueSelectClick()
                underTest.onQueueItemClick(queueItem(1, "second.mp4"))
                underTest.onQueueItemClick(queueItem(2, "third.mp4"))
                awaitUntilData { it.selectedQueueHandles.size == 2 }

                underTest.onQueueRemoveClick()

                val state = awaitUntilData { !it.isQueueInSelectMode }
                assertThat(state.isQueueShown).isTrue()
                assertThat(state.selectedQueueHandles).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
            verify(gateway).removeItems(setOf(PlayerIndex(1), PlayerIndex(2)))
        }

    @Test
    fun `test that onQueueRemoveClick uses the player index the item has now`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()
            underTest.onQueueItemClick(queueItem(2, "third.mp4"))
            awaitUntilData { it.selectedQueueHandles.size == 1 }
            // The second item leaves the queue, so the third one moves up to its index.
            playerState.value = VideoControllerState(
                queueItems = listOf(
                    queueItem(0, "first.mp4"),
                    queueItem(2, "third.mp4").copy(playerIndex = PlayerIndex(1)),
                ),
                currentQueueIndex = 0,
            )
            awaitUntilData { it.queueItems.size == 2 }

            underTest.onQueueRemoveClick()

            awaitUntilData { !it.isQueueInSelectMode }
            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway).removeItems(setOf(PlayerIndex(1)))
    }

    @Test
    fun `test that uiState drops a selected item that left the queue`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()
            underTest.onQueueItemClick(queueItem(1, "second.mp4"))
            underTest.onQueueItemClick(queueItem(2, "third.mp4"))
            awaitUntilData { it.selectedQueueHandles.size == 2 }

            playerState.value = VideoControllerState(
                queueItems = listOf(queueItem(0, "first.mp4"), queueItem(1, "second.mp4")),
                currentQueueIndex = 0,
            )

            val state = awaitUntilData { it.queueItems.size == 2 }
            assertThat(state.selectedQueueHandles).containsExactly(2L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that uiState drops a selected item that started to play`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()
            underTest.onQueueItemClick(queueItem(1, "second.mp4"))
            underTest.onQueueItemClick(queueItem(2, "third.mp4"))
            awaitUntilData { it.selectedQueueHandles.size == 2 }

            playerState.value = threeItemQueue(playing = 1)

            val state = awaitUntilData { it.currentQueueIndex == 1 }
            assertThat(state.selectedQueueHandles).containsExactly(3L)

            underTest.onQueueRemoveClick()
            awaitUntilData { !it.isQueueInSelectMode }
            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway).removeItems(setOf(PlayerIndex(2)))
    }

    @Test
    fun `test that an item that played is not selected again when playback moves on`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()
            underTest.onQueueItemClick(queueItem(1, "second.mp4"))
            awaitUntilData { it.selectedQueueHandles.size == 1 }

            playerState.value = threeItemQueue(playing = 1)
            awaitUntilData { it.currentQueueIndex == 1 && it.selectedQueueHandles.isEmpty() }
            playerState.value = threeItemQueue(playing = 2)

            val state = awaitUntilData { it.currentQueueIndex == 2 }
            assertThat(state.selectedQueueHandles).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueItemClick does not select an item without a handle`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()

            underTest.onQueueItemClick(queueItem(1, "second.mp4").copy(handle = null))
            underTest.onQueueItemClick(queueItem(2, "third.mp4"))

            assertThat(awaitUntilData { it.selectedQueueHandles.isNotEmpty() }.selectedQueueHandles)
                .containsExactly(3L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that closing the queue leaves select mode`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()
            underTest.onQueueItemClick(queueItem(1, "second.mp4"))
            awaitUntilData { it.selectedQueueHandles.size == 1 }

            underTest.onQueueDismissed()
            awaitUntilData { !it.isQueueShown }
            underTest.onPlayQueueClick()

            val state = awaitUntilData { it.isQueueShown }
            assertThat(state.isQueueInSelectMode).isFalse()
            assertThat(state.selectedQueueHandles).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueBackClick leaves select mode and keeps the queue open`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()
            underTest.onQueueItemClick(queueItem(1, "second.mp4"))
            awaitUntilData { it.selectedQueueHandles.size == 1 }

            underTest.onQueueBackClick()

            val state = awaitUntilData { !it.isQueueInSelectMode }
            assertThat(state.isQueueShown).isTrue()
            assertThat(state.selectedQueueHandles).isEmpty()

            underTest.onQueueBackClick()
            awaitUntilData { !it.isQueueShown }
            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway, never()).removeItems(any())
    }

    @Test
    fun `test that onQueueSearchModeChange keeps the query when the search is already open`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }

            underTest.onQueueSearchModeChange(true)
            underTest.onQueueSearchQueryChange("sec")
            awaitUntilData { it.queueSearchQuery == "sec" }
            underTest.onQueueSearchModeChange(true)

            expectNoEvents()
            assertThat((underTest.uiState.value as VideoPlayerUiState.Data).queueSearchQuery)
                .isEqualTo("sec")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueSearchQueryChange does not reopen the search after it closes`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                playerState.value = threeItemQueue()
                awaitUntilData { it.queueItems.size == 3 }
                underTest.onPlayQueueClick()
                underTest.onQueueSearchModeChange(true)
                underTest.onQueueSearchQueryChange("sec")
                awaitUntilData { it.queueSearchQuery == "sec" }

                // The search bar closes and then clears its query, in this order.
                underTest.onQueueSearchModeChange(false)
                underTest.onQueueSearchQueryChange("")
                underTest.onQueueSelectClick()

                val state = awaitUntilData { it.isQueueInSelectMode }
                assertThat(state.queueSearchQuery).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onQueueSearchModeChange does not open the search when the queue is closed`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                playerState.value = threeItemQueue()
                awaitUntilData { it.queueItems.size == 3 }

                underTest.onQueueSearchModeChange(true)

                expectNoEvents()
                assertThat((underTest.uiState.value as VideoPlayerUiState.Data).queueSearchQuery)
                    .isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onQueueSearchModeChange does not open the search in select mode`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSelectClick()
            awaitUntilData { it.isQueueInSelectMode }

            underTest.onQueueSearchModeChange(true)
            underTest.onQueueSearchQueryChange("sec")
            underTest.onQueueBackClick()

            assertThat(awaitUntilData { !it.isQueueInSelectMode }.queueSearchQuery).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueSelectClick does nothing while the search is open`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSearchModeChange(true)
            underTest.onQueueSearchQueryChange("sec")
            awaitUntilData { it.queueSearchQuery == "sec" }

            underTest.onQueueSelectClick()
            underTest.onQueueSearchModeChange(true)
            underTest.onQueueSearchQueryChange("seco")

            assertThat(awaitUntilData { it.queueSearchQuery == "seco" }.isQueueInSelectMode)
                .isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueBackClick closes the search and keeps the queue open`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSearchModeChange(true)
            underTest.onQueueSearchQueryChange("sec")
            awaitUntilData { it.queueSearchQuery == "sec" }

            underTest.onQueueBackClick()

            assertThat(awaitUntilData { it.queueSearchQuery == null }.isQueueShown).isTrue()

            underTest.onQueueBackClick()
            awaitUntilData { !it.isQueueShown }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueItemClick plays the item and closes the search with the queue`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            whenever(isParticipatingInChatCallUseCase()).thenReturn(false)
            initViewModel()

            underTest.uiState.test {
                playerState.value = threeItemQueue()
                awaitUntilData { it.queueItems.size == 3 }
                underTest.onPlayQueueClick()
                underTest.onQueueSearchModeChange(true)
                underTest.onQueueSearchQueryChange("third")
                awaitUntilData { it.queueSearchQuery == "third" }

                underTest.onQueueItemClick(queueItem(2, "third.mp4"))

                awaitUntilData { !it.isQueueShown && it.queueSearchQuery == null }
                cancelAndIgnoreRemainingEvents()
            }
            verify(gateway).seekToItem(PlayerIndex(2))
        }

    @Test
    fun `test that onQueueItemMove does nothing while the search is open`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            underTest.onQueueSearchModeChange(true)
            awaitUntilData { it.queueSearchQuery == "" }

            underTest.onQueueItemMove(from = 1, to = 2)

            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway, never()).moveItem(PlayerIndex(anyInt()), PlayerIndex(anyInt()))
    }

    @Test
    fun `test that onQueueItemClick plays the item by its player index and closes the queue`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            whenever(isParticipatingInChatCallUseCase()).thenReturn(false)
            initViewModel()

            underTest.uiState.test {
                playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
                awaitUntilData { it.isPlaying }
                underTest.onPlayQueueClick()
                awaitUntilData { it.isQueueShown }

                underTest.onQueueItemClick(queueItem(2, "third.mp4"))

                awaitUntilData { !it.isQueueShown }
                inOrder(gateway) {
                    verify(gateway).seekToItem(PlayerIndex(2))
                    verify(gateway).play()
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onQueueItemClick does nothing during a chat call`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { true }
            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }

            underTest.onQueueItemClick(queueItem(1, "second.mp4"))
            advanceUntilIdle()

            verify(gateway, never()).seekToItem(any())
            assertThat((underTest.uiState.value as VideoPlayerUiState.Data).isQueueShown).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueItemClick still plays the item when the chat call check fails`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            whenever(isParticipatingInChatCallUseCase()).thenThrow(IllegalStateException())
            initViewModel()

            underTest.uiState.test {
                awaitUntilData { true }
                underTest.onPlayQueueClick()
                awaitUntilData { it.isQueueShown }

                underTest.onQueueItemClick(queueItem(1, "second.mp4"))

                awaitUntilData { !it.isQueueShown }
                verify(gateway).seekToItem(PlayerIndex(1))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that leaving the screen with the queue open does not resume playback on return`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
                awaitUntilData { it.isPlaying }
                underTest.onPlayQueueClick()
                awaitUntilData { it.isQueueShown }
                playerState.value = VideoControllerState(playWhenReady = false, isReady = true)
                awaitUntilData { !it.playWhenReady }

                underTest.onScreenBackgrounded()
                underTest.onScreenForegrounded()

                verify(gateway, times(1)).pauseWithoutUserIntent()
                verify(gateway, never()).play()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that leaving the screen pauses playback that was resumed under the open queue`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                // The player state stays playing, as after a play from a headset button.
                playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
                awaitUntilData { it.isPlaying }
                underTest.onPlayQueueClick()
                awaitUntilData { it.isQueueShown }

                underTest.onScreenBackgrounded()
                underTest.onScreenForegrounded()

                verify(gateway, times(2)).pauseWithoutUserIntent()
                verify(gateway, never()).play()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the queue does not restart an item that has ended`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isEnded = true)
            awaitUntilData { it.playWhenReady && !it.isLoading }

            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }
            underTest.onQueueDismissed()

            verify(gateway, never()).pauseWithoutUserIntent()
            verify(gateway, never()).play()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that closing the queue resumes playback after the screen came back`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.isPlaying }
            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }
            playerState.value = VideoControllerState(playWhenReady = false, isReady = true)
            awaitUntilData { !it.playWhenReady }
            underTest.onScreenBackgrounded()
            underTest.onScreenForegrounded()

            underTest.onQueueDismissed()

            verify(gateway, times(1)).play()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @ParameterizedTest(name = "tapped row is the playing one: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that onQueueItemClick starts a paused player only for another item`(
        tapsPlayingRow: Boolean,
    ) = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        whenever(isParticipatingInChatCallUseCase()).thenReturn(false)
        initViewModel()

        underTest.uiState.test {
            val items = listOf(queueItem(0, "first.mp4"), queueItem(1, "second.mp4"))
            playerState.value = VideoControllerState(
                playWhenReady = false,
                isReady = true,
                queueItems = items,
                currentQueueIndex = 0,
            )
            awaitUntilData { it.queueItems.size == 2 }
            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }

            val tapped = items[if (tapsPlayingRow) 0 else 1]
            underTest.onQueueItemClick(tapped)

            awaitUntilData { !it.isQueueShown }
            verify(gateway).seekToItem(tapped.playerIndex)
            verify(gateway, if (tapsPlayingRow) never() else times(1)).play()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onQueueItemClick does nothing when the queue closes during the call check`() =
        runTest {
            val callCheck = CompletableDeferred<Boolean>()
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            whenever(isParticipatingInChatCallUseCase()).doSuspendableAnswer { callCheck.await() }
            initViewModel()

            underTest.uiState.test {
                awaitUntilData { true }
                underTest.onPlayQueueClick()
                awaitUntilData { it.isQueueShown }

                underTest.onQueueItemClick(queueItem(1, "second.mp4"))
                underTest.onQueueDismissed()
                callCheck.complete(false)
                advanceUntilIdle()

                verify(gateway, never()).seekToItem(any())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onQueueItemClick does nothing when select mode starts during the call check`() =
        runTest {
            val callCheck = CompletableDeferred<Boolean>()
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            whenever(isParticipatingInChatCallUseCase()).doSuspendableAnswer { callCheck.await() }
            initViewModel()

            underTest.uiState.test {
                awaitUntilData { true }
                underTest.onPlayQueueClick()
                awaitUntilData { it.isQueueShown }

                underTest.onQueueItemClick(queueItem(1, "second.mp4"))
                underTest.onQueueSelectClick()
                callCheck.complete(false)
                advanceUntilIdle()

                verify(gateway, never()).seekToItem(any())
                val state = awaitUntilData { it.isQueueInSelectMode }
                assertThat(state.isQueueShown).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onQueueRemoveClick does nothing when nothing is selected`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }

            underTest.onQueueRemoveClick()
            underTest.onQueueSelectClick()
            awaitUntilData { it.isQueueInSelectMode }
            underTest.onQueueRemoveClick()

            awaitUntilData { !it.isQueueInSelectMode }
            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway, never()).removeItems(any())
    }

    @Test
    fun `test that onShuffleClick turns shuffle on and off`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.canShuffle && !it.isShuffleEnabled }

            underTest.onShuffleClick()
            verify(gateway).setShuffleEnabled(true)

            playerState.value = threeItemQueue().copy(isShuffleEnabled = true)
            awaitUntilData { it.isShuffleEnabled }
            underTest.onShuffleClick()
            verify(gateway).setShuffleEnabled(false)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onShuffleClick reports shuffle turned on and off`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.canShuffle && !it.isShuffleEnabled }
            underTest.onShuffleClick()
            assertThat(trackedEvents).containsExactly(VideoPlayerShuffleEnabledEvent)

            playerState.value = threeItemQueue().copy(isShuffleEnabled = true)
            awaitUntilData { it.isShuffleEnabled }
            underTest.onShuffleClick()
            assertThat(trackedEvents)
                .containsExactly(VideoPlayerShuffleEnabledEvent, VideoPlayerShuffleDisabledEvent)
                .inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onFullScreenClick switches between full screen and the whole picture`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                assertThat(awaitUntilData { true }.isFullScreen).isFalse()
                underTest.onFullScreenClick()
                assertThat(awaitUntilData { it.isFullScreen }).isNotNull()
                underTest.onFullScreenClick()
                assertThat(awaitUntilData { !it.isFullScreen }).isNotNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onFullScreenClick shows the zoom chip for the delay`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            assertThat(awaitUntilData { true }.isZoomChipShown).isFalse()
            underTest.onFullScreenClick()
            assertThat(awaitUntilData { it.isZoomChipShown }).isNotNull()
            advanceTimeBy(ZOOM_CHIP_HIDE_DELAY_MS - 1)
            expectNoEvents()
            advanceTimeBy(2)
            assertThat(awaitUntilData { !it.isZoomChipShown }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onFullScreenClick gives the zoom chip the full delay again on a second tap`() =
        runTest {
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()

            underTest.uiState.test {
                awaitUntilData { true }
                underTest.onFullScreenClick()
                awaitUntilData { it.isZoomChipShown && it.isFullScreen }
                advanceTimeBy(ZOOM_CHIP_HIDE_DELAY_MS / 2)
                underTest.onFullScreenClick()
                awaitUntilData { !it.isFullScreen }
                advanceTimeBy(ZOOM_CHIP_HIDE_DELAY_MS - 1)
                expectNoEvents()
                advanceTimeBy(2)
                assertThat(awaitUntilData { !it.isZoomChipShown }).isNotNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that onFullScreenClick gives the controls the full delay again`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.areControlsVisible }

            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            underTest.onFullScreenClick()
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            assertThat((underTest.uiState.value as VideoPlayerUiState.Data).areControlsVisible)
                .isTrue()

            advanceTimeBy(1_000)
            assertThat(awaitUntilData { !it.areControlsVisible }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onFullScreenClick does nothing when the launch source is unusable`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(null)
        initViewModel()

        underTest.uiState.test {
            while (awaitItem() !is VideoPlayerUiState.InvalidLaunchSource) Unit
            underTest.onFullScreenClick()
            expectNoEvents()
        }

        assertThat(trackedEvents).isEmpty()
    }

    @Test
    fun `test that onRotateClick locks portrait to landscape and reports it`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { true }
            underTest.onRotateClick(isLandscape = false)
            assertThat(awaitUntilData { it.requestedOrientation != null }.requestedOrientation)
                .isEqualTo(VideoPlayerOrientation.Landscape)
            cancelAndIgnoreRemainingEvents()
        }

        assertThat(trackedEvents).containsExactly(VideoPlayerRotateToLandscapePressedEvent)
    }

    @Test
    fun `test that onRotateClick locks landscape to portrait and reports it`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { true }
            underTest.onRotateClick(isLandscape = true)
            assertThat(awaitUntilData { it.requestedOrientation != null }.requestedOrientation)
                .isEqualTo(VideoPlayerOrientation.Portrait)
            cancelAndIgnoreRemainingEvents()
        }

        assertThat(trackedEvents).containsExactly(VideoPlayerRotateToPortraitPressedEvent)
    }

    @Test
    fun `test that onRotateClick gives the controls the full delay again`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(playWhenReady = true, isReady = true)
            awaitUntilData { it.areControlsVisible }

            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            underTest.onRotateClick(isLandscape = false)
            advanceTimeBy(CONTROLS_AUTO_HIDE_DELAY_MS - 500)
            assertThat((underTest.uiState.value as VideoPlayerUiState.Data).areControlsVisible)
                .isTrue()

            advanceTimeBy(1_000)
            assertThat(awaitUntilData { !it.areControlsVisible }).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that onRotateClick does nothing when the launch source is unusable`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(null)
        initViewModel()

        underTest.uiState.test {
            while (awaitItem() !is VideoPlayerUiState.InvalidLaunchSource) Unit
            underTest.onRotateClick(isLandscape = false)
            expectNoEvents()
        }

        assertThat(trackedEvents).isEmpty()
    }

    @Test
    fun `test that onFullScreenClick reports full screen and then the whole picture`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            awaitUntilData { true }
            underTest.onFullScreenClick()
            underTest.onFullScreenClick()
            cancelAndIgnoreRemainingEvents()
        }

        assertThat(trackedEvents)
            .containsExactly(VideoPlayerFullScreenPressedEvent, VideoPlayerOriginalPressedEvent)
            .inOrder()
    }

    @Test
    fun `test that init reports the player opened with shuffle on when the setting is on`() =
        runTest {
            whenever(monitorVideoShuffleEnabledUseCase()).thenReturn(flowOf(true))
            whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
            initViewModel()
            advanceUntilIdle()

            assertThat(trackedEvents).containsExactly(VideoPlayerOpenedWithShuffleOnEvent)
        }

    @Test
    fun `test that init reports nothing when the shuffle setting is off`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()
        advanceUntilIdle()

        assertThat(trackedEvents).isEmpty()
    }

    @Test
    fun `test that init reports nothing when the shuffle setting cannot be read`() = runTest {
        whenever(monitorVideoShuffleEnabledUseCase()).thenReturn(flow { throw RuntimeException() })
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()
        advanceUntilIdle()

        assertThat(trackedEvents).isEmpty()
    }

    @Test
    fun `test that onShuffleClick does nothing when the queue is too short`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(
                queueItems = listOf(queueItem(0, "first.mp4"), queueItem(1, "second.mp4")),
            )
            assertThat(awaitUntilData { it.queueItems.size == 2 }.canShuffle).isFalse()

            underTest.onShuffleClick()

            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway, never()).setShuffleEnabled(any())
        assertThat(trackedEvents).isEmpty()
    }

    @Test
    fun `test that onQueueItemMove moves a row that is after the playing one`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(
                queueItems = listOf(
                    queueItem(0, "first.mp4"),
                    queueItem(3, "second.mp4"),
                    queueItem(5, "third.mp4"),
                ),
                currentQueueIndex = 0,
            )
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }

            underTest.onQueueItemMove(from = 1, to = 2)

            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway).moveItem(PlayerIndex(3), PlayerIndex(5))
    }

    @Test
    fun `test that onQueueItemMove does nothing when the queue is shuffled`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = VideoControllerState(
                queueItems = listOf(
                    queueItem(0, "first.mp4"),
                    queueItem(2, "second.mp4"),
                    queueItem(1, "third.mp4"),
                ),
                currentQueueIndex = 0,
            )
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }

            underTest.onQueueItemMove(from = 1, to = 2)

            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway, never()).moveItem(PlayerIndex(anyInt()), PlayerIndex(anyInt()))
    }

    @ParameterizedTest(name = "from {0} to {1}")
    @CsvSource("1, 2", "2, 1", "0, 2", "2, 0", "2, 3", "-1, 2")
    fun `test that onQueueItemMove does nothing when a row is not after the playing one`(
        from: Int,
        to: Int,
    ) = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue(playing = 1)
            awaitUntilData { it.queueItems.size == 3 }
            underTest.onPlayQueueClick()
            awaitUntilData { it.isQueueShown }

            underTest.onQueueItemMove(from, to)

            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway, never()).moveItem(PlayerIndex(anyInt()), PlayerIndex(anyInt()))
    }

    @Test
    fun `test that onQueueItemMove does nothing when the queue is closed`() = runTest {
        whenever(launchSourceHolder.peek(LAUNCH_ID)).thenReturn(launchSource())
        initViewModel()

        underTest.uiState.test {
            playerState.value = threeItemQueue()
            awaitUntilData { it.queueItems.size == 3 }

            underTest.onQueueItemMove(from = 1, to = 2)

            cancelAndIgnoreRemainingEvents()
        }
        verify(gateway, never()).moveItem(PlayerIndex(anyInt()), PlayerIndex(anyInt()))
    }

    private fun queueItem(index: Int, name: String) = VideoQueueItem(
        name = name,
        handle = (index + 1).toLong(),
        durationMs = null,
        playerIndex = PlayerIndex(index),
    )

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
        val ZOOM_CHIP_HIDE_DELAY_MS = VideoPlayerViewModel.ZOOM_CHIP_HIDE_DELAY.inWholeMilliseconds
    }
}
