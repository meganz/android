package mega.privacy.android.core.nodecomponents.action.clickhandler

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveBackupFolderMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopBackupMenuAction
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.usecase.backup.IsDeconfiguredBackupFolderUseCase
import mega.privacy.android.shared.nodes.dialog.stopbackup.StopBackupDialogNavKey
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RemoveBackupFolderActionClickHandlerTest {

    private val isDeconfiguredBackupFolderUseCase = mock<IsDeconfiguredBackupFolderUseCase>()
    private val viewModel = mock<NodeOptionsActionViewModel>()
    private val underTest = RemoveBackupFolderActionClickHandler(isDeconfiguredBackupFolderUseCase)
    private val nodeId = NodeId(1L)
    private val node = mock<TypedFolderNode> {
        on { id } doReturn nodeId
        on { name } doReturn "bkp-Photos"
    }

    @BeforeEach
    fun resetMocks() {
        reset(isDeconfiguredBackupFolderUseCase, viewModel)
    }

    @Test
    fun `test that canHandle returns true only for the remove backup folder action`() {
        assertThat(underTest.canHandle(RemoveBackupFolderMenuAction())).isTrue()
        assertThat(underTest.canHandle(StopBackupMenuAction())).isFalse()
    }

    @Test
    fun `test that handle opens the stop backup dialog with no sync when no backup uses the folder`() =
        runTest {
            whenever(isDeconfiguredBackupFolderUseCase(node)).thenReturn(true)

            underTest.handle(RemoveBackupFolderMenuAction(), node, provider())

            verify(viewModel).navigateWithNavKey(
                StopBackupDialogNavKey(syncId = null, rootNodeId = nodeId, folderName = "bkp-Photos")
            )
            verify(viewModel, never()).dismiss()
        }

    @Test
    fun `test that handle dismisses the sheet when a backup uses the folder`() = runTest {
        whenever(isDeconfiguredBackupFolderUseCase(node)).thenReturn(false)

        underTest.handle(RemoveBackupFolderMenuAction(), node, provider())

        verify(viewModel).dismiss()
        verify(viewModel, never()).navigateWithNavKey(any())
    }

    @Test
    fun `test that handle dismisses the sheet when the check fails`() = runTest {
        whenever(isDeconfiguredBackupFolderUseCase(any())).thenThrow(RuntimeException())

        underTest.handle(RemoveBackupFolderMenuAction(), node, provider())

        verify(viewModel).dismiss()
        verify(viewModel, never()).navigateWithNavKey(any())
    }

    @Test
    fun `test that handle dismisses the sheet when the check does not finish in time`() =
        runTest {
            whenever(isDeconfiguredBackupFolderUseCase(node)) doSuspendableAnswer {
                awaitCancellation()
            }

            underTest.handle(RemoveBackupFolderMenuAction(), node, provider())
            advanceUntilIdle()

            verify(viewModel).dismiss()
            verify(viewModel, never()).navigateWithNavKey(any())
        }

    private fun TestScope.provider() = mock<SingleNodeActionProvider> {
        on { viewModel } doReturn this@RemoveBackupFolderActionClickHandlerTest.viewModel
        on { coroutineScope } doReturn CoroutineScope(UnconfinedTestDispatcher(testScheduler))
    }
}
