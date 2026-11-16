package mega.privacy.android.feature.mediaplayer.presentation

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.media3.common.Player
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.analytics.tracker.AnalyticsTracker
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.entity.mediaplayer.RepeatToggleMode
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.entity.node.thumbnail.PreviewRequest
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.call.IsParticipatingInChatCallUseCase
import mega.privacy.android.domain.usecase.call.MonitorParticipatingInChatCallUseCase
import mega.privacy.android.domain.usecase.environment.GetCurrentTimeInMillisUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.mediaplayer.SaveMediaPlaybackSpeedUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.DeleteAudioPlaybackInfoUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.SetAudioRepeatModeUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.SetAudioShuffleEnabledUseCase
import mega.privacy.android.domain.usecase.node.GetNodeByHandleUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishOrDeletedUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.feature.mediaplayer.data.AudioPlaybackRetryState
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerCurrentLaunch
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerError
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerErrorEventQueue
import mega.privacy.android.feature.mediaplayer.data.AudioResumeEvent
import mega.privacy.android.feature.mediaplayer.data.AudioResumeEventQueue
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioMediaControllerGateway
import mega.privacy.android.feature.mediaplayer.data.mapper.RepeatToggleModeByExoPlayerMapper
import mega.privacy.android.feature.mediaplayer.data.model.AudioControllerState
import mega.privacy.android.feature.mediaplayer.data.model.AudioQueueItem
import mega.privacy.android.feature.mediaplayer.data.model.EmbeddedArtwork
import mega.privacy.android.feature.mediaplayer.presentation.mapper.ArtworkGlowColorMapper
import mega.privacy.android.feature.mediaplayer.presentation.model.AudioPlayerUiState
import mega.privacy.android.feature.mediaplayer.presentation.model.DoubleTapSeekFeedback
import mega.privacy.android.feature.mediaplayer.presentation.model.PlaybackSpeedSource
import mega.privacy.android.feature.mediaplayer.presentation.model.SleepTimerOption
import mega.privacy.android.feature.mediaplayer.presentation.model.SleepTimerState
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.AUDIO_BROWSE_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.FILE_BROWSER_ADAPTER
import mega.privacy.mobile.analytics.event.AudioPlayerBack15SecondsEvent
import mega.privacy.mobile.analytics.event.AudioPlayerDoubleTapSeekBackwardEvent
import mega.privacy.mobile.analytics.event.AudioPlayerDoubleTapSeekForwardEvent
import mega.privacy.mobile.analytics.event.AudioPlayerForward15SecondsEvent
import mega.privacy.mobile.analytics.event.AudioPlayerMusicModeEnabledEvent
import mega.privacy.mobile.analytics.event.AudioPlayerNextButtonPressedEvent
import mega.privacy.mobile.analytics.event.AudioPlayerPodcastModeEnabledEvent
import mega.privacy.mobile.analytics.event.AudioPlayerPreviousButtonPressedEvent
import mega.privacy.mobile.analytics.event.AudioPlayerQueueButtonPressedEvent
import mega.privacy.mobile.analytics.event.AudioPlayerRestartFromBeginningEvent
import mega.privacy.mobile.analytics.event.AudioPlayerSleepTimer30MinutesEvent
import mega.privacy.mobile.analytics.event.AudioPlayerSleepTimerEndOfTrackEvent
import mega.privacy.mobile.analytics.event.AudioPlayerSleepTimerTurnOffEvent
import mega.privacy.mobile.analytics.event.AudioPlayerSpeedChangeBySliderEvent
import mega.privacy.mobile.analytics.event.AudioPlayerSpeedChangeTo_1_25XEvent
import mega.privacy.mobile.analytics.event.AudioPlayerSwipeToNextEvent
import mega.privacy.mobile.analytics.event.AudioPlayerSwipeToPreviousEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AudioPlayerViewModelTest {

    private lateinit var underTest: AudioPlayerViewModel

    // Recreated in setUp() so the replay cache from a previous test never leaks into the next
    // ViewModel instance and causes handleSideEffects to fire with stale state.
    private lateinit var gatewayPlayerState: MutableSharedFlow<AudioControllerState>
    private lateinit var nodeUpdates: MutableSharedFlow<NodeUpdate>
    private lateinit var inCallUpdates: MutableSharedFlow<Boolean>
    private val gateway = mock<AudioMediaControllerGateway>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val saveMediaPlaybackSpeedUseCase = mock<SaveMediaPlaybackSpeedUseCase>()
    private val artworkGlowColorMapper = mock<ArtworkGlowColorMapper>()
    private val getNodeByHandleUseCase = mock<GetNodeByHandleUseCase>()
    private val monitorNodeUpdatesUseCase = mock<MonitorNodeUpdatesUseCase>()
    private val isNodeInRubbishOrDeletedUseCase = mock<IsNodeInRubbishOrDeletedUseCase>()
    private val isParticipatingInChatCallUseCase = mock<IsParticipatingInChatCallUseCase>()
    private val monitorParticipatingInChatCallUseCase =
        mock<MonitorParticipatingInChatCallUseCase>()
    private val setAudioShuffleEnabledUseCase = mock<SetAudioShuffleEnabledUseCase>()
    private val setAudioRepeatModeUseCase = mock<SetAudioRepeatModeUseCase>()
    private val deleteAudioPlaybackInfoUseCase = mock<DeleteAudioPlaybackInfoUseCase>()
    private val getCurrentTimeInMillisUseCase = mock<GetCurrentTimeInMillisUseCase>()

    // The ViewModel's wall clock follows the scheduler's virtual time (so armed timers always run
    // down and runTest can finish) plus this offset, which sleep-timer tests bump to simulate a
    // tick that wakes up late.
    private var fakeClockOffsetMillis = 0L

    // Real instance: a stateless mapper, so the tests exercise the real repeat-mode cycle.
    private val repeatToggleModeByExoPlayerMapper = RepeatToggleModeByExoPlayerMapper()

    // Real instance: a plain in-memory holder, recreated per test so a pending event never
    // leaks into the next ViewModel.
    private lateinit var audioResumeEventQueue: AudioResumeEventQueue

    // Real instance for the same reason as audioResumeEventQueue.
    private lateinit var audioPlayerErrorEventQueue: AudioPlayerErrorEventQueue
    private lateinit var audioPlaybackRetryState: AudioPlaybackRetryState
    private lateinit var audioPlayerCurrentLaunch: AudioPlayerCurrentLaunch

    // Real instance: a stateless formatter, so the tests assert the string the user actually sees.
    private val durationInSecondsTextMapper = DurationInSecondsTextMapper()

    private lateinit var analyticsTracker: AnalyticsTracker

    @BeforeEach
    fun setUp() {
        // Analytics must be initialised before any test that triggers handleSideEffects, because
        // Analytics.tracker throws IllegalStateException when uninitialised and that propagates
        // out of the collect lambda, killing the observePlayerState coroutine.
        analyticsTracker = mock()
        Analytics.initialise(analyticsTracker)
        // replay = 1: when gatewayPlayerState.emit() is called inside uiState.test{} the
        // observePlayerState coroutine may not have subscribed yet (lazy scheduler). The replay
        // cache ensures the value is delivered once the coroutine does subscribe.
        gatewayPlayerState = MutableSharedFlow(replay = 1)
        whenever(gateway.playerState).thenReturn(gatewayPlayerState)
        nodeUpdates = MutableSharedFlow()
        whenever(monitorNodeUpdatesUseCase()).thenReturn(nodeUpdates)
        inCallUpdates = MutableSharedFlow(replay = 1)
        whenever(monitorParticipatingInChatCallUseCase()).thenReturn(inCallUpdates)
        audioResumeEventQueue = AudioResumeEventQueue()
        audioPlayerErrorEventQueue = AudioPlayerErrorEventQueue()
        audioPlaybackRetryState = AudioPlaybackRetryState()
        audioPlayerCurrentLaunch = AudioPlayerCurrentLaunch()
        fakeClockOffsetMillis = 0L
        whenever(getCurrentTimeInMillisUseCase()).thenAnswer {
            mainDispatcherExtension.testDispatcher.scheduler.currentTime + fakeClockOffsetMillis
        }
        createUnderTest()
    }

    /**
     * The phase two flag is read in the ViewModel's init, so a test that needs a particular flag
     * value stubs it and then rebuilds the ViewModel through this.
     */
    private fun createUnderTest() {
        underTest = AudioPlayerViewModel(
            gateway = gateway,
            getNodeByHandleUseCase = getNodeByHandleUseCase,
            monitorNodeUpdatesUseCase = monitorNodeUpdatesUseCase,
            isNodeInRubbishOrDeletedUseCase = isNodeInRubbishOrDeletedUseCase,
            isParticipatingInChatCallUseCase = isParticipatingInChatCallUseCase,
            monitorParticipatingInChatCallUseCase = monitorParticipatingInChatCallUseCase,
            setAudioShuffleEnabledUseCase = setAudioShuffleEnabledUseCase,
            setAudioRepeatModeUseCase = setAudioRepeatModeUseCase,
            deleteAudioPlaybackInfoUseCase = deleteAudioPlaybackInfoUseCase,
            repeatToggleModeByExoPlayerMapper = repeatToggleModeByExoPlayerMapper,
            audioResumeEventQueue = audioResumeEventQueue,
            audioPlayerErrorEventQueue = audioPlayerErrorEventQueue,
            audioPlaybackRetryState = audioPlaybackRetryState,
            audioPlayerCurrentLaunch = audioPlayerCurrentLaunch,
            durationInSecondsTextMapper = durationInSecondsTextMapper,
            getCurrentTimeInMillisUseCase = getCurrentTimeInMillisUseCase,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            saveMediaPlaybackSpeedUseCase = saveMediaPlaybackSpeedUseCase,
            artworkGlowColorMapper = artworkGlowColorMapper,
            defaultDispatcher = UnconfinedTestDispatcher(),
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
        // The screen claims errors only while it is showing, which is the default here.
        underTest.startClaimingPlaybackErrors()
    }

    private fun launchIntent(adapterType: Int): Intent = mock<Intent>().apply {
        whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(true)
        whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(adapterType)
    }

    /**
     * Advances virtual time by [elapsed] and lets the scheduler run the tick due at that moment
     * (advanceTimeBy is exclusive of its end time, hence the extra millisecond).
     */
    private fun TestScope.advanceClock(elapsed: Duration) {
        advanceTimeBy(elapsed + 1.milliseconds)
    }

    @AfterEach
    fun tearDown() {
        Analytics.initialise(null as AnalyticsTracker?)
        reset(
            gateway,
            getFeatureFlagValueUseCase,
            artworkGlowColorMapper,
            getNodeByHandleUseCase,
            monitorNodeUpdatesUseCase,
            isNodeInRubbishOrDeletedUseCase,
            isParticipatingInChatCallUseCase,
            monitorParticipatingInChatCallUseCase,
            setAudioShuffleEnabledUseCase,
            setAudioRepeatModeUseCase,
            deleteAudioPlaybackInfoUseCase,
            getCurrentTimeInMillisUseCase,
            saveMediaPlaybackSpeedUseCase,
        )
    }

    @Test
    fun `test that uiState emits Loading before MediaController connects`() = runTest {
        assertThat(underTest.uiState.value).isEqualTo(AudioPlayerUiState.Loading)
    }

    @Test
    fun `test that uiState emits Data when gateway emits controller state`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading

            gatewayPlayerState.emit(audioControllerState(isPlaying = true, durationMs = 60_000L))

            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.isPlaying).isTrue()
            assertThat(state.duration).isEqualTo(60_000L)
        }
    }

    @Test
    fun `test that uiState Data carries hasNext from the controller state`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading

            gatewayPlayerState.emit(audioControllerState(hasNext = true))
            assertThat((awaitItem() as AudioPlayerUiState.Data).hasNext).isTrue()

            gatewayPlayerState.emit(audioControllerState(hasNext = false))
            assertThat((awaitItem() as AudioPlayerUiState.Data).hasNext).isFalse()
        }
    }

    @Test
    fun `test that togglePlayPause calls pause when current state is playing`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(isPlaying = true))
            awaitItem() // Data
            underTest.togglePlayPause()
            verify(gateway).pause()
        }
    }

    @Test
    fun `test that togglePlayPause calls play when current state is not playing`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(isPlaying = false))
            awaitItem() // Data
            underTest.togglePlayPause()
            verify(gateway).play()
        }
    }

    @Test
    fun `test that togglePlayPause does nothing before first controller state is received`() =
        runTest {
            underTest.togglePlayPause()
            verify(gateway, never()).play()
            verify(gateway, never()).pause()
        }

    @Test
    fun `test that seekTo forwards position to gateway`() = runTest {
        underTest.seekTo(12_345L)
        verify(gateway).seekTo(12_345L)
    }

    @Test
    fun `test that onNextClicked calls skipToNext on gateway`() = runTest {
        underTest.onNextClicked()
        verify(gateway).skipToNext()
        verify(analyticsTracker).trackEvent(AudioPlayerNextButtonPressedEvent)
    }

    @Test
    fun `test that onSwipedToNext calls skipToNext on gateway`() = runTest {
        underTest.onSwipedToNext()
        verify(gateway).skipToNext()
        verify(analyticsTracker).trackEvent(AudioPlayerSwipeToNextEvent)
    }

    @Test
    fun `test that onPreviousClicked calls skipToPrevious on gateway`() = runTest {
        underTest.onPreviousClicked()
        verify(gateway).skipToPrevious()
        verify(analyticsTracker).trackEvent(AudioPlayerPreviousButtonPressedEvent)
    }

    @Test
    fun `test that isLoading is true while a failed track is retrying`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(isBuffering = false))
            assertThat((awaitItem() as AudioPlayerUiState.Data).isLoading).isFalse()

            // Between attempts the player is idle, not buffering. The indicator has to survive
            // that window, because nothing in the controller state distinguishes it from a
            // player that has stopped.
            audioPlaybackRetryState.setRetrying(true)

            assertThat((awaitItem() as AudioPlayerUiState.Data).isLoading).isTrue()
        }
    }

    @Test
    fun `test that isLoading returns to false when the retry ends`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(isBuffering = false))
            awaitItem()
            audioPlaybackRetryState.setRetrying(true)
            assertThat((awaitItem() as AudioPlayerUiState.Data).isLoading).isTrue()

            audioPlaybackRetryState.setRetrying(false)

            assertThat((awaitItem() as AudioPlayerUiState.Data).isLoading).isFalse()
        }
    }

    @Test
    fun `test that nextArtwork comes from the queue item after the current one`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(queueItems = threeTrackQueue(), currentQueueIndex = 0)
            )
            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.nextArtwork?.thumbnailData)
                .isEqualTo(ThumbnailRequest.fromHandle(2L))
            assertThat(state.previousArtwork).isNull()
        }
    }

    @Test
    fun `test that nextArtwork is null at the end of a queue that does not repeat`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(queueItems = threeTrackQueue(), currentQueueIndex = 2)
            )
            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.nextArtwork).isNull()
            assertThat(state.previousArtwork?.thumbnailData)
                .isEqualTo(ThumbnailRequest.fromHandle(2L))
        }
    }

    @Test
    fun `test that nextArtwork wraps to the first item when repeat all is on`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(
                    queueItems = threeTrackQueue(),
                    currentQueueIndex = 2,
                    repeatMode = Player.REPEAT_MODE_ALL,
                )
            )
            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.nextArtwork?.thumbnailData)
                .isEqualTo(ThumbnailRequest.fromHandle(1L))
        }
    }

    @Test
    fun `test that previousArtwork wraps to the last item when repeat all is on`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(
                    queueItems = threeTrackQueue(),
                    currentQueueIndex = 0,
                    repeatMode = Player.REPEAT_MODE_ALL,
                )
            )
            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.previousArtwork?.thumbnailData)
                .isEqualTo(ThumbnailRequest.fromHandle(3L))
        }
    }

    @Test
    fun `test that previousArtwork is null at the head of a queue that does not repeat`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(
                    queueItems = threeTrackQueue(),
                    currentQueueIndex = 0,
                    repeatMode = Player.REPEAT_MODE_OFF,
                )
            )
            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.previousArtwork).isNull()
        }
    }

    @Test
    fun `test that neighbour artwork does not wrap when repeat one is on`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(
                    queueItems = threeTrackQueue(),
                    currentQueueIndex = 2,
                    repeatMode = Player.REPEAT_MODE_ONE,
                )
            )
            val state = awaitItem() as AudioPlayerUiState.Data
            // Only REPEAT_MODE_ALL joins the ends of the queue, because that is the only mode a
            // skip wraps in. Repeat one replays the current track and goes nowhere.
            assertThat(state.nextArtwork).isNull()
        }
    }

    @Test
    fun `test that neighbour artwork is null when the queue has one item`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(
                    queueItems = threeTrackQueue().take(1),
                    currentQueueIndex = 0,
                    repeatMode = Player.REPEAT_MODE_ALL,
                )
            )
            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.nextArtwork).isNull()
            assertThat(state.previousArtwork).isNull()
        }
    }

    @Test
    fun `test that neighbour artwork is the node thumbnail`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        queueItems = listOf(
                            AudioQueueItem(mediaId = "a", title = "A", artist = null),
                            AudioQueueItem(mediaId = "b", title = "B", artist = null, handle = 7L),
                        ),
                        currentQueueIndex = 0,
                        currentMediaItemId = "a",
                        embeddedArtwork = EmbeddedArtwork(mediaId = "a", bytes = byteArrayOf(1)),
                    )
                )
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.nextArtwork?.artworkUri).isNull()
                assertThat(state.nextArtwork?.thumbnailData)
                    .isEqualTo(ThumbnailRequest.fromHandle(7L))
                assertThat(state.nextArtwork?.previewData).isEqualTo(PreviewRequest(NodeId(7L)))
                // The tag cover belongs to the playing track alone; a neighbour must not show it.
                assertThat(state.nextArtwork?.embeddedArtwork).isNull()
            }
        }

    @Test
    fun `test that neighbour artwork is still given when the track has neither artwork nor a handle`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        queueItems = listOf(
                            AudioQueueItem(mediaId = "a", title = "A", artist = null),
                            AudioQueueItem(mediaId = "b", title = "B", artist = null),
                        ),
                        currentQueueIndex = 0,
                    )
                )
                val state = awaitItem() as AudioPlayerUiState.Data
                // The strip draws it as the placeholder; dropping it would stop the swipe from
                // reaching a track that has no image, such as a chat attachment.
                assertThat(state.nextArtwork).isNotNull()
                assertThat(state.nextArtwork?.artworkUri).isNull()
                assertThat(state.nextArtwork?.thumbnailData).isNull()
                assertThat(state.nextArtwork?.previewData).isNull()
            }
        }

    @Test
    fun `test that the tag cover is given to the card when it belongs to the playing track`() =
        runTest {
            val cover = EmbeddedArtwork(mediaId = "b", bytes = byteArrayOf(1, 2))
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        queueItems = threeTrackQueue(),
                        currentQueueIndex = 1,
                        currentMediaItemId = "b",
                        currentMediaItemHandle = 2L,
                        embeddedArtwork = cover,
                    )
                )
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.artwork?.embeddedArtwork).isSameInstanceAs(cover)
            }
        }

    /**
     * The metadata callback stamps the cover with the controller's current id without moving
     * currentMediaItemId, so the two can describe different tracks for a moment.
     */
    @Test
    fun `test that a tag cover of another track is not given to the card`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        queueItems = threeTrackQueue(),
                        currentQueueIndex = 1,
                        currentMediaItemId = "b",
                        currentMediaItemHandle = 2L,
                        embeddedArtwork = EmbeddedArtwork(
                            mediaId = "c",
                            bytes = byteArrayOf(1, 2),
                        ),
                    )
                )
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.artwork?.embeddedArtwork).isNull()
            }
        }

    @Test
    fun `test that artwork of the playing track comes from the combined metadata and its handle`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        queueItems = threeTrackQueue(),
                        currentQueueIndex = 1,
                        artworkUri = "uri-from-tags",
                        currentMediaItemHandle = 2L,
                    )
                )
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.artwork?.artworkUri).isEqualTo("uri-from-tags")
                assertThat(state.artwork?.thumbnailData)
                    .isEqualTo(ThumbnailRequest.fromHandle(2L))
                assertThat(state.artwork?.previewData).isEqualTo(PreviewRequest(NodeId(2L)))
            }
        }

    @Test
    fun `test that onSwipedToPrevious calls skipToPreviousMediaItem on gateway`() = runTest {
        underTest.onSwipedToPrevious()
        verify(gateway).skipToPreviousMediaItem()
        verify(analyticsTracker).trackEvent(AudioPlayerSwipeToPreviousEvent)
    }

    @Test
    fun `test that seekForward15 calls seekTo with current position plus 15 seconds`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.seekForward15()
            verify(gateway).seekTo(45_000L)
        }
    }

    @Test
    fun `test that seekBackward15 calls seekTo with current position minus 15 seconds`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.seekBackward15()
            verify(gateway).seekTo(15_000L)
        }
    }

    @Test
    fun `test that seekBackward15 clamps to zero when current position is less than 15 seconds`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(currentPositionMs = 5_000L))
                awaitItem() // Data
                underTest.seekBackward15()
                verify(gateway).seekTo(0L)
            }
        }

    @Test
    fun `test that the seek buttons do not chain`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.seekForward15()
            underTest.seekForward15()

            verify(gateway, times(2)).seekTo(45_000L)
        }
    }

    @Test
    fun `test that doubleTapSeekForward moves 10 seconds`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()

            verify(gateway).seekTo(40_000L)
            verify(analyticsTracker).trackEvent(AudioPlayerDoubleTapSeekForwardEvent)
        }
    }

    @Test
    fun `test that a second double tap continues from the position the first one asked for`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
                awaitItem() // Data
                underTest.doubleTapSeekForward()
                // The reported position is deliberately left where it was: the player reports
                // where the first tap landed only later, and the second tap must not measure
                // from it.
                underTest.doubleTapSeekForward()

                verify(gateway).seekTo(50_000L)
            }
        }

    @Test
    fun `test that doubleTapSeekBackward clamps to zero`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 5_000L))
            awaitItem() // Data
            underTest.doubleTapSeekBackward()

            verify(gateway).seekTo(0L)
            verify(analyticsTracker).trackEvent(AudioPlayerDoubleTapSeekBackwardEvent)
        }
    }

    @Test
    fun `test that doubleTapSeekForward clamps to the duration`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(currentPositionMs = 115_000L, durationMs = 120_000L)
            )
            awaitItem() // Data
            underTest.doubleTapSeekForward()

            verify(gateway).seekTo(120_000L)
        }
    }

    @Test
    fun `test that a double tap measures from the reported position once the chain window passes`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
                awaitItem() // Data
                underTest.doubleTapSeekForward()
                advanceClock(1.seconds)
                underTest.doubleTapSeekForward()

                verify(gateway, times(2)).seekTo(40_000L)
            }
        }

    @Test
    fun `test that a double tap forward and back leaves the position where it started`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            underTest.doubleTapSeekBackward()

            verify(gateway).seekTo(30_000L)
        }
    }

    @Test
    fun `test that seekTo ends the chain so the next double tap measures from the new position`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
                awaitItem() // Data
                underTest.doubleTapSeekForward()
                underTest.seekTo(120_000L)
                gatewayPlayerState.emit(audioControllerState(currentPositionMs = 120_000L))
                awaitItem() // Data
                underTest.doubleTapSeekForward()

                verify(gateway).seekTo(130_000L)
            }
        }

    @Test
    fun `test that onNextClicked ends the chain`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            underTest.onNextClicked()
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 0L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()

            verify(gateway).seekTo(10_000L)
        }
    }

    @Test
    fun `test that seekForward15 ends the chain`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            underTest.seekForward15()
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 45_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()

            verify(gateway).seekTo(55_000L)
        }
    }

    @Test
    fun `test that a double tap drops the seek the previous one has not issued yet`() = runTest {
        val callCheckGate = CompletableDeferred<Unit>()
        whenever(isParticipatingInChatCallUseCase()).doSuspendableAnswer {
            callCheckGate.await()
            false
        }

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            underTest.doubleTapSeekForward()
            callCheckGate.complete(Unit)
            advanceUntilIdle()

            verify(gateway).seekTo(50_000L)
            verify(gateway, never()).seekTo(40_000L)
        }
    }

    @Test
    fun `test that onNextClicked drops the seek a double tap has not issued yet`() = runTest {
        val callCheckGate = CompletableDeferred<Unit>()
        whenever(isParticipatingInChatCallUseCase()).doSuspendableAnswer {
            callCheckGate.await()
            false
        }

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            underTest.onNextClicked()
            callCheckGate.complete(Unit)
            advanceUntilIdle()

            verify(gateway, never()).seekTo(40_000L)
            verify(gateway).skipToNext()
        }
    }

    @Test
    fun `test that restartFromBeginning ends the chain`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(
                    currentMediaItemHandle = 123456L,
                    currentPositionMs = 30_000L,
                )
            )
            awaitItem() // Data
            audioResumeEventQueue.emit(
                AudioResumeEvent(mediaHandle = 123456L, resumePositionMs = 60_000L)
            )
            underTest.doubleTapSeekForward()
            underTest.restartFromBeginning()
            gatewayPlayerState.emit(
                audioControllerState(
                    currentMediaItemHandle = 123456L,
                    currentPositionMs = 0L,
                )
            )
            awaitItem() // Data
            underTest.doubleTapSeekForward()

            verify(gateway).seekTo(10_000L)
        }
    }

    @Test
    fun `test that the chain window is measured from the last tap`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            advanceClock(700.milliseconds)
            underTest.doubleTapSeekForward()
            advanceClock(700.milliseconds)
            underTest.doubleTapSeekForward()

            verify(gateway).seekTo(60_000L)
        }
    }

    @Test
    fun `test that a double tap refused by an ongoing call does not chain`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            whenever(isParticipatingInChatCallUseCase()).thenReturn(false)
            underTest.doubleTapSeekForward()

            verify(gateway).seekTo(40_000L)
        }
    }

    @Test
    fun `test that onPreviousClicked drops the seek a double tap has not issued yet`() = runTest {
        val callCheckGate = CompletableDeferred<Unit>()
        whenever(isParticipatingInChatCallUseCase()).doSuspendableAnswer {
            callCheckGate.await()
            false
        }

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            underTest.onPreviousClicked()
            callCheckGate.complete(Unit)
            advanceUntilIdle()

            verify(gateway, never()).seekTo(40_000L)
            verify(gateway).skipToPrevious()
        }
    }

    @Test
    fun `test that onSwipedToPrevious drops the seek a double tap has not issued yet`() =
        runTest {
            val callCheckGate = CompletableDeferred<Unit>()
            whenever(isParticipatingInChatCallUseCase()).doSuspendableAnswer {
                callCheckGate.await()
                false
            }

            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
                awaitItem() // Data
                underTest.doubleTapSeekForward()
                underTest.onSwipedToPrevious()
                callCheckGate.complete(Unit)
                advanceUntilIdle()

                verify(gateway, never()).seekTo(40_000L)
                verify(gateway).skipToPreviousMediaItem()
            }
        }

    @Test
    fun `test that a track change ends the chain`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            gatewayPlayerState.emit(
                audioControllerState(currentPositionMs = 0L, currentMediaItemId = "next")
            )
            awaitItem() // Data for the new track
            underTest.doubleTapSeekForward()

            verify(gateway).seekTo(10_000L)
        }
    }

    @Test
    fun `test that the overlay adds up while the taps keep going the same way`() = runTest {
        underTest.doubleTapSeekFeedback.test {
            assertThat(awaitItem()).isNull()
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            underTest.doubleTapSeekForward()
            assertThat(awaitItem()).isEqualTo(DoubleTapSeekFeedback(forward = true, seconds = 10))
            underTest.doubleTapSeekForward()
            assertThat(awaitItem()).isEqualTo(DoubleTapSeekFeedback(forward = true, seconds = 20))
        }
    }

    @Test
    fun `test that the overlay starts again when the taps turn back`() = runTest {
        underTest.doubleTapSeekFeedback.test {
            assertThat(awaitItem()).isNull()
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            underTest.doubleTapSeekForward()
            assertThat(awaitItem()).isEqualTo(DoubleTapSeekFeedback(forward = true, seconds = 10))
            underTest.doubleTapSeekBackward()
            assertThat(awaitItem()).isEqualTo(DoubleTapSeekFeedback(forward = false, seconds = 10))
        }
    }

    @Test
    fun `test that the overlay reports nothing when the position cannot move`() = runTest {
        underTest.doubleTapSeekFeedback.test {
            assertThat(awaitItem()).isNull()
            gatewayPlayerState.emit(
                audioControllerState(currentPositionMs = 120_000L, durationMs = 120_000L)
            )
            underTest.doubleTapSeekForward()

            expectNoEvents()
        }
    }

    @Test
    fun `test that a seek reported after the window has passed leaves the overlay off`() =
        runTest {
            whenever(isParticipatingInChatCallUseCase()).doSuspendableAnswer {
                delay(2.seconds)
                false
            }
            underTest.doubleTapSeekFeedback.test {
                assertThat(awaitItem()).isNull()
                gatewayPlayerState.emit(
                    audioControllerState(currentPositionMs = 30_000L, durationMs = 300_000L)
                )
                underTest.doubleTapSeekForward()
                advanceClock(3.seconds)

                // Nothing is left to clear the run once its window has gone, so the seek must
                // not report one as it lands.
                expectNoEvents()
            }
        }

    @Test
    fun `test that the overlay clears once the chain window passes`() = runTest {
        underTest.doubleTapSeekFeedback.test {
            assertThat(awaitItem()).isNull()
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            underTest.doubleTapSeekForward()
            assertThat(awaitItem()).isEqualTo(DoubleTapSeekFeedback(forward = true, seconds = 10))
            advanceClock(1.seconds)
            assertThat(awaitItem()).isNull()
        }
    }

    @Test
    fun `test that a double tap refused by an ongoing call reports no overlay`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)
        underTest.doubleTapSeekFeedback.test {
            assertThat(awaitItem()).isNull()
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            underTest.doubleTapSeekForward()

            expectNoEvents()
        }
    }

    @Test
    fun `test that no seek event is reported for a double tap`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data
            underTest.doubleTapSeekForward()
            underTest.doubleTapSeekBackward()

            verify(analyticsTracker, never()).trackEvent(AudioPlayerForward15SecondsEvent)
            verify(analyticsTracker, never()).trackEvent(AudioPlayerBack15SecondsEvent)
        }
    }

    @Test
    fun `test that toggleShuffle enables shuffle when current state has shuffle disabled`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(shuffleEnabled = false))
                awaitItem() // Data
                underTest.toggleShuffle()
                verify(gateway).setShuffleEnabled(true)
            }
        }

    @Test
    fun `test that toggleShuffle disables shuffle when current state has shuffle enabled`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(shuffleEnabled = true))
                awaitItem() // Data
                underTest.toggleShuffle()
                verify(gateway).setShuffleEnabled(false)
            }
        }

    @Test
    fun `test that setAudioShuffleEnabledUseCase is called when shuffle mode changes`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(shuffleEnabled = false))
            awaitItem() // Data (initial)

            gatewayPlayerState.emit(audioControllerState(shuffleEnabled = true))
            awaitItem() // Data with new shuffle
        }

        verify(setAudioShuffleEnabledUseCase).invoke(true)
    }

    @Test
    fun `test that setAudioShuffleEnabledUseCase is not called when the session ends`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(shuffleEnabled = true))
            awaitItem() // Data with shuffle on

            // The gateway clears its state when the session ends, so every field reads as its
            // default. That is not the user turning shuffle off.
            gatewayPlayerState.emit(
                AudioControllerState(isIdle = true, isSessionEnded = true)
            )
            expectNoEvents()
        }

        verify(setAudioShuffleEnabledUseCase, never()).invoke(false)
    }

    @Test
    fun `test that cycleRepeatMode persists REPEAT_ALL when current mode is OFF`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_OFF))
            awaitItem() // Data
            underTest.cycleRepeatMode()
        }

        verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ALL.ordinal)
    }

    @Test
    fun `test that cycleRepeatMode persists REPEAT_ONE when current mode is ALL`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_ALL))
            awaitItem() // Data
            underTest.cycleRepeatMode()
        }

        verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ONE.ordinal)
    }

    @Test
    fun `test that cycleRepeatMode persists REPEAT_NONE when current mode is ONE`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_ONE))
            awaitItem() // Data
            underTest.cycleRepeatMode()
        }

        verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_NONE.ordinal)
    }

    @Test
    fun `test that cycleRepeatMode does not persist a repeat mode before the player state arrives`() =
        runTest {
            underTest.cycleRepeatMode()
            advanceUntilIdle()

            verify(setAudioRepeatModeUseCase, never()).invoke(any())
        }

    @Test
    fun `test that consecutive cycleRepeatMode calls advance the mode before the player reports it`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_OFF))
                awaitItem() // Data

                underTest.cycleRepeatMode()
                underTest.cycleRepeatMode()
            }
            advanceUntilIdle()

            inOrder(setAudioRepeatModeUseCase) {
                verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ALL.ordinal)
                verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ONE.ordinal)
            }
        }

    @Test
    fun `test that four consecutive cycleRepeatMode calls write the whole cycle in order`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_OFF))
                awaitItem() // Data

                underTest.cycleRepeatMode()
                underTest.cycleRepeatMode()
                underTest.cycleRepeatMode()
                gatewayPlayerState.emit(
                    audioControllerState(
                        repeatMode = Player.REPEAT_MODE_OFF,
                        currentPositionMs = 1_000L,
                    )
                )
                awaitItem() // Data from a position tick, still reporting the old mode

                underTest.cycleRepeatMode()
            }
            advanceUntilIdle()

            inOrder(setAudioRepeatModeUseCase) {
                verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ALL.ordinal)
                verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ONE.ordinal)
                verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_NONE.ordinal)
                verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ALL.ordinal)
            }
        }

    @Test
    fun `test that cycleRepeatMode resumes from the player state once it reports the pending mode`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_OFF))
                awaitItem() // Data

                underTest.cycleRepeatMode()
                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_ALL))
                awaitItem() // Data with the applied mode

                underTest.cycleRepeatMode()
            }
            advanceUntilIdle()

            verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ONE.ordinal)
        }

    @Test
    fun `test that a repeat mode report clears a stale pending mode once no write is in flight`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_OFF))
                awaitItem() // Data

                underTest.cycleRepeatMode() // pending = ALL
                advanceUntilIdle() // the write settles without the player ever reporting ALL

                // Another writer (e.g. the queue screen's continuous-playback toggle) settled
                // the player on a different mode.
                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_ONE))
                awaitItem() // Data with the externally applied mode

                underTest.cycleRepeatMode()
            }
            advanceUntilIdle()

            // The second tap must cycle from the reported ONE, not from the stale pending ALL.
            verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_NONE.ordinal)
        }

    @Test
    fun `test that a repeat mode report keeps the pending mode while a write is in flight`() =
        runTest {
            val writeGate = CompletableDeferred<Unit>()
            whenever(setAudioRepeatModeUseCase(any())).doSuspendableAnswer { writeGate.await() }

            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_OFF))
                awaitItem() // Data

                underTest.cycleRepeatMode() // pending = ALL, write suspended at the gate

                // A report of a mode the tap never asked for arrives while the write is still
                // in flight — it may simply be an older state, so pending must survive it.
                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_ONE))
                awaitItem() // Data with the reported mode

                underTest.cycleRepeatMode()
            }
            writeGate.complete(Unit)
            advanceUntilIdle()

            inOrder(setAudioRepeatModeUseCase) {
                verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ALL.ordinal)
                verify(setAudioRepeatModeUseCase).invoke(RepeatToggleMode.REPEAT_ONE.ordinal)
            }
        }

    @Test
    fun `test that setAudioRepeatModeUseCase is not called when the player reports a repeat mode change`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_OFF))
                awaitItem() // Data (initial)

                gatewayPlayerState.emit(audioControllerState(repeatMode = Player.REPEAT_MODE_ALL))
                awaitItem() // Data with new repeat mode
            }

            verify(setAudioRepeatModeUseCase, never()).invoke(any())
        }

    @Test
    fun `test that setCurrentIntent updates adapter type in uiState`() = runTest {
        val intent = mock<Intent>().apply {
            whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(false)
            whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(42)
        }

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState())
            awaitItem() // Data (initial from gateway)
            underTest.startPlayback(intent)
            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.currentAdapterType).isEqualTo(42)
        }
    }

    @Test
    fun `test that startPlayback calls startService on gateway when rebuildPlaylist is true`() =
        runTest {
            val intent = mock<Intent>().apply {
                whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(true)
                whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
            }
            underTest.startPlayback(intent)
            verify(gateway).startService(intent)
        }

    @Test
    fun `test that startPlayback clears a pending playback error when rebuilding the playlist`() =
        runTest {
            underTest.playbackError.test {
                assertThat(awaitItem()).isNull()
                audioPlayerErrorEventQueue.emit(AudioPlayerError.RetryExhausted(isNetworkAvailable = true))
                assertThat(awaitItem()).isNotNull()

                val intent = mock<Intent>().apply {
                    whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true))
                        .thenReturn(true)
                    whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
                }
                underTest.startPlayback(intent)

                assertThat(awaitItem()).isNull()
            }
        }

    @Test
    fun `test that startPlayback keeps a pending playback error when not rebuilding the playlist`() =
        runTest {
            underTest.playbackError.test {
                assertThat(awaitItem()).isNull()
                audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)
                assertThat(awaitItem()).isEqualTo(AudioPlayerError.NodeBlocked)

                val intent = mock<Intent>().apply {
                    whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true))
                        .thenReturn(false)
                    whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
                }
                underTest.startPlayback(intent)

                expectNoEvents()
            }
        }

    @Test
    fun `test that hasStartedPlayback turns true once startPlayback receives an intent`() =
        runTest {
            assertThat(underTest.hasStartedPlayback).isFalse()

            val intent = mock<Intent>().apply {
                whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(false)
                whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
            }
            underTest.startPlayback(intent)

            assertThat(underTest.hasStartedPlayback).isTrue()
        }

    @Test
    fun `test that startPlayback does not call startService when rebuildPlaylist is false`() =
        runTest {
            val intent = mock<Intent>().apply {
                whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(false)
                whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
            }
            underTest.startPlayback(intent)
            verify(gateway, never()).startService(intent)
        }

    @Test
    fun `test that startPlayback sets nodeSourceType to OFFLINE when adapter type is OFFLINE_ADAPTER`() =
        runTest {
            val intent = mockIntent(adapterType = OFFLINE_ADAPTER)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.OFFLINE)
            }
        }

    @Test
    fun `test that startPlayback sets nodeSourceType to FOLDER_LINK when adapter type is FOLDER_LINK_ADAPTER`() =
        runTest {
            val intent = mockIntent(adapterType = FOLDER_LINK_ADAPTER)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.FOLDER_LINK)
            }
        }

    @Test
    fun `test that artwork asks for the public node preview in a folder link`() =
        runTest {
            val intent = mockIntent(adapterType = FOLDER_LINK_ADAPTER)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                awaitItem() // Data with the folder link source
                gatewayPlayerState.emit(
                    audioControllerState(
                        queueItems = listOf(
                            AudioQueueItem(mediaId = "a", title = "A", artist = null, handle = 7L),
                            AudioQueueItem(mediaId = "b", title = "B", artist = null, handle = 8L),
                        ),
                        currentQueueIndex = 0,
                        currentMediaItemHandle = 7L,
                    )
                )
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.artwork?.previewData)
                    .isEqualTo(PreviewRequest(NodeId(7L), isPublicNode = true))
                assertThat(state.nextArtwork?.previewData)
                    .isEqualTo(PreviewRequest(NodeId(8L), isPublicNode = true))
            }
        }

    @Test
    fun `test that artwork is remapped for the folder link when no controller state follows`() =
        runTest {
            val intent = mockIntent(adapterType = FOLDER_LINK_ADAPTER)
            underTest.uiState.test {
                awaitItem() // Loading
                // The queue arrives before the intent, and a paused controller emits nothing
                // afterwards, so the artwork has to be remapped by startPlayback itself.
                gatewayPlayerState.emit(
                    audioControllerState(
                        queueItems = listOf(
                            AudioQueueItem(mediaId = "a", title = "A", artist = null, handle = 7L),
                        ),
                        currentMediaItemHandle = 7L,
                    )
                )
                val before = awaitItem() as AudioPlayerUiState.Data
                assertThat(before.artwork?.previewData)
                    .isEqualTo(PreviewRequest(NodeId(7L), isPublicNode = false))

                underTest.startPlayback(intent)

                // startPlayback remaps synchronously, so the last state already carries the flag.
                val after = expectMostRecentItem() as AudioPlayerUiState.Data
                assertThat(after.artwork?.previewData)
                    .isEqualTo(PreviewRequest(NodeId(7L), isPublicNode = true))
                assertThat(after.nodeSourceType).isEqualTo(NodeSourceType.FOLDER_LINK)
            }
        }

    @Test
    fun `test that startPlayback sets nodeSourceType to FOLDER_LINK when adapter type is FROM_ALBUM_SHARING`() =
        runTest {
            val intent = mockIntent(adapterType = FROM_ALBUM_SHARING)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.FOLDER_LINK)
            }
        }

    @Test
    fun `test that startPlayback sets nodeSourceType to CHAT when adapter type is FROM_CHAT`() =
        runTest {
            val intent = mockIntent(adapterType = FROM_CHAT)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.CHAT)
            }
        }

    @Test
    fun `test that startPlayback sets nodeSourceType to FILE_LINK when adapter type is FILE_LINK_ADAPTER`() =
        runTest {
            val intent = mockIntent(adapterType = FILE_LINK_ADAPTER)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.FILE_LINK)
            }
        }

    @Test
    fun `test that startPlayback sets nodeSourceType to VIDEO_PLAYER_DEFAULT when adapter type is not a known type`() =
        runTest {
            val intent = mockIntent(adapterType = 9999)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.nodeSourceType).isEqualTo(NodeSourceType.MEDIA_PLAYER_DEFAULT)
            }
        }

    @Test
    fun `test that startPlayback sets fileLinkUrl in uiState from URL_FILE_LINK intent extra`() =
        runTest {
            val intent = mockIntent(fileLinkUrl = "https://mega.nz/file/abc123")
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.fileLinkUrl).isEqualTo("https://mega.nz/file/abc123")
            }
        }

    @Test
    fun `test that startPlayback sets chatId in uiState when INTENT_EXTRA_KEY_CHAT_ID is a valid handle`() =
        runTest {
            val intent = mockIntent(chatId = 12345L)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.chatId).isEqualTo(12345L)
            }
        }

    @Test
    fun `test that startPlayback sets chatId to null in uiState when INTENT_EXTRA_KEY_CHAT_ID is INVALID_HANDLE`() =
        runTest {
            // Use OFFLINE_ADAPTER to ensure the state changes and a new emission is triggered.
            val intent = mockIntent(adapterType = OFFLINE_ADAPTER, chatId = -1L)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState())
                awaitItem() // Data (initial)
                underTest.startPlayback(intent)
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.chatId).isNull()
            }
        }

    private fun mockIntent(
        adapterType: Int = -1,
        fileLinkUrl: String? = null,
        localFilePath: String? = null,
        chatId: Long = -1L,
        msgId: Long = -1L,
    ): Intent = mock<Intent>().apply {
        whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(false)
        whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(adapterType)
        whenever(getLongExtra(INTENT_EXTRA_KEY_CHAT_ID, -1L)).thenReturn(chatId)
        whenever(getLongExtra(INTENT_EXTRA_KEY_MSG_ID, -1L)).thenReturn(msgId)
        whenever(getStringExtra(URL_FILE_LINK)).thenReturn(fileLinkUrl)
        whenever(getStringExtra(URL_LOCAL_FILE_PATH)).thenReturn(localFilePath)
    }

    @Test
    fun `test that onMediaItemTransition updates handle, thumbnail and preview in uiState`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState())
            awaitItem() // Data (initial)

            gatewayPlayerState.emit(
                audioControllerState(
                    currentMediaItemId = "some-uuid",
                    currentMediaItemHandle = 123456L
                )
            )

            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.currentPlayingHandle).isEqualTo(123456L)
            assertThat(state.thumbnailData).isNotNull()
            // The landscape backdrop reads the preview from the state rather than from the
            // artwork, so the state carries it separately.
            assertThat(state.previewData).isEqualTo(PreviewRequest(NodeId(123456L)))
        }
    }

    @Test
    fun `test that uiState emits node name after media item transition`() = runTest {
        val node = mock<FileNode>()
        whenever(node.name).thenReturn("track.mp3")
        whenever(getNodeByHandleUseCase(123456L)).thenReturn(node)

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState())
            awaitItem() // Data (initial, no mediaItemId change)

            gatewayPlayerState.emit(
                audioControllerState(
                    currentMediaItemId = "some-uuid",
                    currentMediaItemHandle = 123456L
                )
            )
            // fetchNodeName runs eagerly on UnconfinedTestDispatcher before mapToUiState, so
            // both playerState updates are conflated by StateFlow into a single emission
            // that carries both the new handle and the resolved node name.
            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.currentPlayingHandle).isEqualTo(123456L)
            assertThat(state.currentPlayingItemName).isEqualTo("track.mp3")
        }
    }

    @Test
    fun `test that a late node name for a previous track does not overwrite the current track name`() =
        runTest {
            val previousNodeFetch = CompletableDeferred<FileNode>()
            val previousNode = mock<FileNode>()
            whenever(previousNode.name).thenReturn("previous.mp3")
            val currentNode = mock<FileNode>()
            whenever(currentNode.name).thenReturn("current.mp3")
            whenever(getNodeByHandleUseCase(111L)).doSuspendableAnswer { previousNodeFetch.await() }
            whenever(getNodeByHandleUseCase(222L)).thenReturn(currentNode)

            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(currentMediaItemId = "a", currentMediaItemHandle = 111L)
                )
                awaitItem() // Data for 111, its name fetch still in flight

                gatewayPlayerState.emit(
                    audioControllerState(currentMediaItemId = "b", currentMediaItemHandle = 222L)
                )
                val current = expectMostRecentItem() as AudioPlayerUiState.Data
                assertThat(current.currentPlayingItemName).isEqualTo("current.mp3")

                // The fetch for the previous track resolves only now.
                previousNodeFetch.complete(previousNode)

                expectNoEvents()
                val latest = underTest.uiState.value as AudioPlayerUiState.Data
                assertThat(latest.currentPlayingItemName).isEqualTo("current.mp3")
            }
        }

    @Test
    fun `test that handleSideEffects fetches node name on first emission when media item handle is set`() =
        runTest {
            val node = mock<FileNode>()
            whenever(node.name).thenReturn("track.mp3")
            whenever(getNodeByHandleUseCase(123456L)).thenReturn(node)

            underTest.uiState.test {
                awaitItem() // Loading

                // First emission already carries a handle — fetchNodeName must fire even
                // though there is no previous state (prev == null path).
                gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123456L))

                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.currentPlayingItemName).isEqualTo("track.mp3")
            }
        }

    @Test
    fun `test that handleSideEffects does not call getNodeByHandleUseCase on first emission when media item handle is null`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading

                gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = null))
                awaitItem() // Data

                verify(getNodeByHandleUseCase, never()).invoke(any(), any())
            }
        }

    @Test
    fun `test that isPhaseTwoEnabled emits true when the phase two flag is on`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
        createUnderTest()

        underTest.isPhaseTwoEnabled.test {
            // expectMostRecentItem, because the cached default may or may not be observed first
            // depending on how soon the flag read completes.
            assertThat(expectMostRecentItem()).isTrue()
        }
    }

    @Test
    fun `test that isPhaseTwoEnabled stays false when the phase two flag is off`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(false)
        createUnderTest()

        underTest.isPhaseTwoEnabled.test {
            assertThat(awaitItem()).isFalse()
            expectNoEvents()
        }
        verify(getFeatureFlagValueUseCase)(ApiFeatures.AudioPlayerPhaseTwo)
    }

    @Test
    fun `test that isPhaseTwoEnabled stays false when reading the phase two flag fails`() =
        runTest {
            reset(getFeatureFlagValueUseCase)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo))
                .thenThrow(RuntimeException("boom"))
            createUnderTest()

            underTest.isPhaseTwoEnabled.test {
                assertThat(awaitItem()).isFalse()
                expectNoEvents()
            }
            verify(getFeatureFlagValueUseCase)(ApiFeatures.AudioPlayerPhaseTwo)
        }

    @Test
    fun `test that isInCall follows the call monitor when the phase two flag is on`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
        createUnderTest()

        inCallUpdates.emit(true)

        underTest.isInCall.test {
            assertThat(expectMostRecentItem()).isTrue()

            inCallUpdates.emit(false)
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that isInCall returns to false when the call monitor fails`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
        whenever(monitorParticipatingInChatCallUseCase()).thenReturn(
            flow {
                emit(true)
                throw IllegalStateException("monitor failed")
            }
        )
        createUnderTest()

        underTest.isInCall.test {
            assertThat(expectMostRecentItem()).isFalse()
        }
    }

    @Test
    fun `test that isInCall stays false when the phase two flag is off`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(false)
        createUnderTest()

        inCallUpdates.emit(true)

        underTest.isInCall.test {
            assertThat(awaitItem()).isFalse()
            expectNoEvents()
        }
    }

    @Test
    fun `test that artworkGlowColor emits the mapped colour when the phase two flag is on`() =
        runTest {
            reset(getFeatureFlagValueUseCase)
            whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
            createUnderTest()
            val bitmap = mock<Bitmap>()
            whenever(artworkGlowColorMapper(bitmap)).thenReturn(Color.Red)

            underTest.onArtworkLoaded(bitmap)

            underTest.artworkGlowColor.test {
                assertThat(expectMostRecentItem()).isEqualTo(Color.Red)
            }
        }

    @Test
    fun `test that artworkGlowColor stays null when the phase two flag is off`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(false)
        createUnderTest()
        val bitmap = mock<Bitmap>()

        underTest.onArtworkLoaded(bitmap)

        underTest.artworkGlowColor.test {
            assertThat(awaitItem()).isNull()
            expectNoEvents()
        }
        verifyNoInteractions(artworkGlowColorMapper)
    }

    @Test
    fun `test that artworkGlowColor clears when the artwork is gone`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
        createUnderTest()
        val bitmap = mock<Bitmap>()
        whenever(artworkGlowColorMapper(bitmap)).thenReturn(Color.Red)
        underTest.onArtworkLoaded(bitmap)

        underTest.onArtworkLoaded(null)

        underTest.artworkGlowColor.test {
            assertThat(expectMostRecentItem()).isNull()
        }
    }

    @Test
    fun `test that artworkGlowColor stays null when the mapper finds no colour`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
        createUnderTest()
        val bitmap = mock<Bitmap>()
        whenever(artworkGlowColorMapper(bitmap)).thenReturn(null)

        underTest.onArtworkLoaded(bitmap)

        underTest.artworkGlowColor.test {
            assertThat(expectMostRecentItem()).isNull()
        }
    }

    @Test
    fun `test that artworkGlowColor stays null when the mapper fails`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
        createUnderTest()
        val bitmap = mock<Bitmap>()
        whenever(artworkGlowColorMapper(bitmap)).thenThrow(RuntimeException("boom"))

        underTest.onArtworkLoaded(bitmap)

        underTest.artworkGlowColor.test {
            assertThat(expectMostRecentItem()).isNull()
        }
    }

    @Test
    fun `test that artworkGlowColor keeps its colour when a read is cancelled`() = runTest {
        // What a cancelled read looks like from the catch: the next track cancels this job and
        // withContext resumes by throwing. The cancelled read must leave the state alone rather
        // than clear the colour the next track is about to set.
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
        createUnderTest()
        val firstArtwork = mock<Bitmap>()
        val cancelledArtwork = mock<Bitmap>()
        whenever(artworkGlowColorMapper(firstArtwork)).thenReturn(Color.Red)
        whenever(artworkGlowColorMapper(cancelledArtwork))
            .thenThrow(CancellationException("replaced by the next track"))
        underTest.onArtworkLoaded(firstArtwork)

        underTest.onArtworkLoaded(cancelledArtwork)

        assertThat(underTest.artworkGlowColor.value).isEqualTo(Color.Red)
    }

    @Test
    fun `test that isPodcastMode is false by default`() = runTest {
        assertThat(underTest.isPodcastMode.value).isFalse()
    }

    @Test
    fun `test that isPodcastMode stays false when player duration is below podcast threshold`() =
        runTest {
            underTest.isPodcastMode.test {
                awaitItem() // default false
                gatewayPlayerState.emit(audioControllerState(durationMs = 5 * 60 * 1_000L))
                expectNoEvents()
            }
        }

    @Test
    fun `test that isPodcastMode becomes true when player duration exceeds podcast threshold`() =
        runTest {
            underTest.isPodcastMode.test {
                awaitItem() // default false
                gatewayPlayerState.emit(audioControllerState(durationMs = 15 * 60 * 1_000L))
                assertThat(awaitItem()).isTrue()
            }
        }

    @Test
    fun `test that togglePlayerMode sets isPodcastMode to false when in podcast mode`() = runTest {
        underTest.isPodcastMode.test {
            awaitItem() // default false
            gatewayPlayerState.emit(audioControllerState(durationMs = 15 * 60 * 1_000L))
            awaitItem() // podcast auto-detected
            underTest.togglePlayerMode()
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that togglePlayerMode sets isPodcastMode to true when in music mode`() = runTest {
        underTest.isPodcastMode.test {
            awaitItem() // default false
            underTest.togglePlayerMode()
            assertThat(awaitItem()).isTrue()
        }
    }

    @Test
    fun `test that togglePlayerMode override is not overwritten by player state update`() =
        runTest {
            underTest.isPodcastMode.test {
                awaitItem() // default false
                underTest.togglePlayerMode()
                assertThat(awaitItem()).isTrue()
                // Same track, short duration — override must be preserved
                gatewayPlayerState.emit(
                    audioControllerState(durationMs = 5 * 60 * 1_000L, currentMediaItemId = null)
                )
                expectNoEvents()
            }
        }

    @Test
    fun `test that isPodcastMode updates from player state after track changes`() = runTest {
        underTest.isPodcastMode.test {
            awaitItem() // default false
            gatewayPlayerState.emit(
                audioControllerState(currentMediaItemId = "track1", durationMs = 15 * 60 * 1_000L)
            )
            assertThat(awaitItem()).isTrue() // podcast auto-detected
            underTest.togglePlayerMode()
            assertThat(awaitItem()).isFalse()
            // Track change resets override — long duration → auto-detected as podcast
            gatewayPlayerState.emit(
                audioControllerState(currentMediaItemId = "track2", durationMs = 15 * 60 * 1_000L)
            )
            assertThat(awaitItem()).isTrue()
        }
    }

    @Test
    fun `test that setPlaybackSpeed delegates to gateway`() = runTest {
        underTest.setPlaybackSpeed(1.5f, PlaybackSpeedSource.Preset)
        verify(gateway).setPlaybackSpeed(1.5f)
    }

    @Test
    fun `test that setPlaybackSpeed stores the speed against the playing track`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
        createUnderTest()
        underTest.uiState.test {
            awaitItem()
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 7L))
            awaitItem()
        }

        underTest.setPlaybackSpeed(1.5f, PlaybackSpeedSource.Preset)
        advanceUntilIdle()

        verify(saveMediaPlaybackSpeedUseCase)(
            mediaHandle = 7L,
            speed = 1.5f,
            mediaType = MediaType.Audio,
        )
    }

    @Test
    fun `test that setPlaybackSpeed does not store the speed while phase two is off`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(false)
        createUnderTest()
        underTest.uiState.test {
            awaitItem()
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 7L))
            awaitItem()
        }

        underTest.setPlaybackSpeed(1.5f, PlaybackSpeedSource.Preset)
        advanceUntilIdle()

        verifyNoInteractions(saveMediaPlaybackSpeedUseCase)
    }

    @Test
    fun `test that setPlaybackSpeed does not store the speed when no track is playing`() = runTest {
        reset(getFeatureFlagValueUseCase)
        whenever(getFeatureFlagValueUseCase(ApiFeatures.AudioPlayerPhaseTwo)).thenReturn(true)
        createUnderTest()

        underTest.setPlaybackSpeed(1.5f, PlaybackSpeedSource.Preset)
        advanceUntilIdle()

        verifyNoInteractions(saveMediaPlaybackSpeedUseCase)
    }

    @Test
    fun `test that currentPlaybackSpeed in uiState reflects playback speed from player state`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(playbackSpeed = 1.5f))
                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.currentPlaybackSpeed).isEqualTo(1.5f)
            }
        }

    @Test
    fun `test that a failing shuffle persistence does not crash and uiState keeps updating`() =
        runTest {
            whenever(setAudioShuffleEnabledUseCase(true)).doSuspendableAnswer {
                throw IOException("disk full")
            }

            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(shuffleEnabled = false))
                awaitItem() // Data, shuffle off

                gatewayPlayerState.emit(audioControllerState(shuffleEnabled = true))

                val state = awaitItem() as AudioPlayerUiState.Data
                assertThat(state.shuffleEnabled).isTrue()
                verify(setAudioShuffleEnabledUseCase).invoke(true)
            }
        }

    @Test
    fun `test that sleepTimerState is Inactive initially`() = runTest {
        assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.Inactive)
    }

    @Test
    fun `test that setSleepTimer emits CountingDown immediately when a timed option is selected`() =
        runTest {
            underTest.sleepTimerState.test {
                assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
                underTest.setSleepTimer(SleepTimerOption.Minutes5)
                val state = awaitItem() as SleepTimerState.CountingDown
                assertThat(state.option).isEqualTo(SleepTimerOption.Minutes5)
                assertThat(state.remaining).isEqualTo(SleepTimerOption.Minutes5.duration)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that setSleepTimer emits EndOfTrack when EndOfTrack option is selected`() = runTest {
        underTest.sleepTimerState.test {
            assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
            underTest.setSleepTimer(SleepTimerOption.EndOfTrack)
            assertThat(awaitItem()).isEqualTo(SleepTimerState.EndOfTrack)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that cancelSleepTimer emits Inactive when a timed countdown is active`() = runTest {
        underTest.setSleepTimer(SleepTimerOption.Minutes5)
        underTest.sleepTimerState.test {
            assertThat(awaitItem()).isInstanceOf(SleepTimerState.CountingDown::class.java)
            underTest.cancelSleepTimer()
            assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that cancelSleepTimer emits Inactive when EndOfTrack mode is active`() = runTest {
        underTest.setSleepTimer(SleepTimerOption.EndOfTrack)
        underTest.sleepTimerState.test {
            assertThat(awaitItem()).isEqualTo(SleepTimerState.EndOfTrack)
            underTest.cancelSleepTimer()
            assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that setSleepTimer replaces the active option when called again`() = runTest {
        underTest.sleepTimerState.test {
            assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
            underTest.setSleepTimer(SleepTimerOption.Minutes60)
            awaitItem() // Minutes60 CountingDown
            underTest.setSleepTimer(SleepTimerOption.Minutes15)
            val state = awaitItem() as SleepTimerState.CountingDown
            assertThat(state.option).isEqualTo(SleepTimerOption.Minutes15)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that setSleepTimer replaces EndOfTrack mode with a timed countdown`() = runTest {
        underTest.sleepTimerState.test {
            assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
            underTest.setSleepTimer(SleepTimerOption.EndOfTrack)
            assertThat(awaitItem()).isEqualTo(SleepTimerState.EndOfTrack)
            underTest.setSleepTimer(SleepTimerOption.Minutes30)
            val state = awaitItem() as SleepTimerState.CountingDown
            assertThat(state.option).isEqualTo(SleepTimerOption.Minutes30)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that setSleepTimer replaces a timed countdown with EndOfTrack mode`() = runTest {
        underTest.sleepTimerState.test {
            assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
            underTest.setSleepTimer(SleepTimerOption.Minutes30)
            awaitItem() // CountingDown
            underTest.setSleepTimer(SleepTimerOption.EndOfTrack)
            assertThat(awaitItem()).isEqualTo(SleepTimerState.EndOfTrack)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that setSleepTimer decrements remaining after each tick`() = runTest {
        underTest.sleepTimerState.test {
            assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
            underTest.setSleepTimer(SleepTimerOption.Minutes5)
            awaitItem() // initial CountingDown(300_000)
            advanceClock(1.seconds)
            val afterOneTick = awaitItem() as SleepTimerState.CountingDown
            assertThat(afterOneTick.remaining).isEqualTo(299.seconds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that setSleepTimer follows the wall clock when a tick wakes up late`() = runTest {
        underTest.sleepTimerState.test {
            assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
            underTest.setSleepTimer(SleepTimerOption.Minutes5)
            awaitItem() // initial CountingDown(300_000)

            // The 1 s tick wakes up 3 s late: the wall clock reads 4 s past the start, so the
            // remaining time must reflect those 4 s, not the single tick that was scheduled.
            fakeClockOffsetMillis += 3_000L
            advanceClock(1.seconds)

            val afterLateTick = awaitItem() as SleepTimerState.CountingDown
            assertThat(afterLateTick.remaining).isEqualTo(296.seconds)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that setSleepTimer never reports more than the chosen duration when the clock jumps back`() =
        runTest {
            underTest.sleepTimerState.test {
                assertThat(awaitItem()).isEqualTo(SleepTimerState.Inactive)
                underTest.setSleepTimer(SleepTimerOption.Minutes5)
                awaitItem() // initial CountingDown(300_000)

                // The wall clock is set back by a minute before the first tick fires. The clamped
                // value equals the initial one, so the StateFlow emits nothing new.
                fakeClockOffsetMillis -= 60_000L
                advanceClock(1.seconds)

                expectNoEvents()
                val afterJump = underTest.sleepTimerState.value as SleepTimerState.CountingDown
                assertThat(afterJump.remaining).isEqualTo(5.minutes)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that setSleepTimer pauses gateway and emits Inactive when countdown expires`() =
        runTest {
            underTest.setSleepTimer(SleepTimerOption.Minutes5)
            advanceClock(5.minutes)
            assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.Inactive)
            verify(gateway).pause()
        }

    @Test
    fun `test that sleepTimerState becomes Inactive and gateway pauses when the track auto-advances during EndOfTrack mode`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemId = "track-1"))
            underTest.setSleepTimer(SleepTimerOption.EndOfTrack)

            gatewayPlayerState.emit(
                audioControllerState(currentMediaItemId = "track-2", lastItemTransitionWasAuto = true)
            )

            assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.Inactive)
            verify(gateway).pause()
        }

    @Test
    fun `test that sleepTimerState becomes Inactive without pausing when the user changes track during EndOfTrack mode`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemId = "track-1"))
            underTest.setSleepTimer(SleepTimerOption.EndOfTrack)

            // A skip / queue tap / notification-next arrives as a non-AUTO item transition.
            gatewayPlayerState.emit(
                audioControllerState(currentMediaItemId = "track-2", lastItemTransitionWasAuto = false)
            )

            assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.Inactive)
            verify(gateway, never()).pause()
        }

    @Test
    fun `test that sleepTimerState becomes Inactive when player stops naturally near end of track in EndOfTrack mode`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemId = "track-1"))
            underTest.setSleepTimer(SleepTimerOption.EndOfTrack)

            val durationMs = 10_000L
            gatewayPlayerState.emit(
                audioControllerState(
                    currentMediaItemId = "track-1",
                    isPlaying = true,
                    durationMs = durationMs,
                    currentPositionMs = 0L,
                )
            )
            gatewayPlayerState.emit(
                audioControllerState(
                    currentMediaItemId = "track-1",
                    isPlaying = false,
                    durationMs = durationMs,
                    currentPositionMs = 9_000L, // within 1500 ms of end
                )
            )

            assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.Inactive)
        }

    @Test
    fun `test that sleepTimerState remains EndOfTrack when player pauses far from end of track`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemId = "track-1"))
            underTest.setSleepTimer(SleepTimerOption.EndOfTrack)

            val durationMs = 10_000L
            gatewayPlayerState.emit(
                audioControllerState(
                    currentMediaItemId = "track-1",
                    isPlaying = true,
                    durationMs = durationMs,
                    currentPositionMs = 5_000L,
                )
            )
            gatewayPlayerState.emit(
                audioControllerState(
                    currentMediaItemId = "track-1",
                    isPlaying = false,
                    durationMs = durationMs,
                    currentPositionMs = 5_000L, // more than 1500 ms from end
                )
            )

            assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.EndOfTrack)
        }

    @Test
    fun `test that sleepTimerState becomes Inactive when player becomes idle while countdown is active`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(mediaItemCount = 1, isIdle = false))
            underTest.setSleepTimer(SleepTimerOption.Minutes5)
            assertThat(underTest.sleepTimerState.value).isInstanceOf(SleepTimerState.CountingDown::class.java)

            gatewayPlayerState.emit(audioControllerState(mediaItemCount = 1, isIdle = true))

            assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.Inactive)
        }

    @Test
    fun `test that sleepTimerState becomes Inactive when player becomes idle while EndOfTrack mode is active`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(mediaItemCount = 1, isIdle = false))
            underTest.setSleepTimer(SleepTimerOption.EndOfTrack)
            assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.EndOfTrack)

            gatewayPlayerState.emit(audioControllerState(mediaItemCount = 1, isIdle = true))

            assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.Inactive)
        }


    @Test
    fun `test that resumedFromPosition emits the formatted position when the service queues a resume event`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123L))
            val event = AudioResumeEvent(mediaHandle = 123L, resumePositionMs = 945_000L)

            underTest.resumedFromPosition.test {
                assertThat(awaitItem()).isNull()

                audioResumeEventQueue.emit(event)

                assertThat(awaitItem()).isEqualTo("15:45")
            }
        }

    @Test
    fun `test that resumedFromPosition includes hours when the resume position is past an hour`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123L))
            val event = AudioResumeEvent(mediaHandle = 123L, resumePositionMs = 3_945_000L)

            underTest.resumedFromPosition.test {
                assertThat(awaitItem()).isNull()

                audioResumeEventQueue.emit(event)

                assertThat(awaitItem()).isEqualTo("1:05:45")
            }
        }

    @Test
    fun `test that resumedFromPosition stays null when the resume event is for another item`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 456L))
            val event = AudioResumeEvent(mediaHandle = 123L, resumePositionMs = 945_000L)

            underTest.resumedFromPosition.test {
                assertThat(awaitItem()).isNull()

                audioResumeEventQueue.emit(event)

                expectNoEvents()
            }
        }

    @Test
    fun `test that resumedFromPosition emits once the player reports the item the event belongs to`() =
        runTest {
            val event = AudioResumeEvent(mediaHandle = 123L, resumePositionMs = 945_000L)

            underTest.resumedFromPosition.test {
                assertThat(awaitItem()).isNull()

                // The service emits at play(), which can land before Media3 reports the new item.
                gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 456L))
                audioResumeEventQueue.emit(event)
                expectNoEvents()

                gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123L))

                assertThat(awaitItem()).isEqualTo("15:45")
            }
        }

    @Test
    fun `test that startPlayback clears a stale resume announcement`() = runTest {
        gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123L))

        underTest.resumedFromPosition.test {
            assertThat(awaitItem()).isNull()

            // Latched while no screen was attached to consume it.
            audioResumeEventQueue.emit(AudioResumeEvent(mediaHandle = 123L, resumePositionMs = 945_000L))
            assertThat(awaitItem()).isEqualTo("15:45")

            val intent = mock<Intent>().apply {
                whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(true)
                whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
            }
            underTest.startPlayback(intent)

            assertThat(awaitItem()).isNull()
        }
    }

    @Test
    fun `test that onResumeEventConsumed clears the pending resume event`() = runTest {
        gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123L))
        val event = AudioResumeEvent(mediaHandle = 123L, resumePositionMs = 945_000L)

        underTest.resumedFromPosition.test {
            assertThat(awaitItem()).isNull()
            audioResumeEventQueue.emit(event)
            assertThat(awaitItem()).isEqualTo("15:45")

            underTest.onResumeEventConsumed()

            assertThat(awaitItem()).isNull()
        }
    }

    @Test
    fun `test that restartFromBeginning seeks to start and discards the resumed track's saved position`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123456L))
            underTest.resumedFromPosition.test {
                assertThat(awaitItem()).isNull()
                audioResumeEventQueue.emit(
                    AudioResumeEvent(mediaHandle = 123456L, resumePositionMs = 60_000L)
                )
                assertThat(awaitItem()).isNotNull() // announcement armed for 123456

                underTest.restartFromBeginning()

                verify(gateway).seekTo(0L)
                verify(deleteAudioPlaybackInfoUseCase).invoke(123456L)
            }
        }

    @Test
    fun `test that restartFromBeginning still restarts the resumed track after the announcement was consumed`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123456L))
            underTest.resumedFromPosition.test {
                assertThat(awaitItem()).isNull()
                audioResumeEventQueue.emit(
                    AudioResumeEvent(mediaHandle = 123456L, resumePositionMs = 60_000L)
                )
                assertThat(awaitItem()).isNotNull()

                // The screen consumes the announcement as soon as the snackbar is queued; the
                // Restart action is tapped afterwards, while the snackbar is still visible.
                underTest.onResumeEventConsumed()
                assertThat(awaitItem()).isNull()

                underTest.restartFromBeginning()

                verify(gateway).seekTo(0L)
                verify(deleteAudioPlaybackInfoUseCase).invoke(123456L)
            }
        }

    @Test
    fun `test that restartFromBeginning does nothing when no resume announcement is pending`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123456L))

            underTest.restartFromBeginning()

            verify(gateway, never()).seekTo(any())
            verify(deleteAudioPlaybackInfoUseCase, never()).invoke(any())
        }

    @Test
    fun `test that restartFromBeginning does nothing when the resumed track has auto-advanced`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123456L))
            underTest.resumedFromPosition.test {
                assertThat(awaitItem()).isNull()
                audioResumeEventQueue.emit(
                    AudioResumeEvent(mediaHandle = 123456L, resumePositionMs = 60_000L)
                )
                assertThat(awaitItem()).isNotNull()

                // Auto-advanced to another track while the snackbar was still showing.
                gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 999L))

                underTest.restartFromBeginning()

                verify(gateway, never()).seekTo(any())
                verify(deleteAudioPlaybackInfoUseCase, never()).invoke(any())
            }
        }

    @Test
    fun `test that uiState stays Loading when controller state has no media items`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(AudioPlayerUiState.Loading)

            gatewayPlayerState.emit(audioControllerState(mediaItemCount = 0, isIdle = true))

            expectNoEvents()
        }
    }

    @Test
    fun `test that the launch of a session this screen did not start is adopted`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading

            audioPlayerCurrentLaunch.record(launchIntent(adapterType = AUDIO_BROWSE_ADAPTER))
            gatewayPlayerState.emit(audioControllerState())

            // The source the track came from is what the player's per-source actions read.
            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.currentAdapterType).isEqualTo(AUDIO_BROWSE_ADAPTER)
        }
    }

    @Test
    fun `test that adopting a launch does not start the service again`() = runTest {
        audioPlayerCurrentLaunch.record(launchIntent(adapterType = AUDIO_BROWSE_ADAPTER))
        advanceUntilIdle()

        // The service is already playing it; starting it again would rebuild the queue the user
        // is listening to.
        verify(gateway, never()).startService(any())
    }

    @Test
    fun `test that the launch this screen started is not adopted a second time`() = runTest {
        underTest.startPlayback(launchIntent(adapterType = FILE_BROWSER_ADAPTER))
        advanceUntilIdle()

        // Recording the launch must not make the collector apply it again: adopting resolves
        // the node to pick the player mode, and the second pass would resolve it over.
        verify(getNodeByHandleUseCase, times(1)).invoke(any(), any())
    }

    @Test
    fun `test that the launch this screen starts wins over one recorded before it opened`() =
        runTest {
            // A session started from another screen is already recorded when this ViewModel is
            // built, so the collector has one to adopt before the screen hands over its own.
            audioPlayerCurrentLaunch.record(launchIntent(adapterType = AUDIO_BROWSE_ADAPTER))
            createUnderTest()

            underTest.uiState.test {
                awaitItem() // Loading

                underTest.startPlayback(launchIntent(adapterType = FILE_BROWSER_ADAPTER))
                gatewayPlayerState.emit(audioControllerState())

                // The screen describes the file the user opened, not the one already playing.
                assertThat((awaitItem() as AudioPlayerUiState.Data).currentAdapterType)
                    .isEqualTo(FILE_BROWSER_ADAPTER)
            }
            // Adopting the recorded launch must not start the service: that session is running.
            verify(gateway, times(1)).startService(any())
        }

    @Test
    fun `test that a launch recorded later replaces the one this screen started`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            underTest.startPlayback(launchIntent(adapterType = FILE_BROWSER_ADAPTER))
            gatewayPlayerState.emit(audioControllerState())
            // The screen describes its own launch first, so the assertion below shows a change
            // rather than the only value this state ever held.
            assertThat((awaitItem() as AudioPlayerUiState.Data).currentAdapterType)
                .isEqualTo(FILE_BROWSER_ADAPTER)

            // Adopting re-maps the state on its own; no further controller emission is needed.
            audioPlayerCurrentLaunch.record(launchIntent(adapterType = AUDIO_BROWSE_ADAPTER))

            assertThat((awaitItem() as AudioPlayerUiState.Data).currentAdapterType)
                .isEqualTo(AUDIO_BROWSE_ADAPTER)
        }
    }

    @Test
    fun `test that playbackError emits when the service parks a terminal error`() = runTest {
        underTest.playbackError.test {
            assertThat(awaitItem()).isNull()

            audioPlayerErrorEventQueue.emit(AudioPlayerError.RetryExhausted(isNetworkAvailable = true))

            assertThat(awaitItem())
                .isEqualTo(AudioPlayerError.RetryExhausted(isNetworkAvailable = true))
        }
    }

    @Test
    fun `test that playbackError stays empty while the screen is not claiming`() = runTest {
        underTest.stopClaimingPlaybackErrors()

        underTest.playbackError.test {
            assertThat(awaitItem()).isNull()

            audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)

            expectNoEvents()
        }
        assertThat(audioPlayerErrorEventQueue.consume()).isEqualTo(AudioPlayerError.NodeBlocked)
    }

    @Test
    fun `test that playbackError emits an error queued before the screen started claiming`() =
        runTest {
            underTest.stopClaimingPlaybackErrors()
            audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)

            underTest.playbackError.test {
                assertThat(awaitItem()).isNull()

                underTest.startClaimingPlaybackErrors()

                assertThat(awaitItem()).isEqualTo(AudioPlayerError.NodeBlocked)
            }
        }

    @Test
    fun `test that onPlaybackErrorAcknowledged clears playbackError`() = runTest {
        underTest.playbackError.test {
            assertThat(awaitItem()).isNull()
            audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)
            assertThat(awaitItem()).isEqualTo(AudioPlayerError.NodeBlocked)

            underTest.onPlaybackErrorAcknowledged()

            assertThat(awaitItem()).isNull()
        }
    }

    @Test
    fun `test that onPlaybackErrorAcknowledged skips to the next item when a taken down track leaves others in the queue`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(mediaItemCount = 2, hasNext = true))
                awaitItem() // Data
                audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)
                advanceUntilIdle()

                val continues = underTest.onPlaybackErrorAcknowledged()

                assertThat(continues).isTrue()
                verify(gateway).skipToNext()
                verify(gateway).play()
                verify(gateway, never()).endSession()
            }
        }

    @Test
    fun `test that onPlaybackErrorAcknowledged keeps playback going when it is called twice`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(mediaItemCount = 2, hasNext = true))
                awaitItem() // Data
                audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)
                advanceUntilIdle()
                underTest.onPlaybackErrorAcknowledged()

                val continues = underTest.onPlaybackErrorAcknowledged()

                assertThat(continues).isTrue()
                verify(gateway, never()).endSession()
                verify(gateway, times(1)).skipToNext()
            }
        }

    @Test
    fun `test that onPlaybackErrorAcknowledged ends the session when the taken down track is the only item`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(mediaItemCount = 1, hasNext = false))
                awaitItem() // Data
                audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)
                advanceUntilIdle()

                val continues = underTest.onPlaybackErrorAcknowledged()

                assertThat(continues).isFalse()
                verify(gateway).endSession()
                verify(gateway, never()).skipToNext()
            }
        }

    @Test
    fun `test that onPlaybackErrorAcknowledged ends the session when the error is not a takedown`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(mediaItemCount = 2, hasNext = true))
                awaitItem() // Data
                audioPlayerErrorEventQueue.emit(
                    AudioPlayerError.RetryExhausted(isNetworkAvailable = true)
                )
                advanceUntilIdle()

                val continues = underTest.onPlaybackErrorAcknowledged()

                assertThat(continues).isFalse()
                verify(gateway).endSession()
                verify(gateway, never()).skipToNext()
                verify(gateway, never()).stop()
            }
        }

    @Test
    fun `test that a rename of the playing node refreshes currentPlayingItemName`() = runTest {
        val originalNode = mock<FileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("original.mp3")
        }
        val renamedNode = mock<FileNode> {
            on { id }.thenReturn(NodeId(123L))
            on { name }.thenReturn("renamed.mp3")
        }
        whenever(getNodeByHandleUseCase(123L)).thenReturn(originalNode, renamedNode)

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123L))
            awaitItem() // Data with the original name

            nodeUpdates.emit(
                NodeUpdate(mapOf<Node, List<NodeChanges>>(renamedNode to listOf(NodeChanges.Name)))
            )

            val state = awaitItem() as AudioPlayerUiState.Data
            assertThat(state.currentPlayingItemName).isEqualTo("renamed.mp3")
        }
    }

    @Test
    fun `test that removal of the playing node skips to the next item`() = runTest {
        val removedNode = mock<FileNode> { on { id }.thenReturn(NodeId(123L)) }

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(currentMediaItemHandle = 123L, mediaItemCount = 2, hasNext = true)
            )
            awaitItem() // Data

            nodeUpdates.emit(NodeUpdate(mapOf<Node, List<NodeChanges>>(removedNode to listOf(NodeChanges.Remove))))

            verify(gateway).skipToNext()
        }
    }

    @Test
    fun `test that removal of the playing node ends the session when repeat all would only wrap onto the removed item`() =
        runTest {
            val removedNode = mock<FileNode> { on { id }.thenReturn(NodeId(123L)) }

            underTest.uiState.test {
                awaitItem() // Loading
                // Under repeat-all a single-item queue still reports hasNext: the "next" item is
                // the removed one itself, so playback must stop instead of skipping.
                gatewayPlayerState.emit(
                    audioControllerState(
                        currentMediaItemHandle = 123L,
                        mediaItemCount = 1,
                        repeatMode = Player.REPEAT_MODE_ALL,
                        hasNext = true,
                    )
                )
                awaitItem() // Data

                nodeUpdates.emit(NodeUpdate(mapOf<Node, List<NodeChanges>>(removedNode to listOf(NodeChanges.Remove))))

                verify(gateway).endSession()
                verify(gateway, never()).skipToNext()
            }
        }

    @Test
    fun `test that removal of the playing node ends the session when it is the only queue item`() =
        runTest {
            val removedNode = mock<FileNode> { on { id }.thenReturn(NodeId(123L)) }

            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(currentMediaItemHandle = 123L, mediaItemCount = 1)
                )
                awaitItem() // Data

                nodeUpdates.emit(NodeUpdate(mapOf<Node, List<NodeChanges>>(removedNode to listOf(NodeChanges.Remove))))

                verify(gateway).endSession()
                verify(gateway, never()).skipToNext()
            }
        }

    @Test
    fun `test that removal of the playing node ends the session when it is the last item without repeat all`() =
        runTest {
            val removedNode = mock<FileNode> { on { id }.thenReturn(NodeId(123L)) }

            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        currentMediaItemHandle = 123L,
                        mediaItemCount = 2,
                        currentQueueIndex = 1,
                    )
                )
                awaitItem() // Data

                nodeUpdates.emit(NodeUpdate(mapOf<Node, List<NodeChanges>>(removedNode to listOf(NodeChanges.Remove))))

                verify(gateway).endSession()
                verify(gateway, never()).skipToNext()
            }
        }

    @Test
    fun `test that moving the playing node to the rubbish bin skips to the next item`() = runTest {
        val movedNode = mock<FileNode> { on { id }.thenReturn(NodeId(123L)) }
        whenever(isNodeInRubbishOrDeletedUseCase(123L)).thenReturn(true)

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(currentMediaItemHandle = 123L, mediaItemCount = 2, hasNext = true)
            )
            awaitItem() // Data

            nodeUpdates.emit(NodeUpdate(mapOf<Node, List<NodeChanges>>(movedNode to listOf(NodeChanges.Parent))))

            verify(gateway).skipToNext()
            verify(gateway, never()).endSession()
        }
    }

    @Test
    fun `test that moving the playing node to another folder leaves playback alone`() = runTest {
        val movedNode = mock<FileNode> { on { id }.thenReturn(NodeId(123L)) }
        // The file is still reachable, so the stream keeps working and the user did not discard it.
        whenever(isNodeInRubbishOrDeletedUseCase(123L)).thenReturn(false)

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(
                audioControllerState(currentMediaItemHandle = 123L, mediaItemCount = 2, hasNext = true)
            )
            awaitItem() // Data

            nodeUpdates.emit(NodeUpdate(mapOf<Node, List<NodeChanges>>(movedNode to listOf(NodeChanges.Parent))))

            verify(gateway, never()).skipToNext()
            verify(gateway, never()).endSession()
        }
    }

    @Test
    fun `test that removal of the playing node skips when repeat all can wrap the queue`() =
        runTest {
            val removedNode = mock<FileNode> { on { id }.thenReturn(NodeId(123L)) }

            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        currentMediaItemHandle = 123L,
                        mediaItemCount = 2,
                        currentQueueIndex = 1,
                        repeatMode = Player.REPEAT_MODE_ALL,
                        hasNext = true,
                    )
                )
                awaitItem() // Data

                nodeUpdates.emit(NodeUpdate(mapOf<Node, List<NodeChanges>>(removedNode to listOf(NodeChanges.Remove))))

                verify(gateway).skipToNext()
                verify(gateway, never()).endSession()
            }
        }

    @Test
    fun `test that node updates for other nodes are ignored`() = runTest {
        val otherNode = mock<FileNode> { on { id }.thenReturn(NodeId(999L)) }

        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123L))
            awaitItem() // Data

            nodeUpdates.emit(NodeUpdate(mapOf<Node, List<NodeChanges>>(otherNode to listOf(NodeChanges.Remove))))

            verify(gateway, never()).skipToNext()
        }
    }

    @Test
    fun `test that EndOfTrack timer pauses playback when a repeat-one loop wraps the position`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        currentMediaItemId = "track-1",
                        isPlaying = true,
                        repeatMode = Player.REPEAT_MODE_ONE,
                        durationMs = 60_000L,
                        currentPositionMs = 59_500L,
                    )
                )
                awaitItem() // Data near the end of the track
                underTest.setSleepTimer(SleepTimerOption.EndOfTrack)

                // The loop wraps: same item, still playing, position jumps back to the start.
                gatewayPlayerState.emit(
                    audioControllerState(
                        currentMediaItemId = "track-1",
                        isPlaying = true,
                        repeatMode = Player.REPEAT_MODE_ONE,
                        durationMs = 60_000L,
                        currentPositionMs = 500L,
                    )
                )
                awaitItem() // Data after the wrap

                verify(gateway).pause()
                assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.Inactive)
            }
        }

    @Test
    fun `test that EndOfTrack timer survives an in-playback backwards seek from the end`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        currentMediaItemId = "track-1",
                        isPlaying = true,
                        repeatMode = Player.REPEAT_MODE_ONE,
                        durationMs = 60_000L,
                        currentPositionMs = 59_500L,
                    )
                )
                awaitItem() // Data near the end of the track
                underTest.setSleepTimer(SleepTimerOption.EndOfTrack)

                // A seek back to mid-track while still playing lands far from the start,
                // which a genuine repeat-one wrap never does.
                gatewayPlayerState.emit(
                    audioControllerState(
                        currentMediaItemId = "track-1",
                        isPlaying = true,
                        repeatMode = Player.REPEAT_MODE_ONE,
                        durationMs = 60_000L,
                        currentPositionMs = 30_000L,
                    )
                )
                awaitItem()

                verify(gateway, never()).pause()
                assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.EndOfTrack)
            }
        }

    @Test
    fun `test that EndOfTrack timer survives an ordinary backwards seek while paused`() =
        runTest {
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(
                    audioControllerState(
                        currentMediaItemId = "track-1",
                        isPlaying = true,
                        repeatMode = Player.REPEAT_MODE_ONE,
                        durationMs = 60_000L,
                        currentPositionMs = 59_500L,
                    )
                )
                awaitItem() // Data near the end of the track
                underTest.setSleepTimer(SleepTimerOption.EndOfTrack)

                // Paused before the jump back — not a seamless loop, must not trigger the timer.
                gatewayPlayerState.emit(
                    audioControllerState(
                        currentMediaItemId = "track-1",
                        isPlaying = false,
                        repeatMode = Player.REPEAT_MODE_ONE,
                        durationMs = 60_000L,
                        currentPositionMs = 500L,
                    )
                )
                awaitItem()

                verify(gateway, never()).pause()
                assertThat(underTest.sleepTimerState.value).isEqualTo(SleepTimerState.EndOfTrack)
            }
        }

    @Test
    fun `test that togglePlayPause is refused when a call is ongoing and player is paused`() =
        runTest {
            whenever(isParticipatingInChatCallUseCase()).thenReturn(true)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(isPlaying = false))
                awaitItem() // Data

                underTest.togglePlayPause()

                verify(gateway, never()).play()
                assertThat(underTest.controlBlockedByCall.value).isEqualTo(triggered)
            }
        }

    @Test
    fun `test that togglePlayPause still pauses when a call is ongoing and player is playing`() =
        runTest {
            whenever(isParticipatingInChatCallUseCase()).thenReturn(true)
            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(isPlaying = true))
                awaitItem() // Data

                underTest.togglePlayPause()

                verify(gateway).pause()
                assertThat(underTest.controlBlockedByCall.value).isEqualTo(consumed)
            }
        }

    @Test
    fun `test that seekTo is refused when a call is ongoing`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)

        underTest.seekTo(5_000L)

        verify(gateway, never()).seekTo(any())
        assertThat(underTest.controlBlockedByCall.value).isEqualTo(triggered)
    }

    @Test
    fun `test that onNextClicked is refused when a call is ongoing`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)

        underTest.onNextClicked()

        verify(gateway, never()).skipToNext()
        verify(analyticsTracker, never()).trackEvent(AudioPlayerNextButtonPressedEvent)
        assertThat(underTest.controlBlockedByCall.value).isEqualTo(triggered)
    }

    @Test
    fun `test that onSwipedToPrevious is refused when a call is ongoing`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)

        underTest.onSwipedToPrevious()

        verify(gateway, never()).skipToPreviousMediaItem()
        verify(analyticsTracker, never()).trackEvent(AudioPlayerSwipeToPreviousEvent)
        assertThat(underTest.controlBlockedByCall.value).isEqualTo(triggered)
    }

    @Test
    fun `test that sessionEnded emits when the service ends an active session`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(isPlaying = true))
            awaitItem() // Data — an active session was shown

            gatewayPlayerState.emit(
                audioControllerState(mediaItemCount = 1, isIdle = true, isSessionEnded = true)
            )
            cancelAndIgnoreRemainingEvents()
        }

        assertThat(underTest.sessionEnded.value).isTrue()
    }

    @Test
    fun `test that sessionEnded stays false when no active session was ever shown`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading

            gatewayPlayerState.emit(
                audioControllerState(mediaItemCount = 0, isIdle = true, isSessionEnded = true)
            )
            expectNoEvents()
        }

        assertThat(underTest.sessionEnded.value).isFalse()
    }

    @Test
    fun `test that startPlayback clears a previous session-ended signal`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(isPlaying = true))
            awaitItem() // Data
            gatewayPlayerState.emit(
                audioControllerState(mediaItemCount = 1, isIdle = true, isSessionEnded = true)
            )
            cancelAndIgnoreRemainingEvents()
        }
        assertThat(underTest.sessionEnded.value).isTrue()

        val intent = mock<Intent>().apply {
            whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(true)
            whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
        }
        underTest.startPlayback(intent)

        assertThat(underTest.sessionEnded.value).isFalse()
    }

    @Test
    fun `test that startPlayback resets uiState to Loading when the previous session has ended`() =
        runTest {
            val intent = mock<Intent>().apply {
                whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(true)
                whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
            }

            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(isPlaying = true, title = "Old"))
                awaitItem() // Data for the previous track
                gatewayPlayerState.emit(
                    audioControllerState(mediaItemCount = 1, isIdle = true, isSessionEnded = true)
                )
                skipItems(1) // Data updated with the ended flags

                underTest.startPlayback(intent)

                assertThat(awaitItem()).isEqualTo(AudioPlayerUiState.Loading)
                expectNoEvents()
            }
        }

    @Test
    fun `test that startPlayback keeps the current uiState when the previous session is still live`() =
        runTest {
            val intent = mock<Intent>().apply {
                whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(true)
                whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
            }

            underTest.uiState.test {
                awaitItem() // Loading
                gatewayPlayerState.emit(audioControllerState(isPlaying = true, title = "Live"))
                awaitItem() // Data for the still-playing track

                underTest.startPlayback(intent)
                cancelAndIgnoreRemainingEvents()
            }

            assertThat(underTest.uiState.value).isInstanceOf(AudioPlayerUiState.Data::class.java)
        }

    @Test
    fun `test that startPlayback drains a pending resume event when rebuilding the playlist`() =
        runTest {
            audioResumeEventQueue.emit(AudioResumeEvent(mediaHandle = 999L, resumePositionMs = 5_000L))
            val intent = mock<Intent>().apply {
                whenever(getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true)).thenReturn(true)
                whenever(getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, -1)).thenReturn(-1)
            }

            underTest.startPlayback(intent)

            assertThat(audioResumeEventQueue.consume()).isNull()
        }

    @Test
    fun `test that hasActiveSession reflects whether the queue holds items`() = runTest {
        underTest.hasActiveSession.test {
            gatewayPlayerState.emit(audioControllerState(mediaItemCount = 0, isIdle = true))
            assertThat(awaitItem()).isFalse()

            gatewayPlayerState.emit(audioControllerState(mediaItemCount = 2))
            assertThat(awaitItem()).isTrue()
        }
    }

    @Test
    fun `test that setPlaybackSpeed tracks the preset event when a preset speed is selected`() =
        runTest {
            underTest.setPlaybackSpeed(1.25f, PlaybackSpeedSource.Preset)

            verify(analyticsTracker).trackEvent(AudioPlayerSpeedChangeTo_1_25XEvent)
            verify(analyticsTracker, never()).trackEvent(AudioPlayerSpeedChangeBySliderEvent)
        }

    @Test
    fun `test that setPlaybackSpeed tracks the slider event when the slider lands on a preset value`() =
        runTest {
            underTest.setPlaybackSpeed(1.25f, PlaybackSpeedSource.Slider)

            verify(analyticsTracker).trackEvent(AudioPlayerSpeedChangeBySliderEvent)
            verify(analyticsTracker, never()).trackEvent(AudioPlayerSpeedChangeTo_1_25XEvent)
        }

    @Test
    fun `test that setSleepTimer tracks the event matching the chosen option`() = runTest {
        underTest.setSleepTimer(SleepTimerOption.Minutes30)
        underTest.setSleepTimer(SleepTimerOption.EndOfTrack)

        verify(analyticsTracker).trackEvent(AudioPlayerSleepTimer30MinutesEvent)
        verify(analyticsTracker).trackEvent(AudioPlayerSleepTimerEndOfTrackEvent)
    }

    @Test
    fun `test that a player-driven idle reset does not track the turn off event`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(isPlaying = true))
            awaitItem() // Data
            gatewayPlayerState.emit(audioControllerState(mediaItemCount = 1, isIdle = true))
            cancelAndIgnoreRemainingEvents()
        }

        verify(analyticsTracker, never()).trackEvent(AudioPlayerSleepTimerTurnOffEvent)
    }

    @Test
    fun `test that cancelSleepTimer tracks the turn off event`() = runTest {
        underTest.cancelSleepTimer()

        verify(analyticsTracker).trackEvent(AudioPlayerSleepTimerTurnOffEvent)
    }

    @Test
    fun `test that togglePlayerMode tracks the mode the player switches to`() = runTest {
        underTest.togglePlayerMode() // music -> podcast
        underTest.togglePlayerMode() // podcast -> music

        verify(analyticsTracker).trackEvent(AudioPlayerPodcastModeEnabledEvent)
        verify(analyticsTracker).trackEvent(AudioPlayerMusicModeEnabledEvent)
    }

    @Test
    fun `test that seekForward15 tracks the forward event only`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data

            underTest.seekForward15()

            verify(analyticsTracker).trackEvent(AudioPlayerForward15SecondsEvent)
            verify(analyticsTracker, never()).trackEvent(AudioPlayerBack15SecondsEvent)
        }
    }

    @Test
    fun `test that seekBackward15 tracks the backward event only`() = runTest {
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data

            underTest.seekBackward15()

            verify(analyticsTracker).trackEvent(AudioPlayerBack15SecondsEvent)
            verify(analyticsTracker, never()).trackEvent(AudioPlayerForward15SecondsEvent)
        }
    }

    @Test
    fun `test that a 15 second seek refused by an ongoing call is not tracked`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)
        underTest.uiState.test {
            awaitItem() // Loading
            gatewayPlayerState.emit(audioControllerState(currentPositionMs = 30_000L))
            awaitItem() // Data

            underTest.seekForward15()

            verify(gateway, never()).seekTo(any())
            verify(analyticsTracker, never()).trackEvent(AudioPlayerForward15SecondsEvent)
        }
    }

    @Test
    fun `test that onQueueButtonPressed tracks the queue button event`() = runTest {
        underTest.onQueueButtonPressed()

        verify(analyticsTracker).trackEvent(AudioPlayerQueueButtonPressedEvent)
    }

    @Test
    fun `test that restartFromBeginning tracks the restart event when it restarts the track`() =
        runTest {
            gatewayPlayerState.emit(audioControllerState(currentMediaItemHandle = 123456L))
            underTest.resumedFromPosition.test {
                assertThat(awaitItem()).isNull()
                audioResumeEventQueue.emit(
                    AudioResumeEvent(mediaHandle = 123456L, resumePositionMs = 60_000L)
                )
                assertThat(awaitItem()).isNotNull()

                underTest.restartFromBeginning()

                verify(analyticsTracker).trackEvent(AudioPlayerRestartFromBeginningEvent)
            }
        }

    companion object {
        // Registered as a field (not @ExtendWith) so the tests can read the dispatcher's virtual
        // time and feed it to the ViewModel as its wall clock.
        @JvmField
        @RegisterExtension
        val mainDispatcherExtension = CoroutineMainDispatcherExtension()

        // Intent extra keys — must match values in AudioPlayerViewModel
        private const val INTENT_EXTRA_KEY_ADAPTER_TYPE = "adapterType"
        private const val INTENT_EXTRA_KEY_REBUILD_PLAYLIST = "REBUILD_PLAYLIST"
        private const val INTENT_EXTRA_KEY_CHAT_ID = "chatId"
        private const val INTENT_EXTRA_KEY_MSG_ID = "msgId"
        private const val URL_FILE_LINK = "URL_FILE_LINK"
        private const val URL_LOCAL_FILE_PATH = "URL_LOCAL_FILE_PATH"

        // Adapter type codes — must match values in AudioPlayerViewModel
        private const val OFFLINE_ADAPTER = 2004
        private const val FOLDER_LINK_ADAPTER = 2005
        private const val FILE_LINK_ADAPTER = 2019
        private const val FROM_CHAT = 2020
        private const val FROM_ALBUM_SHARING = 2041
    }
}

/**
 * Builds an [AudioControllerState] whose [mediaItemCount] follows [queueItems], and is one when
 * no queue is given: the ViewModel maps a state with an empty queue to Loading, so tests
 * describing an active player must always carry at least one item.
 */
private fun audioControllerState(
    isPlaying: Boolean = false,
    currentPositionMs: Long = 0L,
    durationMs: Long = 0L,
    repeatMode: Int = Player.REPEAT_MODE_OFF,
    shuffleEnabled: Boolean = false,
    mediaItemCount: Int? = null,
    isBuffering: Boolean = false,
    isIdle: Boolean = false,
    isSessionEnded: Boolean = false,
    title: String? = null,
    artist: String? = null,
    artworkUri: String? = null,
    currentMediaItemId: String? = null,
    playbackSpeed: Float = 1f,
    currentMediaItemHandle: Long? = null,
    currentQueueIndex: Int = 0,
    lastItemTransitionWasAuto: Boolean = false,
    hasNext: Boolean = false,
    queueItems: List<AudioQueueItem> = emptyList(),
    embeddedArtwork: EmbeddedArtwork? = null,
): AudioControllerState = AudioControllerState(
    isPlaying = isPlaying,
    currentPositionMs = currentPositionMs,
    durationMs = durationMs,
    repeatMode = repeatMode,
    shuffleEnabled = shuffleEnabled,
    mediaItemCount = mediaItemCount ?: queueItems.size.coerceAtLeast(1),
    isBuffering = isBuffering,
    isIdle = isIdle,
    isSessionEnded = isSessionEnded,
    title = title,
    artist = artist,
    artworkUri = artworkUri,
    currentMediaItemId = currentMediaItemId,
    playbackSpeed = playbackSpeed,
    currentMediaItemHandle = currentMediaItemHandle,
    currentQueueIndex = currentQueueIndex,
    lastItemTransitionWasAuto = lastItemTransitionWasAuto,
    hasNext = hasNext,
    queueItems = queueItems,
    embeddedArtwork = embeddedArtwork,
)

private fun threeTrackQueue() = listOf(
    AudioQueueItem(mediaId = "a", title = "A", artist = null, handle = 1L),
    AudioQueueItem(mediaId = "b", title = "B", artist = null, handle = 2L),
    AudioQueueItem(mediaId = "c", title = "C", artist = null, handle = 3L),
)
