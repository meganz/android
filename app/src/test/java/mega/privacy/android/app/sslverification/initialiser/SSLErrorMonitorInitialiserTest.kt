package mega.privacy.android.app.sslverification.initialiser

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.sslverification.SSLErrorDialog
import mega.privacy.android.domain.usecase.network.MonitorSecureConnectionUnavailableUseCase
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

    private val monitorSecureConnectionUnavailableUseCase =
        mock<MonitorSecureConnectionUnavailableUseCase>()
    private val appDialogsEventQueue = mock<AppDialogsEventQueue>()
    private val secureConnectionUnavailable = MutableStateFlow(false)

    @BeforeEach
    fun setUp() {
        reset(monitorSecureConnectionUnavailableUseCase, appDialogsEventQueue)
        secureConnectionUnavailable.value = false
        whenever(monitorSecureConnectionUnavailableUseCase()).thenReturn(secureConnectionUnavailable)
        underTest = SSLErrorMonitorInitialiser(
            monitorSecureConnectionUnavailableUseCase = monitorSecureConnectionUnavailableUseCase,
            appDialogEventQueue = appDialogsEventQueue,
        )
    }

    @Test
    fun `test that invoke does not emit the dialog when the secure connection is available`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { underTest() }

            verify(appDialogsEventQueue, never()).emit(any(), any())
            job.cancel()
        }

    @Test
    fun `test that invoke emits the dialog when the secure connection becomes unavailable`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { underTest() }

            secureConnectionUnavailable.value = true

            verifyDialogEmitted(times = 1)
            job.cancel()
        }

    @Test
    fun `test that invoke emits the dialog once when the state stays unavailable`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { underTest() }

            secureConnectionUnavailable.value = true
            secureConnectionUnavailable.value = true

            verifyDialogEmitted(times = 1)
            job.cancel()
        }

    @Test
    fun `test that invoke emits the dialog again when a new failure follows a recovery`() =
        runTest(UnconfinedTestDispatcher()) {
            val job = launch { underTest() }

            secureConnectionUnavailable.value = true
            secureConnectionUnavailable.value = false
            secureConnectionUnavailable.value = true

            verifyDialogEmitted(times = 2)
            job.cancel()
        }

    @Test
    fun `test that invoke emits the dialog when the state is already unavailable at start`() =
        runTest(UnconfinedTestDispatcher()) {
            secureConnectionUnavailable.value = true

            val job = launch { underTest() }

            verifyDialogEmitted(times = 1)
            job.cancel()
        }

    private suspend fun verifyDialogEmitted(times: Int) {
        verify(appDialogsEventQueue, times(times)).emit(
            argThat<AppDialogEvent> { event -> event.dialogDestination == SSLErrorDialog },
            any()
        )
    }
}
