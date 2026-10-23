package mega.privacy.android.core.nodecomponents.shortcut

import android.content.BroadcastReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class FolderShortcutPinnedReceiverTest {
    private val queue = mock<SnackbarEventQueue>()
    private val result = mock<BroadcastReceiver.PendingResult>()

    private fun receiver(scope: CoroutineScope) = FolderShortcutPinnedReceiver().apply {
        applicationScope = scope
        snackbarEventQueue = queue
    }

    @Test
    fun `test that reportPinned queues the confirmation and finishes the broadcast`() = runTest {
        receiver(this).reportPinned(result)
        advanceUntilIdle()
        verify(queue).queueMessage(sharedR.string.add_to_home_screen_success)
        verify(result).finish()
    }

    @Test
    fun `test that reportPinned finishes the broadcast when the queue throws`() = runTest {
        whenever(queue.queueMessage(sharedR.string.add_to_home_screen_success))
            .thenThrow(IllegalStateException("queue failure"))
        receiver(this).reportPinned(result)
        advanceUntilIdle()
        verify(result).finish()
    }

    @Test
    fun `test that reportPinned finishes the broadcast when the queue blocks`() = runTest {
        val blockedQueue = object : SnackbarEventQueue by queue {
            override suspend fun queueMessage(resId: Int, vararg args: Any) {
                awaitCancellation()
            }
        }
        receiver(this).apply { snackbarEventQueue = blockedQueue }.reportPinned(result)
        runCurrent()
        verifyNoInteractions(result)
        advanceUntilIdle()
        verify(result).finish()
    }

    @Test
    fun `test that reportPinned finishes the broadcast when the scope is cancelled`() = runTest {
        val blockedQueue = object : SnackbarEventQueue by queue {
            override suspend fun queueMessage(resId: Int, vararg args: Any) {
                awaitCancellation()
            }
        }
        val job = Job()
        receiver(CoroutineScope(coroutineContext + job)).apply {
            snackbarEventQueue = blockedQueue
        }.reportPinned(result)
        runCurrent()
        verifyNoInteractions(result)
        job.cancel()
        advanceUntilIdle()
        verify(result).finish()
    }

    @Test
    fun `test that reportPinned finishes the broadcast without posting when the scope is already cancelled`() = runTest {
        val job = Job().apply { cancel() }
        receiver(CoroutineScope(coroutineContext + job)).reportPinned(result)
        advanceUntilIdle()
        verifyNoInteractions(queue)
        verify(result).finish()
    }
}
