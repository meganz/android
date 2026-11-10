package mega.privacy.android.app.sslverification.initialiser

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.sslverification.SSLErrorDialog
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.usecase.network.MonitorSecureConnectionStateUseCase
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogEvent
import mega.privacy.android.navigation.contract.queue.dialog.AppDialogsEventQueue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class SSLErrorMonitorInitialiserTest {
    private lateinit var underTest: SSLErrorMonitorInitialiser

    private val monitorSecureConnectionStateUseCase = mock<MonitorSecureConnectionStateUseCase>()
    private val appDialogsEventQueue = mock<AppDialogsEventQueue>()
    private val secureConnectionState =
        MutableStateFlow<SecureConnectionState>(SecureConnectionState.Verified)

    @BeforeEach
    fun setUp() {
        reset(monitorSecureConnectionStateUseCase, appDialogsEventQueue)
        secureConnectionState.value = SecureConnectionState.Verified
        whenever(monitorSecureConnectionStateUseCase()).thenReturn(secureConnectionState)
        underTest = SSLErrorMonitorInitialiser(
            monitorSecureConnectionStateUseCase = monitorSecureConnectionStateUseCase,
            appDialogEventQueue = appDialogsEventQueue,
        )
    }

    @Test
    fun `test that invoke does not emit the dialog when the secure connection is verified`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { underTest() }

            verify(appDialogsEventQueue, never()).emit(any(), any())
            job.cancel()
        }

    @Test
    fun `test that invoke emits the dialog when the secure connection fails`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { underTest() }

            secureConnectionState.value = SecureConnectionState.FailedUnacknowledged

            verifyDialogEmitted(times = 1)
            job.cancel()
        }

    @Test
    fun `test that invoke does not emit the dialog again when the failure is acknowledged`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { underTest() }

            secureConnectionState.value = SecureConnectionState.FailedUnacknowledged
            secureConnectionState.value = SecureConnectionState.FailedAcknowledged

            verifyDialogEmitted(times = 1)
            job.cancel()
        }

    @Test
    fun `test that invoke emits the dialog again when a new failure follows a recovery`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { underTest() }

            secureConnectionState.value = SecureConnectionState.FailedUnacknowledged
            secureConnectionState.value = SecureConnectionState.FailedAcknowledged
            secureConnectionState.value = SecureConnectionState.Verified
            secureConnectionState.value = SecureConnectionState.FailedUnacknowledged

            verifyDialogEmitted(times = 2)
            job.cancel()
        }

    @Test
    fun `test that invoke emits the dialog when the failure is unacknowledged at start`() =
        runTest(UnconfinedTestDispatcher()) {
            secureConnectionState.value = SecureConnectionState.FailedUnacknowledged

            val job = launch { underTest() }

            verifyDialogEmitted(times = 1)
            job.cancel()
        }

    @Test
    fun `test that invoke does not emit the dialog when the failure is acknowledged at start`() =
        runTest(UnconfinedTestDispatcher()) {
            secureConnectionState.value = SecureConnectionState.FailedAcknowledged

            val job = launch { underTest() }

            verify(appDialogsEventQueue, never()).emit(any(), any())
            job.cancel()
        }

    private suspend fun verifyDialogEmitted(times: Int) {
        verify(appDialogsEventQueue, times(times)).emit(
            argThat<AppDialogEvent> { event -> event.dialogDestination == SSLErrorDialog },
            any()
        )
    }
}
