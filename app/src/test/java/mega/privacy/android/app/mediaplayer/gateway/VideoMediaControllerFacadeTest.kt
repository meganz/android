package mega.privacy.android.app.mediaplayer.gateway

import android.content.Context
import android.view.TextureView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.feature.mediaplayer.data.model.PlayerIndex
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class VideoMediaControllerFacadeTest {

    private val context = mock<Context>()
    private val controller = mock<MediaController>()

    /**
     * Drives the facade's position poll. Kept separate from the one `runTest` owns and advanced
     * only by the tests that exercise the poll: a test dispatcher skips delays, so on a scheduler
     * that something else advances to idle the poll's `while (isActive)` loop becomes an unbounded
     * allocation loop that exhausts the test worker's heap.
     */
    private lateinit var playerScheduler: TestCoroutineScheduler

    private lateinit var underTest: VideoMediaControllerFacade

    @BeforeEach
    fun setUp() {
        reset(context, controller)
        playerScheduler = TestCoroutineScheduler()
        underTest = VideoMediaControllerFacade(
            context = context,
            mainDispatcher = StandardTestDispatcher(playerScheduler),
        )
        // A real controller always has one; an unstubbed mock answers null, and reading the
        // queue on connection would then fail every test in this class.
        whenever(controller.currentTimeline).thenReturn(Timeline.EMPTY)
    }

    @AfterEach
    fun tearDown() {
        // Guarded so a failure in setUp surfaces as itself rather than as an
        // UninitializedPropertyAccessException raised here.
        if (::underTest.isInitialized) underTest.release()
    }

    /**
     * A session connection cannot be established in a JVM test, so the controller is installed
     * through the same path a real connection takes. Assigning the field directly would skip
     * [VideoMediaControllerFacade.onControllerConnected], and with it the listener registration
     * that the teardown tests then assert is undone.
     */
    private fun connected() {
        val future = mock<ListenableFuture<MediaController>>()
        underTest.controllerFuture = future
        underTest.onControllerConnected(future, controller)
    }

    /** Only the position is read from it; the rest is what an unset, ad-free position carries. */
    private fun positionInfo(positionMs: Long) = Player.PositionInfo(
        null,
        0,
        null,
        null,
        0,
        positionMs,
        positionMs,
        C.INDEX_UNSET,
        C.INDEX_UNSET,
    )

    @ParameterizedTest(name = "playbackState={0} -> buffering={1}, ended={2}, ready={3}")
    @MethodSource("playbackStates")
    fun `test that onPlaybackStateChanged maps the raw player state`(
        state: Int,
        buffering: Boolean,
        ended: Boolean,
        ready: Boolean,
    ) = runTest {
        underTest.playerListener.onPlaybackStateChanged(state)

        underTest.playerState.test {
            val emitted = awaitItem()
            assertThat(emitted.isBuffering).isEqualTo(buffering)
            assertThat(emitted.isEnded).isEqualTo(ended)
            assertThat(emitted.isReady).isEqualTo(ready)
        }
    }

    @Test
    fun `test that isPlaying is true when the player is ready and playWhenReady`() = runTest {
        underTest.playerListener.onPlaybackStateChanged(Player.STATE_READY)
        underTest.playerListener.onPlayWhenReadyChanged(
            true,
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
        )

        underTest.playerState.test {
            assertThat(awaitItem().isPlaying).isTrue()
        }
    }

    @Test
    fun `test that isPlaying is false when the player is ready but paused`() = runTest {
        underTest.playerListener.onPlaybackStateChanged(Player.STATE_READY)
        underTest.playerListener.onPlayWhenReadyChanged(
            false,
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
        )

        underTest.playerState.test {
            val emitted = awaitItem()
            assertThat(emitted.isPlaying).isFalse()
            assertThat(emitted.pausedByUserRequest).isTrue()
        }
    }

    @Test
    fun `test that a pause the user did not ask for is not recorded as a user request`() = runTest {
        underTest.playerListener.onPlayWhenReadyChanged(
            false,
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS,
        )

        underTest.playerState.test {
            assertThat(awaitItem().pausedByUserRequest).isFalse()
        }
    }

    @Test
    fun `test that isPlaying is false when playWhenReady is set while still buffering`() = runTest {
        underTest.playerListener.onPlayWhenReadyChanged(
            true,
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
        )
        underTest.playerListener.onPlaybackStateChanged(Player.STATE_BUFFERING)

        underTest.playerState.test {
            val emitted = awaitItem()
            assertThat(emitted.playWhenReady).isTrue()
            assertThat(emitted.isPlaying).isFalse()
        }
    }

    @Test
    fun `test that onIsPlayingChanged samples position and duration while playing`() = runTest {
        whenever(controller.currentPosition).thenReturn(1_200L)
        whenever(controller.duration).thenReturn(9_000L)
        connected()

        underTest.playerListener.onIsPlayingChanged(true)
        playerScheduler.advanceTimeBy(1_100)

        underTest.playerState.test {
            val emitted = awaitItem()
            assertThat(emitted.currentPositionMs).isEqualTo(1_200L)
            assertThat(emitted.durationMs).isEqualTo(9_000L)
        }
    }

    @Test
    fun `test that onIsPlayingChanged stops sampling when playback pauses`() = runTest {
        connected()

        underTest.playerListener.onIsPlayingChanged(true)
        playerScheduler.advanceTimeBy(1_100)
        // Without this the assertion below would also hold if the poll had never started.
        verify(controller, atLeastOnce()).currentPosition
        clearInvocations(controller)

        underTest.playerListener.onIsPlayingChanged(false)
        // The one final sample on the way out is expected; what must not happen is the poll
        // continuing to fire after it.
        clearInvocations(controller)
        playerScheduler.advanceTimeBy(5_000)

        verify(controller, never()).currentPosition
        verify(controller, never()).duration
    }

    @Test
    fun `test that onIsPlayingChanged clamps a sampled position and duration below zero`() =
        runTest {
            // ExoPlayer reports C.TIME_UNSET, a large negative, for a duration it does not know yet.
            whenever(controller.currentPosition).thenReturn(-1L)
            whenever(controller.duration).thenReturn(C.TIME_UNSET)
            connected()

            underTest.playerListener.onIsPlayingChanged(true)
            playerScheduler.advanceTimeBy(600)

            // Zero is also the initial value of both fields, so the poll has to be shown to have
            // run for the assertions below to mean anything.
            verify(controller, atLeastOnce()).currentPosition
            verify(controller, atLeastOnce()).duration
            underTest.playerState.test {
                val emitted = awaitItem()
                assertThat(emitted.currentPositionMs).isEqualTo(0L)
                assertThat(emitted.durationMs).isEqualTo(0L)
            }
        }

    @Test
    fun `test that onMediaItemTransition keeps the video size`() = runTest {
        underTest.playerListener.onVideoSizeChanged(VideoSize(1920, 1080))

        underTest.playerListener.onMediaItemTransition(
            MediaItem.Builder().setMediaId("123").build(),
            Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
        )

        underTest.playerState.test {
            val emitted = awaitItem()
            assertThat(emitted.currentMediaHandle).isEqualTo(123L)
            assertThat(emitted.transitionUpdatesName).isTrue()
            assertThat(emitted.videoWidth).isEqualTo(1920)
            assertThat(emitted.videoHeight).isEqualTo(1080)
        }
    }

    @Test
    fun `test that onMediaItemTransition does not update the name when the item repeated`() =
        runTest {
            underTest.playerListener.onMediaItemTransition(
                MediaItem.Builder().setMediaId("123").build(),
                Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT,
            )

            underTest.playerState.test {
                assertThat(awaitItem().transitionUpdatesName).isFalse()
            }
        }

    @Test
    fun `test that onMediaItemTransition carries the name of the item the player moved to`() =
        runTest {
            underTest.playerListener.onMediaItemTransition(
                MediaItem.Builder()
                    .setMediaId("123")
                    .setMediaMetadata(
                        MediaMetadata.Builder().setDisplayTitle("holiday.mp4").build()
                    )
                    .build(),
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
            )

            // The display title rather than the title: the queue builder writes the node's name
            // there precisely because the container's own metadata overwrites the title.
            underTest.playerState.test {
                assertThat(awaitItem().currentMediaName).isEqualTo("holiday.mp4")
            }
        }

    @Test
    fun `test that onVideoSizeChanged ignores a zero size`() = runTest {
        underTest.playerListener.onVideoSizeChanged(VideoSize(1920, 1080))

        underTest.playerListener.onVideoSizeChanged(VideoSize.UNKNOWN)

        // A zero size arrives between items and would collapse the video frame to nothing.
        underTest.playerState.test {
            val emitted = awaitItem()
            assertThat(emitted.videoWidth).isEqualTo(1920)
            assertThat(emitted.videoHeight).isEqualTo(1080)
        }
    }

    @Test
    fun `test that onPlayerError does not take down the state stream`() = runTest {
        underTest.playerListener.onPlaybackStateChanged(Player.STATE_READY)

        underTest.playerListener.onPlayerError(
            PlaybackException("io", null, PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        )

        // Nothing consumes errors yet, so the contract is that one leaves the rest of the state
        // standing rather than resetting or completing the stream.
        underTest.playerState.test {
            assertThat(awaitItem().isReady).isTrue()
        }
    }

    @Test
    fun `test that play starts playback on the controller`() {
        connected()

        underTest.play()

        verify(controller).play()
    }

    @Test
    fun `test that pause stops playback on the controller`() {
        connected()

        underTest.pause()

        verify(controller).pause()
    }

    @Test
    fun `test that pauseWithoutUserIntent stops playback on the controller`() {
        connected()

        underTest.pauseWithoutUserIntent()

        verify(controller).pause()
    }

    @Test
    fun `test that a pause without user intent is not recorded as a user request`() = runTest {
        connected()

        underTest.pauseWithoutUserIntent()
        // Media3 reports this pause exactly as it reports the pause button's, which is what the
        // suppression exists to tell apart.
        underTest.playerListener.onPlayWhenReadyChanged(
            false,
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
        )

        underTest.playerState.test {
            assertThat(awaitItem().pausedByUserRequest).isFalse()
        }
    }

    @Test
    fun `test that the suppression covers only the pause that asked for it`() = runTest {
        connected()

        underTest.pauseWithoutUserIntent()
        underTest.playerListener.onPlayWhenReadyChanged(
            false,
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
        )
        // The user presses pause afterwards. Left latched, the suppression would swallow this one
        // too and playback would resume behind their back.
        underTest.pause()
        underTest.playerListener.onPlayWhenReadyChanged(
            false,
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
        )

        underTest.playerState.test {
            assertThat(awaitItem().pausedByUserRequest).isTrue()
        }
    }

    @Test
    fun `test that pauseWithoutUserIntent drops a play that was waiting for the connection`() {
        underTest.play()
        underTest.pauseWithoutUserIntent()

        connected()

        verify(controller, never()).play()
    }

    @Test
    fun `test that pause drops a play that was waiting for the connection`() {
        // Pausing before the controller arrives cannot reach the player, but it must still beat
        // the held play, or the video starts the moment the connection lands.
        underTest.play()
        underTest.pause()

        connected()

        verify(controller, never()).play()
    }

    @Test
    fun `test that seekTo moves the controller to the position`() {
        connected()

        underTest.seekTo(72_000L)

        verify(controller).seekTo(72_000L)
    }

    @Test
    fun `test that seekBack and seekForward use the player's own increment`() {
        connected()

        // Not arithmetic on a sampled position: the player knows where it is and clamps at both
        // ends, and the increment is the one the service built it with.
        underTest.seekBack()
        underTest.seekForward()

        verify(controller).seekBack()
        verify(controller).seekForward()
    }

    @Test
    fun `test that skipToPrevious and skipToNext move the controller between items`() {
        connected()

        underTest.skipToPrevious()
        underTest.skipToNext()

        verify(controller).seekToPrevious()
        verify(controller).seekToNext()
    }

    @Test
    fun `test that the transport commands do nothing before the controller arrives`() {
        underTest.seekBack()
        underTest.seekForward()
        underTest.skipToPrevious()
        underTest.skipToNext()

        verify(controller, never()).seekBack()
        verify(controller, never()).seekForward()
        verify(controller, never()).seekToPrevious()
        verify(controller, never()).seekToNext()
    }

    @Test
    fun `test that a position discontinuity refreshes the position and duration`() = runTest {
        whenever(controller.duration).thenReturn(225_000L)
        whenever(controller.currentPosition).thenReturn(72_000L)
        connected()

        // Polling only runs while playing, so without this a seek made from the paused screen
        // would leave the scrub bar showing where the drag began. Driven from the listener rather
        // than from seekTo so that a seek this facade did not issue — a media button, or another
        // controller on the player the service shares — is picked up too.
        underTest.playerListener.onPositionDiscontinuity(
            positionInfo(0L),
            positionInfo(72_000L),
            Player.DISCONTINUITY_REASON_SEEK,
        )

        underTest.playerState.test {
            val emitted = awaitItem()
            assertThat(emitted.currentPositionMs).isEqualTo(72_000L)
            assertThat(emitted.durationMs).isEqualTo(225_000L)
        }
    }

    @Test
    fun `test that a position discontinuity takes the position from the controller`() = runTest {
        whenever(controller.duration).thenReturn(55_000L)
        whenever(controller.currentPosition).thenReturn(13_000L)
        connected()

        // What the controller sends after a playlist change: the transition into the item.
        underTest.playerListener.onPositionDiscontinuity(
            positionInfo(38_000L),
            positionInfo(0L),
            Player.DISCONTINUITY_REASON_AUTO_TRANSITION,
        )

        underTest.playerState.test {
            assertThat(awaitItem().currentPositionMs).isEqualTo(13_000L)
        }
    }

    @Test
    fun `test that a position discontinuity keeps the duration the player already reported`() =
        runTest {
            whenever(controller.duration).thenReturn(225_000L)
            whenever(controller.currentPosition).thenReturn(72_000L)
            connected()
            underTest.playerListener.onPositionDiscontinuity(
                positionInfo(0L),
                positionInfo(72_000L),
                Player.DISCONTINUITY_REASON_SEEK,
            )

            // A player that has not worked out the length answers C.TIME_UNSET. Flooring that to
            // zero would erase a length already known, and the scrub bar refuses to seek without
            // one, with nothing left running to repair it while playback is paused.
            whenever(controller.duration).thenReturn(C.TIME_UNSET)
            whenever(controller.currentPosition).thenReturn(90_000L)
            underTest.playerListener.onPositionDiscontinuity(
                positionInfo(72_000L),
                positionInfo(90_000L),
                Player.DISCONTINUITY_REASON_SEEK,
            )

            underTest.playerState.test {
                val emitted = awaitItem()
                assertThat(emitted.currentPositionMs).isEqualTo(90_000L)
                assertThat(emitted.durationMs).isEqualTo(225_000L)
            }
        }

    @Test
    fun `test that seekTo does nothing before the controller arrives`() {
        underTest.seekTo(72_000L)

        verify(controller, never()).seekTo(any<Long>())
    }

    @Test
    fun `test that attachSurface binds the texture view to the controller`() {
        val textureView = mock<TextureView>()
        connected()

        underTest.attachSurface(textureView)

        verify(controller).setVideoTextureView(textureView)
    }

    @Test
    fun `test that clearSurface detaches the video output from the controller`() {
        val textureView = mock<TextureView>()
        connected()
        underTest.attachSurface(textureView)

        underTest.clearSurface()

        verify(controller).clearVideoTextureView(textureView)
    }

    @Test
    fun `test that clearSurface leaves a surface this instance did not attach alone`() {
        connected()

        underTest.clearSurface()

        // The player belongs to the service and may already be rendering a successor screen's
        // surface; clearing whatever it currently holds would black that screen out.
        verify(controller, never()).clearVideoSurface()
        verify(controller, never()).clearVideoTextureView(any())
    }

    @Test
    fun `test that the content commands are applied once the controller connects`() {
        val textureView = mock<TextureView>()
        val future = mock<ListenableFuture<MediaController>>()
        underTest.controllerFuture = future

        underTest.play()
        underTest.attachSurface(textureView)
        underTest.onControllerConnected(future, controller)

        // Nothing retries these, so losing one leaves a player that never starts or never shows a
        // picture.
        verify(controller).setVideoTextureView(textureView)
        verify(controller).play()
    }

    @Test
    fun `test that clearSurface drops a surface that is still waiting for the controller`() {
        val textureView = mock<TextureView>()
        val future = mock<ListenableFuture<MediaController>>()
        underTest.controllerFuture = future

        underTest.attachSurface(textureView)
        underTest.clearSurface()
        underTest.onControllerConnected(future, controller)

        // The owner's TextureView is gone by then; binding it would hold a detached view.
        verify(controller, never()).setVideoTextureView(any())
    }

    @Test
    fun `test that a failed connection reports the player as unavailable`() = runTest {
        val future = mock<ListenableFuture<MediaController>>()
        underTest.controllerFuture = future
        underTest.play()
        underTest.attachSurface(mock<TextureView>())

        underTest.onControllerConnectionFailed(future, RuntimeException("service unreachable"))

        // Nothing retries, so holding the commands would keep them for a controller that is not
        // coming while the owner has no way to tell the screen will stay black.
        underTest.playerState.test {
            assertThat(awaitItem().isPlayerUnavailable).isTrue()
        }
        underTest.onControllerConnected(future, controller)
        verify(controller, never()).play()
        verify(controller, never()).setVideoTextureView(any())
    }

    @Test
    fun `test that onIsPlayingChanged samples the position once more before the poll stops`() =
        runTest {
            whenever(controller.currentPosition).thenReturn(7_500L)
            whenever(controller.duration).thenReturn(9_000L)
            connected()

            underTest.playerListener.onIsPlayingChanged(false)

            // The poll can be a whole interval behind, and this value stands until playback
            // resumes, so it is the one a resume position would be taken from.
            underTest.playerState.test {
                assertThat(awaitItem().currentPositionMs).isEqualTo(7_500L)
            }
        }

    @Test
    fun `test that a stale connection result is released instead of installed`() {
        val staleController = mock<MediaController>()
        underTest.controllerFuture = mock<ListenableFuture<MediaController>>()

        underTest.onControllerConnected(mock<ListenableFuture<MediaController>>(), staleController)

        verify(staleController).release()
        verify(staleController, never()).addListener(underTest.playerListener)
        assertThat(underTest.controller).isNull()
    }

    @Test
    fun `test that release detaches the video surface and drops the controller`() {
        val textureView = mock<TextureView>()
        connected()
        underTest.attachSurface(textureView)

        underTest.release()

        verify(controller).removeListener(underTest.playerListener)
        verify(controller).clearVideoTextureView(textureView)
        assertThat(underTest.controller).isNull()
    }

    @Test
    fun `test that release leaves a surface this instance did not attach alone`() {
        connected()

        underTest.release()

        // Two players can overlap while the outgoing screen is torn down.
        verify(controller, never()).clearVideoSurface()
        verify(controller, never()).clearVideoTextureView(any())
    }

    @Test
    fun `test that release detaches the surface when removing the listener fails`() {
        val textureView = mock<TextureView>()
        connected()
        underTest.attachSurface(textureView)
        doThrow(IllegalStateException("controller already released"))
            .whenever(controller).removeListener(any())

        underTest.release()

        // A throw on the first teardown step must not strand the surface on a dead controller.
        verify(controller).clearVideoTextureView(textureView)
    }

    @Test
    fun `test that release is idempotent`() {
        connected()
        underTest.release()
        clearInvocations(controller)

        underTest.release()

        verify(controller, never()).clearVideoSurface()
    }

    /**
     * The real `Player.Commands` is backed by a `SparseBooleanArray`, which answers false to
     * everything against the android.jar stubs this class runs on. The facade asks the controller
     * instead, which is what these tests stub.
     */
    private fun allows(vararg commands: Int) {
        commands.forEach { whenever(controller.isCommandAvailable(it)).thenReturn(true) }
    }

    @Test
    fun `test that onAvailableCommandsChanged follows what the player will accept`() = runTest {
        connected()
        allows(
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SEEK_BACK,
        )

        underTest.playerListener.onAvailableCommandsChanged(Player.Commands.EMPTY)

        underTest.playerState.test {
            val state = awaitItem()
            assertThat(state.hasNext).isTrue()
            assertThat(state.hasPrevious).isFalse()
            assertThat(state.canRewind).isTrue()
            assertThat(state.canFastForward).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that a seek command without seeking in the item leaves the button unusable`() =
        runTest {
            connected()

            // What the player answers on an item it cannot seek within: the commands are there,
            // seeking in the item is not, and Media3's own control view greys the buttons on both
            // together.
            allows(Player.COMMAND_SEEK_BACK, Player.COMMAND_SEEK_FORWARD)

            underTest.playerListener.onAvailableCommandsChanged(Player.Commands.EMPTY)

            underTest.playerState.test {
                val state = awaitItem()
                assertThat(state.canRewind).isFalse()
                assertThat(state.canFastForward).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that connecting reads the commands a player already in use accepts`() = runTest {
        allows(Player.COMMAND_SEEK_TO_PREVIOUS)

        connected()

        underTest.playerState.test {
            val state = awaitItem()
            assertThat(state.hasPrevious).isTrue()
            assertThat(state.hasNext).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * Puts a queue of [names] behind the controller: a timeline that walks in index order, and an
     * item per index whose media id is its handle, as the video mapper builds them.
     */
    private fun queueOf(vararg names: String) {
        val count = names.size
        val timeline = mock<Timeline>()
        whenever(timeline.isEmpty).thenReturn(count == 0)
        whenever(timeline.getFirstWindowIndex(any()))
            .thenReturn(if (count == 0) C.INDEX_UNSET else 0)
        whenever(timeline.getNextWindowIndex(any(), eq(Player.REPEAT_MODE_OFF), any()))
            .thenAnswer { invocation ->
                val next = invocation.getArgument<Int>(0) + 1
                if (next < count) next else C.INDEX_UNSET
            }
        whenever(controller.currentTimeline).thenReturn(timeline)
        names.forEachIndexed { index, name ->
            val item = MediaItem.Builder()
                .setMediaId((index + 1).toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setDisplayTitle(name)
                        .setDurationMs((index + 1) * 1_000L)
                        .build()
                )
                .build()
            whenever(controller.getMediaItemAt(index)).thenReturn(item)
        }
    }

    @Test
    fun `test that the queue follows the order the player will play`() = runTest {
        connected()
        queueOf("first.mp4", "second.mp4", "third.mp4")
        whenever(controller.currentMediaItemIndex).thenReturn(1)

        timelineChanged()

        underTest.playerState.test {
            val state = awaitItem()
            assertThat(state.queueItems.map { it.name })
                .containsExactly("first.mp4", "second.mp4", "third.mp4").inOrder()
            assertThat(state.queueItems.map { it.playerIndex.value }).containsExactly(0, 1, 2)
                .inOrder()
            assertThat(state.queueItems.map { it.handle }).containsExactly(1L, 2L, 3L).inOrder()
            assertThat(state.queueItems.map { it.durationMs })
                .containsExactly(1_000L, 2_000L, 3_000L).inOrder()
            assertThat(state.currentQueueIndex).isEqualTo(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun timelineChanged() = underTest.playerListener.onTimelineChanged(
        mock(),
        Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED,
    )

    /** Makes the timeline that [queueOf] built walk in [order] while shuffle is on. */
    private fun shuffledAs(vararg order: Int) {
        val timeline = controller.currentTimeline
        whenever(timeline.getFirstWindowIndex(true)).thenReturn(order.first())
        whenever(timeline.getNextWindowIndex(any(), eq(Player.REPEAT_MODE_OFF), eq(true)))
            .thenAnswer { invocation ->
                order.getOrElse(order.indexOf(invocation.getArgument<Int>(0)) + 1) { C.INDEX_UNSET }
            }
        whenever(controller.shuffleModeEnabled).thenReturn(true)
    }

    @ParameterizedTest(name = "enabled {0}")
    @ValueSource(booleans = [true, false])
    fun `test that setShuffleEnabled sets the shuffle mode of the player`(enabled: Boolean) =
        runTest {
            connected()

            underTest.setShuffleEnabled(enabled)

            verify(controller).shuffleModeEnabled = enabled
        }

    @Test
    fun `test that setShuffleEnabled does nothing after release`() = runTest {
        connected()
        underTest.release()

        underTest.setShuffleEnabled(true)

        verify(controller, never()).shuffleModeEnabled = any()
    }

    @Test
    fun `test that the state reports the shuffle mode of the player`() = runTest {
        connected()
        queueOf("first.mp4", "second.mp4", "third.mp4")
        shuffledAs(2, 0, 1)

        // The callback's own argument disagrees, so only a read from the player passes.
        underTest.playerListener.onShuffleModeEnabledChanged(false)

        assertThat(underTest.playerState.first().isShuffleEnabled).isTrue()
    }

    @Test
    fun `test that the state reports the shuffle mode of the player it connects to`() = runTest {
        queueOf("first.mp4", "second.mp4", "third.mp4")
        shuffledAs(2, 0, 1)

        connected()

        assertThat(underTest.playerState.first().isShuffleEnabled).isTrue()
    }

    @Test
    fun `test that a media item transition finds the playing row in the shuffled order`() =
        runTest {
            connected()
            queueOf("first.mp4", "second.mp4", "third.mp4")
            shuffledAs(2, 0, 1)
            underTest.playerListener.onShuffleModeEnabledChanged(true)
            whenever(controller.currentMediaItemIndex).thenReturn(1)

            underTest.playerListener.onMediaItemTransition(
                controller.getMediaItemAt(1),
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
            )

            assertThat(underTest.playerState.first().currentQueueIndex).isEqualTo(2)
        }

    @Test
    fun `test that the queue returns to the index order when shuffle is switched off`() = runTest {
        connected()
        queueOf("first.mp4", "second.mp4", "third.mp4")
        shuffledAs(2, 0, 1)
        whenever(controller.currentMediaItemIndex).thenReturn(2)
        underTest.playerListener.onShuffleModeEnabledChanged(true)
        whenever(controller.shuffleModeEnabled).thenReturn(false)

        underTest.playerListener.onShuffleModeEnabledChanged(false)

        val state = underTest.playerState.first()
        assertThat(state.queueItems.map { it.playerIndex.value }).containsExactly(0, 1, 2).inOrder()
        assertThat(state.currentQueueIndex).isEqualTo(2)
    }

    @Test
    fun `test that a timeline change keeps the shuffled order while shuffle is on`() = runTest {
        connected()
        queueOf("first.mp4", "second.mp4", "third.mp4")
        shuffledAs(1, 2, 0)
        whenever(controller.currentMediaItemIndex).thenReturn(0)

        timelineChanged()

        val state = underTest.playerState.first()
        assertThat(state.queueItems.map { it.name })
            .containsExactly("second.mp4", "third.mp4", "first.mp4").inOrder()
        assertThat(state.currentQueueIndex).isEqualTo(2)
    }

    @Test
    fun `test that the queue follows the shuffled order when shuffle is switched on`() = runTest {
        connected()
        queueOf("first.mp4", "second.mp4", "third.mp4")
        shuffledAs(2, 0, 1)
        whenever(controller.currentMediaItemIndex).thenReturn(0)

        underTest.playerListener.onShuffleModeEnabledChanged(true)

        underTest.playerState.test {
            val state = awaitItem()
            assertThat(state.queueItems.map { it.playerIndex.value })
                .containsExactly(2, 0, 1).inOrder()
            assertThat(state.currentQueueIndex).isEqualTo(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that a media item transition moves the playing row and keeps the queue`() = runTest {
        connected()
        queueOf("first.mp4", "second.mp4", "third.mp4")
        timelineChanged()
        val before = underTest.playerState.first().queueItems
        whenever(controller.currentMediaItemIndex).thenReturn(2)

        underTest.playerListener.onMediaItemTransition(
            controller.getMediaItemAt(2),
            Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
        )

        val state = underTest.playerState.first()
        assertThat(state.currentQueueIndex).isEqualTo(2)
        assertThat(state.queueItems).isSameInstanceAs(before)
    }

    @Test
    fun `test that the queue empties when the timeline does`() = runTest {
        connected()
        queueOf("first.mp4", "second.mp4")
        whenever(controller.currentMediaItemIndex).thenReturn(1)
        timelineChanged()
        queueOf()
        whenever(controller.currentMediaItemIndex).thenReturn(0)

        timelineChanged()

        val state = underTest.playerState.first()
        assertThat(state.queueItems).isEmpty()
        assertThat(state.currentQueueIndex).isEqualTo(0)
    }

    @Test
    fun `test that a queue item without metadata or a node handle has no name, handle or duration`() =
        runTest {
            connected()
            queueOf("only.mp4")
            whenever(controller.getMediaItemAt(0))
                .thenReturn(MediaItem.Builder().setMediaId("external:content://video").build())

            timelineChanged()

            val item = underTest.playerState.first().queueItems.single()
            assertThat(item.name).isNull()
            assertThat(item.handle).isNull()
            assertThat(item.durationMs).isNull()
        }

    @Test
    fun `test that the queue is read when the controller connects`() = runTest {
        // Media3 replays no callbacks to a listener it has just been given, so a player that
        // already holds a queue would otherwise reach a connected screen as an empty one.
        queueOf("only.mp4")

        connected()

        underTest.playerState.test {
            assertThat(awaitItem().queueItems.map { it.name }).containsExactly("only.mp4")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that seekToItem plays the item at the player index`() = runTest {
        connected()
        queueOf("first.mp4", "second.mp4")
        whenever(controller.mediaItemCount).thenReturn(2)

        underTest.seekToItem(PlayerIndex(1))

        verify(controller).seekTo(1, 0L)
    }

    @Test
    fun `test that seekToItem ignores an index the player does not hold`() = runTest {
        connected()
        queueOf("only.mp4")
        whenever(controller.mediaItemCount).thenReturn(1)

        underTest.seekToItem(PlayerIndex(3))

        verify(controller, never()).seekTo(any<Int>(), any())
    }

    @Test
    fun `test that removeItems removes the items from the highest index down`() = runTest {
        connected()
        whenever(controller.mediaItemCount).thenReturn(4)
        whenever(controller.currentMediaItemIndex).thenReturn(0)

        underTest.removeItems(setOf(PlayerIndex(1), PlayerIndex(3)))

        inOrder(controller) {
            verify(controller).removeMediaItems(3, 4)
            verify(controller).removeMediaItems(1, 2)
        }
        verify(controller, times(2)).removeMediaItems(any(), any())
    }

    @Test
    fun `test that removeItems removes neighbouring items in one call`() = runTest {
        connected()
        whenever(controller.mediaItemCount).thenReturn(5)
        whenever(controller.currentMediaItemIndex).thenReturn(0)

        underTest.removeItems(setOf(PlayerIndex(2), PlayerIndex(4), PlayerIndex(3), PlayerIndex(1)))

        verify(controller).removeMediaItems(1, 5)
        verify(controller, times(1)).removeMediaItems(any(), any())
    }

    @Test
    fun `test that removeItems removes each run of neighbouring items in its own call`() = runTest {
        connected()
        whenever(controller.mediaItemCount).thenReturn(6)
        whenever(controller.currentMediaItemIndex).thenReturn(5)

        underTest.removeItems(setOf(PlayerIndex(0), PlayerIndex(1), PlayerIndex(3), PlayerIndex(4)))

        inOrder(controller) {
            verify(controller).removeMediaItems(3, 5)
            verify(controller).removeMediaItems(0, 2)
        }
        verify(controller, times(2)).removeMediaItems(any(), any())
    }

    @Test
    fun `test that removeItems keeps the item that is playing`() = runTest {
        connected()
        whenever(controller.mediaItemCount).thenReturn(3)
        whenever(controller.currentMediaItemIndex).thenReturn(1)

        underTest.removeItems(setOf(PlayerIndex(0), PlayerIndex(1), PlayerIndex(2)))

        inOrder(controller) {
            verify(controller).removeMediaItems(2, 3)
            verify(controller).removeMediaItems(0, 1)
        }
        verify(controller, times(2)).removeMediaItems(any(), any())
    }

    @Test
    fun `test that removeItems ignores an index the player does not hold`() = runTest {
        connected()
        whenever(controller.mediaItemCount).thenReturn(3)
        whenever(controller.currentMediaItemIndex).thenReturn(0)

        underTest.removeItems(setOf(PlayerIndex(-1), PlayerIndex(1), PlayerIndex(5)))

        verify(controller).removeMediaItems(1, 2)
        verify(controller, times(1)).removeMediaItems(any(), any())
    }

    @Test
    fun `test that removeItems does nothing for an empty set`() = runTest {
        connected()
        whenever(controller.mediaItemCount).thenReturn(2)
        whenever(controller.currentMediaItemIndex).thenReturn(0)

        underTest.removeItems(emptySet())

        verify(controller, never()).removeMediaItems(any(), any())
    }

    @Test
    fun `test that removeItems does nothing before the controller connects`() = runTest {
        underTest.removeItems(setOf(PlayerIndex(1)))
        connected()

        verify(controller, never()).removeMediaItems(any(), any())
    }

    @Test
    fun `test that removeItems does nothing after release`() = runTest {
        connected()
        underTest.release()

        underTest.removeItems(setOf(PlayerIndex(1)))

        verify(controller, never()).removeMediaItems(any(), any())
    }

    @Test
    fun `test that moveItem moves the item in the player`() = runTest {
        connected()
        whenever(controller.mediaItemCount).thenReturn(4)

        underTest.moveItem(PlayerIndex(1), PlayerIndex(3))

        verify(controller).moveMediaItem(1, 3)
    }

    @ParameterizedTest(name = "from {0} to {1}")
    @CsvSource("-1, 2", "4, 2", "1, -1", "1, 4", "2, 2")
    fun `test that moveItem ignores an index the player does not hold and a move to the same index`(
        from: Int,
        to: Int,
    ) = runTest {
        connected()
        whenever(controller.mediaItemCount).thenReturn(4)

        underTest.moveItem(PlayerIndex(from), PlayerIndex(to))

        verify(controller, never()).moveMediaItem(any(), any())
    }

    @Test
    fun `test that moveItem does nothing before the controller connects`() = runTest {
        underTest.moveItem(PlayerIndex(1), PlayerIndex(2))
        connected()

        verify(controller, never()).moveMediaItem(any(), any())
    }

    @Test
    fun `test that moveItem does nothing after release`() = runTest {
        connected()
        underTest.release()

        underTest.moveItem(PlayerIndex(1), PlayerIndex(2))

        verify(controller, never()).moveMediaItem(any(), any())
    }

    private fun playbackStates(): Stream<Arguments> = Stream.of(
        Arguments.of(Player.STATE_BUFFERING, true, false, false),
        Arguments.of(Player.STATE_ENDED, false, true, false),
        Arguments.of(Player.STATE_READY, false, false, true),
        Arguments.of(Player.STATE_IDLE, false, false, false),
    )
}
