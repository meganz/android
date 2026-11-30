package mega.privacy.android.core.nodecomponents.action.clickhandler

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeSyncMenuAction
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.usecase.sync.ResumeSyncByNodeUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResumeSyncActionClickHandlerTest {

    private val resumeSyncByNodeUseCase = mock<ResumeSyncByNodeUseCase>()
    private val viewModel = mock<NodeOptionsActionViewModel>()
    private val underTest = ResumeSyncActionClickHandler(resumeSyncByNodeUseCase)
    private val nodeId = NodeId(1L)
    private val node = mock<TypedFolderNode> { on { id } doReturn nodeId }

    @BeforeEach
    fun resetMocks() {
        reset(resumeSyncByNodeUseCase, viewModel)
    }

    @Test
    fun `test that canHandle returns true only for the resume sync and resume backup actions`() {
        assertThat(underTest.canHandle(ResumeSyncMenuAction())).isTrue()
        assertThat(underTest.canHandle(ResumeBackupMenuAction())).isTrue()
        assertThat(underTest.canHandle(PauseSyncMenuAction())).isFalse()
    }

    @Test
    fun `test that handle resumes the sync of the node and dismisses the sheet`() = runTest {
        whenever(resumeSyncByNodeUseCase(nodeId)).thenReturn(true)

        underTest.handle(ResumeSyncMenuAction(), node, provider())

        verify(resumeSyncByNodeUseCase).invoke(nodeId)
        verify(viewModel).dismiss()
    }

    @Test
    fun `test that handle dismisses the sheet when the resume fails`() = runTest {
        whenever(resumeSyncByNodeUseCase(any())).thenThrow(RuntimeException())

        underTest.handle(ResumeSyncMenuAction(), node, provider())

        verify(viewModel).dismiss()
    }

    private fun TestScope.provider() = mock<SingleNodeActionProvider> {
        on { viewModel } doReturn this@ResumeSyncActionClickHandlerTest.viewModel
        on { coroutineScope } doReturn CoroutineScope(UnconfinedTestDispatcher(testScheduler))
    }
}
