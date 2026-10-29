package mega.privacy.android.core.nodecomponents.menu.menuitem.selectionmode

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.menu.menuaction.RestoreMenuAction
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.usecase.node.IsNodeDeletedFromBackupsUseCase
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RestoreSelectionMenuItemTest {

    private val isNodeDeletedFromBackupsUseCase = mock<IsNodeDeletedFromBackupsUseCase>()
    private val underTest = RestoreSelectionMenuItem(
        menuAction = mock<RestoreMenuAction>(),
        isNodeDeletedFromBackupsUseCase = isNodeDeletedFromBackupsUseCase,
    )

    private val restorableNode = mock<TypedFileNode> {
        on { id } doReturn NodeId(1L)
        on { parentId } doReturn NodeId(100L)
        on { restoreId } doReturn NodeId(200L)
    }

    private val nodeWithoutRestoreId = mock<TypedFileNode> {
        on { id } doReturn NodeId(2L)
        on { parentId } doReturn NodeId(100L)
        on { restoreId } doReturn null
    }

    private suspend fun shouldDisplay(
        selectedNodes: List<TypedFileNode>,
        noNodeTakenDown: Boolean = true,
    ) = underTest.shouldDisplay(
        hasNodeAccessPermission = true,
        selectedNodes = selectedNodes,
        canBeMovedToTarget = true,
        noNodeInBackups = true,
        noNodeTakenDown = noNodeTakenDown,
        nodeSourceType = NodeSourceType.RUBBISH_BIN,
    )

    @Test
    fun `test that shouldDisplay returns true when all selected nodes have a restore id`() =
        runTest {
            assertThat(shouldDisplay(listOf(restorableNode))).isTrue()
        }

    @Test
    fun `test that shouldDisplay returns true when a selected node is taken down`() = runTest {
        assertThat(shouldDisplay(listOf(restorableNode), noNodeTakenDown = false)).isTrue()
    }

    @Test
    fun `test that shouldDisplay returns false when no node is selected`() = runTest {
        assertThat(shouldDisplay(emptyList())).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns true when a node without restore id was deleted from backups`() =
        runTest {
            whenever(isNodeDeletedFromBackupsUseCase(NodeId(100L))).thenReturn(true)

            assertThat(shouldDisplay(listOf(nodeWithoutRestoreId))).isTrue()
        }

    @Test
    fun `test that shouldDisplay returns false when a node without restore id was not deleted from backups`() =
        runTest {
            whenever(isNodeDeletedFromBackupsUseCase(NodeId(100L))).thenReturn(false)

            assertThat(shouldDisplay(listOf(nodeWithoutRestoreId))).isFalse()
        }
}
