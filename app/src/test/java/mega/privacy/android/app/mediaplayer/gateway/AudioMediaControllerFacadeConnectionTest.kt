package mega.privacy.android.app.mediaplayer.gateway

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import mega.privacy.android.app.mediaplayer.service.AudioPlayerService
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * Covers when the gateway binds [AudioPlayerService].
 *
 * Media3 binds the session service with `BIND_AUTO_CREATE`, so a binding is what creates the
 * service. These run under Robolectric because the bind is not observable with a mocked context:
 * the android.jar stubs throw before anything records the attempt.
 */
@RunWith(RobolectricTestRunner::class)
internal class AudioMediaControllerFacadeConnectionTest {

    private val application = ApplicationProvider.getApplicationContext<Application>()

    @After
    fun tearDown() {
        AudioPlayerService.isRunning = false
    }

    @Test
    fun `test that the service is not bound when the audio player service is not running`() {
        AudioPlayerService.isRunning = false

        createFacade()

        assertThat(shadowOf(application).boundServiceConnections).isEmpty()
    }

    @Test
    fun `test that the service is bound when the audio player service is running`() {
        AudioPlayerService.isRunning = true

        createFacade()

        assertThat(shadowOf(application).boundServiceConnections).isNotEmpty()
    }

    @Test
    fun `test that starting a session binds the service although none was running before`() {
        AudioPlayerService.isRunning = false
        val underTest = createFacade()

        // Any extra will do, so the key is deliberately meaningless. startService() returns early
        // without one, which would make this pass for the wrong reason.
        underTest.startService(Intent().putExtra("any", 1L))

        assertThat(shadowOf(application).boundServiceConnections).isNotEmpty()
    }

    @Test
    fun `test that a new session binds the service again after a disconnect released it`() {
        AudioPlayerService.isRunning = true
        val underTest = createFacade()
        underTest.releaseController()
        val bindsBefore = shadowOf(application).boundServiceConnections.size

        try {
            underTest.reconnectIfDisconnected()

            assertThat(shadowOf(application).boundServiceConnections.size)
                .isGreaterThan(bindsBefore)
        } finally {
            underTest.releaseController()
        }
    }

    // The bind is recorded while the facade is constructed. The main looper is deliberately left
    // alone afterwards: idling it delivers Robolectric's onServiceConnected, which carries no
    // component name and makes Media3 throw.
    private fun createFacade(): AudioMediaControllerFacade =
        AudioMediaControllerFacade(
            context = application,
            mainDispatcher = Dispatchers.Unconfined,
            mediaHandleStore = mock(),
            audioQueueItemFactory = mock(),
        )
}
