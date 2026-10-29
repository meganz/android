package mega.privacy.android.data.facade.call

import android.os.PowerManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ProximityScreenOffFacadeTest {

    private lateinit var underTest: ProximityScreenOffFacade

    private val powerManager = mock<PowerManager>()
    private val wakeLock = mock<PowerManager.WakeLock>()

    @BeforeEach
    fun setUp() {
        reset(powerManager, wakeLock)
        whenever(powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK))
            .thenReturn(true)
        whenever(powerManager.newWakeLock(any(), anyOrNull())).thenReturn(wakeLock)
        underTest = ProximityScreenOffFacade(powerManager = powerManager)
    }

    @Test
    fun `test that keepScreenOffWhileNear holds the wake lock until the coroutine is cancelled`() =
        runTest {
            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                underTest.keepScreenOffWhileNear()
            }

            verify(powerManager).newWakeLock(
                PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                "MEGA:ProximityScreenOff",
            )
            verify(wakeLock).acquire()
            verify(wakeLock, never()).release(any())

            job.cancel()

            inOrder(wakeLock) {
                verify(wakeLock).acquire()
                verify(wakeLock).release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
            }
        }

    @Test
    fun `test that keepScreenOffWhileNear does not create a wake lock when the level is not supported`() =
        runTest {
            whenever(
                powerManager.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)
            ).thenReturn(false)

            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                underTest.keepScreenOffWhileNear()
            }
            job.cancel()

            verify(powerManager, never()).newWakeLock(any(), anyOrNull())
        }
}
