package mega.privacy.android.app.mediaplayer.gateway

import android.content.Context
import android.os.Bundle
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import com.google.common.truth.Truth.assertThat
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import mega.privacy.android.app.mediaplayer.service.VideoPlayerService
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner

/**
 * Covers how the facade asks `VideoPlayerService` to prepare a launch.
 *
 * Separate from [VideoMediaControllerFacadeTest], and under Robolectric with JUnit4 rather than
 * the project's usual JUnit5: `SessionCommand` rejects a null `Bundle`, and `Bundle.EMPTY` reads
 * as null against the android.jar stubs the other class runs on. Robolectric ships a runner, not
 * a Jupiter extension, and this repository carries no extension dependency.
 */
@RunWith(RobolectricTestRunner::class)
internal class VideoMediaControllerFacadePrepareLaunchTest {

    private val context = mock<Context>()
    private val controller = mock<MediaController>()
    private lateinit var underTest: VideoMediaControllerFacade

    @Before
    fun setUp() {
        underTest = VideoMediaControllerFacade(
            context = context,
            mainDispatcher = StandardTestDispatcher(TestCoroutineScheduler()),
        )
        // A real controller always has one; an unstubbed mock answers null, and reading the
        // queue on connection would then fail every test in this class.
        whenever(controller.currentTimeline).thenReturn(Timeline.EMPTY)
    }

    @After
    fun tearDown() {
        if (::underTest.isInitialized) underTest.release()
    }

    /**
     * A session connection cannot be established in a JVM test, so the controller is installed
     * through the same path a real connection takes.
     */
    private fun connected(future: ListenableFuture<MediaController> = mock()) {
        underTest.controllerFuture = future
        underTest.onControllerConnected(future, controller)
    }

    @Test
    fun `test that prepareLaunch sends the prepare command to the service`() {
        connected()

        underTest.prepareLaunch(LAUNCH_ID)

        val command = argumentCaptor<SessionCommand>()
        val args = argumentCaptor<Bundle>()
        verify(controller).sendCustomCommand(command.capture(), args.capture())
        assertThat(command.firstValue.customAction)
            .isEqualTo(VideoPlayerService.COMMAND_PREPARE_LAUNCH)
        assertThat(args.firstValue.getString(VideoPlayerService.KEY_LAUNCH_ID))
            .isEqualTo(LAUNCH_ID)
    }

    @Test
    fun `test that prepareLaunch before the connection is held until it arrives`() {
        // The owner asks as soon as it resolves its launch, which is normally before the
        // controller is up. Dropping it there would leave the screen on black for good.
        underTest.prepareLaunch(LAUNCH_ID)
        verify(controller, never()).sendCustomCommand(any(), any())

        connected()

        val args = argumentCaptor<Bundle>()
        verify(controller).sendCustomCommand(any(), args.capture())
        assertThat(args.firstValue.getString(VideoPlayerService.KEY_LAUNCH_ID)).isEqualTo(LAUNCH_ID)
    }

    @Test
    fun `test that a held prepareLaunch is not sent again on a later connection`() {
        underTest.prepareLaunch(LAUNCH_ID)
        connected()
        clearInvocations(controller)

        connected()

        // Asking twice would have the service rebuild the queue and restart the video.
        verify(controller, never()).sendCustomCommand(any(), any())
    }

    @Test
    fun `test that prepareLaunch is dropped after release`() {
        connected()
        underTest.release()
        clearInvocations(controller)

        underTest.prepareLaunch(LAUNCH_ID)

        verify(controller, never()).sendCustomCommand(any(), any())
    }

    @Test
    fun `test that a failed connection drops the held launch`() {
        val future = mock<ListenableFuture<MediaController>>()
        underTest.controllerFuture = future
        underTest.prepareLaunch(LAUNCH_ID)

        underTest.onControllerConnectionFailed(future, RuntimeException("service unreachable"))
        underTest.onControllerConnected(future, controller)

        // The owner has already been told the player is unavailable; replaying the launch onto a
        // connection it was never told about would start a video the screen has given up on.
        verify(controller, never()).sendCustomCommand(any(), any())
    }

    private companion object {
        const val LAUNCH_ID = "launch-id"
    }
}
