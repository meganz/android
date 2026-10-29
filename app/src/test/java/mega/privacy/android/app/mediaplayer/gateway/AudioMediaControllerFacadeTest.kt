package mega.privacy.android.app.mediaplayer.gateway

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import app.cash.turbine.test
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.mediaplayer.service.AudioPlayerService
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.feature.mediaplayer.data.AudioQueueItemFactory
import mega.privacy.android.feature.mediaplayer.data.MediaHandleStore
import mega.privacy.android.feature.mediaplayer.data.model.AudioControllerState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import java.util.stream.Stream

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class AudioMediaControllerFacadeTest {

    private val context = mock<Context>()
    private val mediaHandleStore = mock<MediaHandleStore>()
    private val audioQueueItemFactory = mock<AudioQueueItemFactory>()
    private val controller = mock<MediaController> {
        on { currentTimeline } doReturn Timeline.EMPTY
        on { currentMediaItemIndex } doReturn 0
        on { currentPosition } doReturn 0L
        on { duration } doReturn 0L
        on { mediaMetadata } doReturn MediaMetadata.EMPTY
        on { playbackParameters } doReturn PlaybackParameters.DEFAULT
        on { playbackState } doReturn Player.STATE_IDLE
    }

    private lateinit var underTest: AudioMediaControllerFacade

    @BeforeEach
    fun setUp() {
        // The class is PER_CLASS, so these mocks are shared and their invocations would
        // otherwise accumulate across tests. clearInvocations keeps the stubbing.
        clearInvocations(context, mediaHandleStore, audioQueueItemFactory, controller)
        underTest = AudioMediaControllerFacade(
            context = context,
            mainDispatcher = UnconfinedTestDispatcher(),
            mediaHandleStore = mediaHandleStore,
            audioQueueItemFactory = audioQueueItemFactory,
        )
        // The session connection cannot be established in a JVM test, so the controller is
        // attached directly to exercise the listener translation.
        underTest.controller = controller
    }

    @Test
    fun `test that endSession goes through the service rather than stopping the controller`() {
        // The service only accepts commands while it runs, which it does whenever there is a
        // session to end.
        val wasRunning = AudioPlayerService.isRunning
        AudioPlayerService.isRunning = true
        try {
            underTest.endSession()
        } finally {
            AudioPlayerService.isRunning = wasRunning
        }

        // The command reaches the service, which is what ends the session for every screen.
        // The intent's action is not asserted: this is a plain JVM test, where the stubbed
        // android.jar drops what is written to an Intent.
        verify(context).startService(any())
        // Player.stop() would leave the queue and the session alive, and the mini player on
        // screen with them, which is the whole reason this does not use the controller.
        verify(controller, never()).stop()
    }

    @ParameterizedTest(name = "reason={0} -> lastItemTransitionWasAuto={1}")
    @MethodSource("transitionReasons")
    fun `test that onMediaItemTransition emits lastItemTransitionWasAuto derived from the reason`(
        reason: Int,
        expected: Boolean,
    ) = runTest {
        val mediaItem = MediaItem.Builder().setMediaId("media-id").build()

        underTest.playerListener.onMediaItemTransition(mediaItem, reason)

        underTest.playerState.test {
            val state = awaitItem()
            assertThat(state.currentMediaItemId).isEqualTo("media-id")
            assertThat(state.lastItemTransitionWasAuto).isEqualTo(expected)
        }
    }

    @Test
    fun `test that onAvailableCommandsChanged emits hasNext true when seek to next is available`() =
        runTest {
            // Player.Commands is backed by SparseBooleanArray, an android.jar stub on the JVM, so
            // the membership check is mocked instead of built.
            val commands = mock<Player.Commands> {
                on { contains(Player.COMMAND_SEEK_TO_NEXT) } doReturn true
            }

            underTest.playerListener.onAvailableCommandsChanged(commands)

            underTest.playerState.test {
                assertThat(awaitItem().hasNext).isTrue()
            }
        }

    @Test
    fun `test that onAvailableCommandsChanged emits hasNext false when seek to next is unavailable`() =
        runTest {
            val commands = mock<Player.Commands> {
                on { contains(Player.COMMAND_SEEK_TO_NEXT) } doReturn false
            }

            underTest.playerListener.onAvailableCommandsChanged(commands)

            underTest.playerState.test {
                assertThat(awaitItem().hasNext).isFalse()
            }
        }

    @Test
    fun `test that skipToNext calls seekToNext on the controller`() {
        underTest.skipToNext()

        verify(controller).seekToNext()
    }

    @Test
    fun `test that skipToPrevious calls seekToPrevious on the controller`() {
        underTest.skipToPrevious()

        verify(controller).seekToPrevious()
    }

    @Test
    fun `test that a stale connection failure does not drop the idle suppression of a reconnect`() =
        runTest {
            val staleFuture = mock<ListenableFuture<MediaController>>()
            val liveFuture = mock<ListenableFuture<MediaController>>()
            underTest.reconnectController()
            underTest.controllerFuture = liveFuture

            // releaseFuture() on the previous connection delivers its cancellation first.
            underTest.onControllerConnectionFailed(staleFuture, CancellationException())
            underTest.onControllerConnected(liveFuture, controller)

            try {
                underTest.playerState.test {
                    assertThat(awaitItem().isIdle).isFalse()
                }
            } finally {
                underTest.releaseController()
            }
        }

    @Test
    fun `test that a connection failure of the live future ends the reconnect`() = runTest {
        val liveFuture = mock<ListenableFuture<MediaController>>()
        underTest.reconnectController()
        underTest.controllerFuture = liveFuture

        underTest.onControllerConnectionFailed(liveFuture, RuntimeException("rejected"))

        // The dead attempt is dropped, so it cannot pass for one that is still in flight.
        assertThat(underTest.controllerFuture).isNull()
        // A later connection is not idle-suppressed by the reconnect that failed.
        val nextFuture = mock<ListenableFuture<MediaController>>()
        underTest.controllerFuture = nextFuture
        underTest.onControllerConnected(nextFuture, controller)
        try {
            underTest.playerState.test {
                assertThat(awaitItem().isIdle).isTrue()
            }
        } finally {
            underTest.releaseController()
        }
    }

    @Test
    fun `test that reconnecting leaves a live connection untouched`() {
        underTest.reconnectIfDisconnected()

        assertThat(underTest.controller).isSameInstanceAs(controller)
    }

    @Test
    fun `test that reconnecting leaves a connection that is still being established`() {
        val inFlight = mock<ListenableFuture<MediaController>>()
        underTest.controller = null
        underTest.controllerFuture = inFlight

        underTest.reconnectIfDisconnected()

        assertThat(underTest.controllerFuture).isSameInstanceAs(inFlight)
    }

    @Test
    fun `test that a stale connection result is released instead of installed`() {
        val staleFuture = mock<ListenableFuture<MediaController>>()
        val staleController = mock<MediaController>()
        underTest.controllerFuture = mock<ListenableFuture<MediaController>>()

        underTest.onControllerConnected(staleFuture, staleController)

        verify(staleController).release()
        verify(staleController, never()).addListener(underTest.playerListener)
        assertThat(underTest.controller).isSameInstanceAs(controller)
    }

    @Test
    fun `test that releasing the controller drops the connection, the tag cache and the state`() =
        runTest {
            underTest.playerListener.onMediaItemTransition(
                MediaItem.Builder().setMediaId("media-id").build(),
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
            )
            underTest.playerListener.onMediaMetadataChanged(
                MediaMetadata.Builder().setDisplayTitle("title").setArtist("artist").build()
            )

            underTest.releaseController()

            assertThat(underTest.controller).isNull()
            verify(audioQueueItemFactory).clearCache()
            underTest.playerState.test {
                assertThat(awaitItem())
                    .isEqualTo(AudioControllerState(isIdle = true, isSessionEnded = true))
            }
        }

    private fun transitionReasons(): Stream<Arguments> = Stream.of(
        Arguments.of(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO, true),
        Arguments.of(Player.MEDIA_ITEM_TRANSITION_REASON_SEEK, false),
        Arguments.of(Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED, false),
        Arguments.of(Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT, false),
    )
}
