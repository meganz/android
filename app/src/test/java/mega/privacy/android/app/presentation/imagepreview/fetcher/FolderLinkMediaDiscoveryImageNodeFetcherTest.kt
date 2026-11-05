package mega.privacy.android.app.presentation.imagepreview.fetcher

import android.os.Bundle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.usecase.photos.MonitorFolderLinkMediaDiscoveryNodesUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FolderLinkMediaDiscoveryImageNodeFetcherTest {
    private lateinit var underTest: FolderLinkMediaDiscoveryImageNodeFetcher

    private val monitorFolderLinkMediaDiscoveryNodesUseCase =
        mock<MonitorFolderLinkMediaDiscoveryNodesUseCase>()

    private val first = createImageNode(1L)
    private val second = createImageNode(2L)
    private val third = createImageNode(3L)

    @BeforeAll
    fun setUp() {
        underTest = FolderLinkMediaDiscoveryImageNodeFetcher(
            monitorFolderLinkMediaDiscoveryNodesUseCase = monitorFolderLinkMediaDiscoveryNodesUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorFolderLinkMediaDiscoveryNodesUseCase)
        whenever(
            monitorFolderLinkMediaDiscoveryNodesUseCase(
                parentId = NodeId(PARENT_ID),
                recursive = true,
            )
        ).thenReturn(flowOf(listOf(first, second, third)))
    }

    @Test
    fun `test that monitorImageNodes emits all nodes when node ids are not set`() = runTest {
        underTest.monitorImageNodes(createBundle(nodeIds = null, isOrderPreserved = false)).test {
            assertThat(awaitItem()).containsExactly(first, second, third).inOrder()
            awaitComplete()
        }
    }

    @Test
    fun `test that monitorImageNodes emits only the given nodes when node ids are set`() =
        runTest {
            underTest.monitorImageNodes(
                createBundle(nodeIds = listOf(3L, 1L), isOrderPreserved = false)
            ).test {
                assertThat(awaitItem()).containsExactly(first, third).inOrder()
                awaitComplete()
            }
        }

    @Test
    fun `test that monitorImageNodes keeps the order of the node ids when preserve order is set`() =
        runTest {
            underTest.monitorImageNodes(
                createBundle(nodeIds = listOf(3L, 1L, 2L), isOrderPreserved = true)
            ).test {
                assertThat(awaitItem()).containsExactly(third, first, second).inOrder()
                awaitComplete()
            }
        }

    private fun createBundle(nodeIds: List<Long>?, isOrderPreserved: Boolean) = mock<Bundle> {
        on { getLong(FolderLinkMediaDiscoveryImageNodeFetcher.PARENT_ID) } doReturn PARENT_ID
        on {
            getLongArray(FolderLinkMediaDiscoveryImageNodeFetcher.NODE_IDS)
        } doReturn nodeIds?.toLongArray()
        on {
            getBoolean(FolderLinkMediaDiscoveryImageNodeFetcher.PRESERVE_ORDER, false)
        } doReturn isOrderPreserved
    }

    private fun createImageNode(id: Long) = mock<ImageNode> {
        on { this.id } doReturn NodeId(id)
    }

    companion object {
        private const val PARENT_ID = 100L
    }
}
