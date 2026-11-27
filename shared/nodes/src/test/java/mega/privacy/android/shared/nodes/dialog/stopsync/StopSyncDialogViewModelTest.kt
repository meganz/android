package mega.privacy.android.shared.nodes.dialog.stopsync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.sync.StopSyncUseCase
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StopSyncDialogViewModelTest {

    private val stopSyncUseCase = mock<StopSyncUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()

    private val underTest = StopSyncDialogViewModel(
        stopSyncUseCase = stopSyncUseCase,
        snackbarEventQueue = snackbarEventQueue,
        applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
    )

    @BeforeEach
    fun resetMocks() {
        reset(stopSyncUseCase, snackbarEventQueue)
    }

    @Test
    fun `test that stopSync stops the sync and queues the stopped message`() = runTest {
        underTest.stopSync(5L)

        verify(stopSyncUseCase).invoke(5L)
        verify(snackbarEventQueue).queueMessage(sharedR.string.sync_snackbar_message_confirm_sync_stopped)
    }

    @Test
    fun `test that stopSync queues no message when the sync does not stop`() = runTest {
        whenever(stopSyncUseCase(5L)).thenThrow(RuntimeException())

        underTest.stopSync(5L)

        verifyNoInteractions(snackbarEventQueue)
    }
}
