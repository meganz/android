package mega.privacy.android.feature.mediaplayer.presentation.miniplayer

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.analytics.tracker.AnalyticsTracker
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.call.IsParticipatingInChatCallUseCase
import mega.privacy.android.feature.mediaplayer.data.AudioPlaybackRetryState
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerError
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerErrorEventQueue
import mega.privacy.android.feature.mediaplayer.data.gateway.AudioMediaControllerGateway
import mega.privacy.android.feature.mediaplayer.data.AudioPlayerSessionSignals
import mega.privacy.android.feature.mediaplayer.data.model.AudioControllerState
import mega.privacy.mobile.analytics.event.AudioMiniPlayerPausePressedEvent
import mega.privacy.mobile.analytics.event.AudioMiniPlayerPlayPressedEvent
import mega.privacy.mobile.analytics.event.AudioMiniPlayerSwipeToNextEvent
import mega.privacy.mobile.analytics.event.AudioMiniPlayerSwipeToPreviousEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class AudioMiniPlayerViewModelTest {

    private lateinit var underTest: AudioMiniPlayerViewModel
    private lateinit var playerStateFlow: MutableSharedFlow<AudioControllerState>
    private lateinit var sessionSignals: AudioPlayerSessionSignals
    private lateinit var audioPlaybackRetryState: AudioPlaybackRetryState
    private lateinit var audioPlayerErrorEventQueue: AudioPlayerErrorEventQueue

    private val gateway = mock<AudioMediaControllerGateway>()
    private val analyticsTracker = mock<AnalyticsTracker>()
    private val isParticipatingInChatCallUseCase = mock<IsParticipatingInChatCallUseCase>()

    @BeforeEach
    fun setUp() {
        reset(gateway, analyticsTracker, isParticipatingInChatCallUseCase)
        // Analytics.tracker throws when uninitialised, and that would propagate out of the
        // collect lambda that claims playback errors.
        Analytics.initialise(analyticsTracker)
        playerStateFlow = MutableSharedFlow(replay = 1)
        sessionSignals = AudioPlayerSessionSignals()
        audioPlaybackRetryState = AudioPlaybackRetryState()
        audioPlayerErrorEventQueue = AudioPlayerErrorEventQueue()
        whenever(gateway.playerState).thenReturn(playerStateFlow)
        underTest = AudioMiniPlayerViewModel(
            gateway,
            sessionSignals,
            audioPlaybackRetryState,
            audioPlayerErrorEventQueue,
            isParticipatingInChatCallUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        Analytics.initialise(null as AnalyticsTracker?)
    }

    @Test
    fun `test that uiState is hidden before any player state arrives`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(AudioMiniPlayerUiState.Hidden)
        }
    }

    @Test
    fun `test that uiState maps the player state`() = runTest {
        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(
                AudioControllerState(
                    mediaItemCount = 3,
                    title = "Orange (Live)",
                    artist = "Arcy Drive",
                    isPlaying = true,
                    currentPositionMs = 30_000L,
                    durationMs = 120_000L,
                )
            )
            val state = awaitItem() as AudioMiniPlayerUiState.Data
            assertThat(state.title).isEqualTo("Orange (Live)")
            assertThat(state.artist).isEqualTo("Arcy Drive")
            assertThat(state.isPlaying).isTrue()
            assertThat(state.progress).isEqualTo(0.25f)
        }
    }

    @Test
    fun `test that uiState is hidden when the queue is empty`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(AudioMiniPlayerUiState.Hidden)
            playerStateFlow.emit(AudioControllerState(mediaItemCount = 0, title = "Orange (Live)"))
            expectNoEvents()
        }
    }

    @Test
    fun `test that uiState is hidden when the session ended`() = runTest {
        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(
                AudioControllerState(
                    mediaItemCount = 3,
                    title = "Orange (Live)",
                    isSessionEnded = true,
                )
            )
            expectNoEvents()
        }
    }

    @Test
    fun `test that progress is zero when the duration is unknown`() = runTest {
        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(
                AudioControllerState(
                    mediaItemCount = 1,
                    currentPositionMs = 5_000L,
                    durationMs = 0L,
                )
            )
            assertThat((awaitItem() as AudioMiniPlayerUiState.Data).progress).isEqualTo(0f)
        }
    }

    @Test
    fun `test that progress is clamped to one when the position is reported beyond the duration`() = runTest {
        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(
                AudioControllerState(
                    mediaItemCount = 1,
                    title = "Orange (Live)",
                    currentPositionMs = 200_000L,
                    durationMs = 120_000L,
                )
            )
            assertThat((awaitItem() as AudioMiniPlayerUiState.Data).progress).isEqualTo(1f)
        }
    }

    @Test
    fun `test that uiState falls back to hidden when the player state flow fails`() = runTest {
        whenever(gateway.playerState).thenReturn(
            flow {
                emit(AudioControllerState(mediaItemCount = 1, title = "Orange (Live)"))
                // Without a suspension point the failure would land in the same dispatch as the
                // emission, and the conflating StateFlow would only ever show the fallback.
                delay(100)
                throw IllegalStateException("controller disconnected")
            }
        )
        underTest = AudioMiniPlayerViewModel(
            gateway,
            sessionSignals,
            audioPlaybackRetryState,
            audioPlayerErrorEventQueue,
            isParticipatingInChatCallUseCase,
        )

        underTest.uiState.test {
            var visible = awaitItem()
            while (visible !is AudioMiniPlayerUiState.Data) visible = awaitItem()
            assertThat(visible.title).isEqualTo("Orange (Live)")

            assertThat(awaitItem()).isEqualTo(AudioMiniPlayerUiState.Hidden)
        }
    }

    @Test
    fun `test that uiState reports loading while buffering`() = runTest {
        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(AudioControllerState(mediaItemCount = 1, isBuffering = true))
            assertThat((awaitItem() as AudioMiniPlayerUiState.Data).isLoading).isTrue()
        }
    }

    @Test
    fun `test that uiState reports loading while a failed track is retrying`() = runTest {
        underTest.uiState.test {
            awaitItem()
            // Between attempts the player is idle rather than buffering, and the bar has to stay
            // on the indicator through that window.
            playerStateFlow.emit(AudioControllerState(mediaItemCount = 1, isBuffering = false))
            assertThat((awaitItem() as AudioMiniPlayerUiState.Data).isLoading).isFalse()

            audioPlaybackRetryState.setRetrying(true)

            assertThat((awaitItem() as AudioMiniPlayerUiState.Data).isLoading).isTrue()
        }
    }

    @Test
    fun `test that uiState does not report loading while retrying with the notification dismissed`() =
        runTest {
            sessionSignals.setDismissed(true)
            audioPlaybackRetryState.setRetrying(true)

            underTest.uiState.test {
                awaitItem()
                playerStateFlow.emit(AudioControllerState(mediaItemCount = 1, isBuffering = false))
                // A dismissed notification parks playback, so a retry cannot resolve either.
                assertThat((awaitItem() as AudioMiniPlayerUiState.Data).isLoading).isFalse()
            }
        }

    @Test
    fun `test that uiState does not report loading while the notification is dismissed`() =
        runTest {
            sessionSignals.setDismissed(true)

            underTest.uiState.test {
                awaitItem()
                playerStateFlow.emit(AudioControllerState(mediaItemCount = 1, isBuffering = true))
                assertThat((awaitItem() as AudioMiniPlayerUiState.Data).isLoading).isFalse()
            }
        }

    @Test
    fun `test that uiState reports loading again once the notification is shown`() = runTest {
        sessionSignals.setDismissed(true)

        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(AudioControllerState(mediaItemCount = 1, isBuffering = true))
            assertThat((awaitItem() as AudioMiniPlayerUiState.Data).isLoading).isFalse()

            sessionSignals.setDismissed(false)
            assertThat((awaitItem() as AudioMiniPlayerUiState.Data).isLoading).isTrue()
        }
    }

    @Test
    fun `test that onPlayPauseClicked pauses when playing`() = runTest {
        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(AudioControllerState(mediaItemCount = 1, isPlaying = true))
            awaitItem()
            underTest.onPlayPauseClicked()
        }
        verify(gateway).pause()
        verify(gateway, never()).play()
        verify(analyticsTracker).trackEvent(AudioMiniPlayerPausePressedEvent)
    }

    @Test
    fun `test that onPlayPauseClicked plays when paused`() = runTest {
        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(AudioControllerState(mediaItemCount = 1, isPlaying = false))
            awaitItem()
            underTest.onPlayPauseClicked()
        }
        verify(gateway).play()
        verify(gateway, never()).pause()
        verify(analyticsTracker).trackEvent(AudioMiniPlayerPlayPressedEvent)
    }

    @Test
    fun `test that onSwipedToNext skips to the next item`() = runTest {
        underTest.onSwipedToNext()

        verify(gateway).skipToNext()
    }

    @Test
    fun `test that onSwipedToPrevious goes straight to the previous item`() = runTest {
        underTest.onSwipedToPrevious()

        verify(gateway).skipToPreviousMediaItem()
        verify(gateway, never()).skipToPrevious()
    }

    @Test
    fun `test that onSwipedToNext is refused when a call is ongoing`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)

        underTest.onSwipedToNext()
        advanceUntilIdle()

        verify(isParticipatingInChatCallUseCase).invoke()
        verify(gateway, never()).skipToNext()
        verify(analyticsTracker, never()).trackEvent(AudioMiniPlayerSwipeToNextEvent)
    }

    @Test
    fun `test that onSwipedToPrevious is refused when a call is ongoing`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)

        underTest.onSwipedToPrevious()
        advanceUntilIdle()

        verify(isParticipatingInChatCallUseCase).invoke()
        verify(gateway, never()).skipToPreviousMediaItem()
        verify(analyticsTracker, never()).trackEvent(AudioMiniPlayerSwipeToPreviousEvent)
    }

    @Test
    fun `test that onPlayPauseClicked is refused when a call is ongoing`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)
        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(AudioControllerState(mediaItemCount = 1, isPlaying = false))
            awaitItem()
            underTest.onPlayPauseClicked()
        }
        advanceUntilIdle()

        verify(isParticipatingInChatCallUseCase).invoke()
        verify(gateway, never()).play()
        verify(analyticsTracker, never()).trackEvent(AudioMiniPlayerPlayPressedEvent)
    }

    @Test
    fun `test that onSwipedToNext skips to the next item when the call check fails`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenThrow(RuntimeException("boom"))

        underTest.onSwipedToNext()
        advanceUntilIdle()

        verify(gateway).skipToNext()
    }

    @Test
    fun `test that onPlayPauseClicked still pauses when a call is ongoing`() = runTest {
        whenever(isParticipatingInChatCallUseCase()).thenReturn(true)
        underTest.uiState.test {
            awaitItem()
            playerStateFlow.emit(AudioControllerState(mediaItemCount = 1, isPlaying = true))
            awaitItem()
            underTest.onPlayPauseClicked()
        }

        verify(gateway).pause()
        verify(analyticsTracker).trackEvent(AudioMiniPlayerPausePressedEvent)
    }

    @Test
    fun `test that the first session connects the controller when no session ran before`() =
        runTest {
            advanceUntilIdle()

            sessionSignals.onSessionStarted()
            advanceUntilIdle()

            verify(gateway).reconnectIfDisconnected()
        }

    @Test
    fun `test that a new session asks the gateway to reconnect when the player state flow errors`() =
        runTest {
            // Its own gateway, because the ViewModel built in setUp also reconnects on the
            // signal below and would be counted against a shared mock.
            val failingGateway = mock<AudioMediaControllerGateway>()
            whenever(failingGateway.playerState).thenReturn(
                flow { throw IllegalStateException("controller disconnected") }
            )
            underTest = AudioMiniPlayerViewModel(
                failingGateway,
                sessionSignals,
                audioPlaybackRetryState,
                audioPlayerErrorEventQueue,
                isParticipatingInChatCallUseCase,
            )
            advanceUntilIdle()

            sessionSignals.onSessionStarted()
            advanceUntilIdle()

            verify(failingGateway).reconnectIfDisconnected()
        }

    @Test
    fun `test that playbackError emits when a bar is on screen`() = runTest {
        underTest.onBarResumed()

        underTest.playbackError.test {
            assertThat(awaitItem()).isNull()

            audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)

            assertThat(awaitItem()).isEqualTo(AudioPlayerError.NodeBlocked)
        }
    }

    @Test
    fun `test that playbackError stays empty while no bar is on screen`() = runTest {
        underTest.playbackError.test {
            assertThat(awaitItem()).isNull()

            audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)

            expectNoEvents()
        }
        assertThat(audioPlayerErrorEventQueue.consume()).isEqualTo(AudioPlayerError.NodeBlocked)
    }

    @Test
    fun `test that playbackError keeps emitting while another bar is still on screen`() = runTest {
        underTest.onBarResumed()
        underTest.onBarResumed()
        underTest.onBarPaused()

        underTest.playbackError.test {
            assertThat(awaitItem()).isNull()

            audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)

            assertThat(awaitItem()).isEqualTo(AudioPlayerError.NodeBlocked)
        }
    }

    @Test
    fun `test that playbackError stops emitting once the last bar leaves the screen`() = runTest {
        underTest.onBarResumed()
        underTest.onBarPaused()

        underTest.playbackError.test {
            assertThat(awaitItem()).isNull()

            audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)

            expectNoEvents()
        }
        assertThat(audioPlayerErrorEventQueue.consume()).isEqualTo(AudioPlayerError.NodeBlocked)
    }

    @Test
    fun `test that onPlaybackErrorAcknowledged ends the session when the error is not a blocked node`() =
        runTest {
            underTest.onBarResumed()
            underTest.uiState.test {
                awaitItem()
                playerStateFlow.emit(
                    AudioControllerState(mediaItemCount = 3, hasNext = true, title = "Orange")
                )
                awaitItem()
            }
            audioPlayerErrorEventQueue.emit(
                AudioPlayerError.RetryExhausted(isNetworkAvailable = false)
            )
            advanceUntilIdle()

            underTest.onPlaybackErrorAcknowledged()

            verify(gateway).endSession()
            verify(gateway, never()).skipToNext()
            assertThat(underTest.playbackError.value).isNull()
        }

    @Test
    fun `test that onPlaybackErrorAcknowledged skips to the next item when a blocked node has a queue`() =
        runTest {
            underTest.onBarResumed()
            underTest.uiState.test {
                awaitItem()
                playerStateFlow.emit(
                    AudioControllerState(mediaItemCount = 3, hasNext = true, title = "Orange")
                )
                awaitItem()
            }
            audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)
            advanceUntilIdle()

            underTest.onPlaybackErrorAcknowledged()

            verify(gateway).skipToNext()
            verify(gateway).play()
            verify(gateway, never()).endSession()
        }

    @Test
    fun `test that onPlaybackErrorAcknowledged ends the session when a blocked node is the only item`() =
        runTest {
            underTest.onBarResumed()
            underTest.uiState.test {
                awaitItem()
                playerStateFlow.emit(
                    AudioControllerState(mediaItemCount = 1, hasNext = false, title = "Orange")
                )
                awaitItem()
            }
            audioPlayerErrorEventQueue.emit(AudioPlayerError.NodeBlocked)
            advanceUntilIdle()

            underTest.onPlaybackErrorAcknowledged()

            verify(gateway).endSession()
            verify(gateway, never()).skipToNext()
        }
}
