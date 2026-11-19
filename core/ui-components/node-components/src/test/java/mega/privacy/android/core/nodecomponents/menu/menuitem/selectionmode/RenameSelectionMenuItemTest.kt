package mega.privacy.android.core.nodecomponents.menu.menuitem.selectionmode

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.nodecomponents.menu.menuaction.RenameMenuAction
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RenameSelectionMenuItemTest {

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    private val underTest = RenameSelectionMenuItem(
        menuAction = mock<RenameMenuAction>(),
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
    )

    @BeforeEach
    fun resetMocks() {
        reset(getFeatureFlagValueUseCase)
    }

    private fun stubBatchRenameFlag(enabled: Boolean) {
        getFeatureFlagValueUseCase.stub {
            onBlocking { invoke(ApiFeatures.BatchRenameNodes) } doReturn enabled
        }
    }

    private val mockFileNode2 = mock<TypedFileNode> {
        on { id } doReturn NodeId(456L)
    }

    private suspend fun shouldDisplayFor(nodes: List<TypedNode>) =
        underTest.shouldDisplay(
            hasNodeAccessPermission = true,
            selectedNodes = nodes,
            canBeMovedToTarget = false,
            noNodeInBackups = true,
            noNodeTakenDown = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE
        )

    private val mockFileNode = mock<TypedFileNode> {
        on { id } doReturn NodeId(123L)
    }

    @Test
    fun `test that shouldDisplay returns true when all conditions are met`() = runTest {
        val result = underTest.shouldDisplay(
            hasNodeAccessPermission = true,
            selectedNodes = listOf(mockFileNode),
            canBeMovedToTarget = false,
            noNodeInBackups = true,
            noNodeTakenDown = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `test that shouldDisplay returns false when hasNodeAccessPermission is false`() = runTest {
        val result = underTest.shouldDisplay(
            hasNodeAccessPermission = false,
            selectedNodes = listOf(mockFileNode),
            canBeMovedToTarget = false,
            noNodeInBackups = true,
            noNodeTakenDown = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when noNodeInBackups is false`() = runTest {
        val result = underTest.shouldDisplay(
            hasNodeAccessPermission = true,
            selectedNodes = listOf(mockFileNode),
            canBeMovedToTarget = false,
            noNodeInBackups = false,
            noNodeTakenDown = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when multiple nodes are selected and batch rename is disabled`() =
        runTest {
            stubBatchRenameFlag(false)

            assertThat(shouldDisplayFor(listOf(mockFileNode, mockFileNode2))).isFalse()
        }

    @Test
    fun `test that shouldDisplay returns true when multiple nodes are selected and batch rename is enabled`() =
        runTest {
            stubBatchRenameFlag(true)

            assertThat(shouldDisplayFor(listOf(mockFileNode, mockFileNode2))).isTrue()
        }

    @Test
    fun `test that shouldDisplay returns false when multiple nodes are selected and the flag cannot be read`() =
        runTest {
            getFeatureFlagValueUseCase.stub {
                onBlocking { invoke(ApiFeatures.BatchRenameNodes) } doThrow RuntimeException()
            }

            assertThat(shouldDisplayFor(listOf(mockFileNode, mockFileNode2))).isFalse()
        }

    @Test
    fun `test that shouldDisplay returns false when no node is selected`() = runTest {
        stubBatchRenameFlag(true)

        assertThat(shouldDisplayFor(emptyList())).isFalse()
    }

    @Test
    fun `test that shouldDisplay returns false when one of multiple nodes is an S4 container`() =
        runTest {
            stubBatchRenameFlag(true)
            val s4ContainerNode = mock<TypedFolderNode> {
                on { id } doReturn NodeId(789L)
                on { isS4Container } doReturn true
            }

            assertThat(shouldDisplayFor(listOf(mockFileNode, s4ContainerNode))).isFalse()
        }

    @Test
    fun `test that shouldDisplay returns false when node is S4 container`() = runTest {
        val s4ContainerNode = mock<TypedFolderNode> {
            on { id } doReturn NodeId(456L)
            on { isS4Container } doReturn true
        }

        val result = underTest.shouldDisplay(
            hasNodeAccessPermission = true,
            selectedNodes = listOf(s4ContainerNode),
            canBeMovedToTarget = false,
            noNodeInBackups = true,
            noNodeTakenDown = true,
            nodeSourceType = NodeSourceType.CLOUD_DRIVE
        )

        assertThat(result).isFalse()
    }
}
