package mega.privacy.android.core.nodecomponents.action.clickhandler

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopSyncMenuAction
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.sync.NodeSync
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.domain.usecase.sync.GetSyncByRootNodeUseCase
import mega.privacy.android.shared.nodes.dialog.stopsync.StopSyncDialogNavKey
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StopSyncActionClickHandlerTest {

    private val getSyncByRootNodeUseCase = mock<GetSyncByRootNodeUseCase>()
    private val viewModel = mock<NodeOptionsActionViewModel>()
    private val underTest = StopSyncActionClickHandler(getSyncByRootNodeUseCase)
    private val nodeId = NodeId(1L)
    private val node = mock<TypedFolderNode> { on { id } doReturn nodeId }

    @BeforeEach
    fun resetMocks() {
        reset(getSyncByRootNodeUseCase, viewModel)
    }

    @Test
    fun `test that canHandle returns true only for the stop sync action`() {
        assertThat(underTest.canHandle(StopSyncMenuAction())).isTrue()
        assertThat(underTest.canHandle(StopBackupMenuAction())).isFalse()
    }

    @Test
    fun `test that handle opens the stop sync dialog for the sync of the node`() = runTest {
        whenever(getSyncByRootNodeUseCase(nodeId)).thenReturn(
            NodeSync(
                syncId = 7L,
                type = SyncType.TYPE_TWOWAY,
                isPausedByUser = false,
                canPause = true,
            )
        )

        underTest.handle(StopSyncMenuAction(), node, provider())

        verify(viewModel).navigateWithNavKey(StopSyncDialogNavKey(syncId = 7L))
        verify(viewModel, never()).dismiss()
    }

    @Test
    fun `test that handle dismisses the sheet when no sync is rooted at the node`() = runTest {
        whenever(getSyncByRootNodeUseCase(nodeId)).thenReturn(null)

        underTest.handle(StopSyncMenuAction(), node, provider())

        verify(viewModel).dismiss()
        verify(viewModel, never()).navigateWithNavKey(any())
    }

    @Test
    fun `test that handle dismisses the sheet when reading the sync fails`() = runTest {
        whenever(getSyncByRootNodeUseCase(any())).thenThrow(RuntimeException())

        underTest.handle(StopSyncMenuAction(), node, provider())

        verify(viewModel).dismiss()
        verify(viewModel, never()).navigateWithNavKey(any())
    }

    @Test
    fun `test that handle does not dismiss the sheet when reading the sync is cancelled`() =
        runTest {
            whenever(getSyncByRootNodeUseCase(any())).thenThrow(CancellationException())

            underTest.handle(StopSyncMenuAction(), node, provider())

            verify(viewModel, never()).dismiss()
            verify(viewModel, never()).navigateWithNavKey(any())
        }

    private fun TestScope.provider() = mock<SingleNodeActionProvider> {
        on { viewModel } doReturn this@StopSyncActionClickHandlerTest.viewModel
        on { coroutineScope } doReturn CoroutineScope(UnconfinedTestDispatcher(testScheduler))
    }
}
