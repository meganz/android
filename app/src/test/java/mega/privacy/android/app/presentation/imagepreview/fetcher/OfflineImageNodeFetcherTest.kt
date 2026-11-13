package mega.privacy.android.app.presentation.imagepreview.fetcher

import android.os.Bundle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.usecase.GetOfflineNodesByParentIdUseCase
import mega.privacy.android.domain.usecase.MonitorOfflineImageNodesUseCase
import org.junit.jupiter.api.BeforeAll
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
class OfflineImageNodeFetcherTest {
    private lateinit var underTest: OfflineImageNodeFetcher

    private val monitorOfflineImageNodesUseCase = mock<MonitorOfflineImageNodesUseCase>()
    private val getOfflineNodesByParentIdUseCase = mock<GetOfflineNodesByParentIdUseCase>()

    private val imageA = imageNode(handle = 1L, name = "a.jpg")
    private val imageB = imageNode(handle = 2L, name = "B.jpg")
    private val imageC = imageNode(handle = 3L, name = "c.jpg")

    @BeforeAll
    fun setUp() {
        underTest = OfflineImageNodeFetcher(
            monitorOfflineNodesUseCase = monitorOfflineImageNodesUseCase,
            getOfflineNodesByParentIdUseCase = getOfflineNodesByParentIdUseCase,
            defaultDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorOfflineImageNodesUseCase, getOfflineNodesByParentIdUseCase)
        whenever(monitorOfflineImageNodesUseCase(PATH)).thenReturn(
            flowOf(listOf(imageB, imageC, imageA))
        )
    }

    @Test
    fun `test that monitorImageNodes uses the order of the parent folder when a parent id is passed`() =
        runTest {
            val folderNodes = listOf(offlineInfo("3"), offlineInfo("1"), offlineInfo("2"))
            whenever(getOfflineNodesByParentIdUseCase(PARENT_ID)).thenReturn(folderNodes)

            underTest.monitorImageNodes(bundle(parentId = PARENT_ID)).test {
                assertThat(awaitItem()).containsExactly(imageC, imageA, imageB).inOrder()
                awaitComplete()
            }
        }

    @Test
    fun `test that monitorImageNodes puts images that the folder does not list last by name when a parent id is passed`() =
        runTest {
            val folderNodes = listOf(offlineInfo("2"))
            whenever(getOfflineNodesByParentIdUseCase(PARENT_ID)).thenReturn(folderNodes)

            underTest.monitorImageNodes(bundle(parentId = PARENT_ID)).test {
                assertThat(awaitItem()).containsExactly(imageB, imageA, imageC).inOrder()
                awaitComplete()
            }
        }

    @Test
    fun `test that monitorImageNodes sorts by name when the parent folder cannot be read`() =
        runTest {
            whenever(getOfflineNodesByParentIdUseCase(PARENT_ID)).thenThrow(RuntimeException())

            underTest.monitorImageNodes(bundle(parentId = PARENT_ID)).test {
                assertThat(awaitItem()).containsExactly(imageA, imageB, imageC).inOrder()
                awaitComplete()
            }
        }

    @Test
    fun `test that monitorImageNodes sorts by name when no parent id is passed`() = runTest {
        underTest.monitorImageNodes(bundle(parentId = null)).test {
            assertThat(awaitItem()).containsExactly(imageA, imageB, imageC).inOrder()
            awaitComplete()
        }
        verify(getOfflineNodesByParentIdUseCase, never()).invoke(any(), any())
    }

    private fun bundle(parentId: Int?) = mock<Bundle> {
        on { getString(OfflineImageNodeFetcher.PATH, "") } doReturn PATH
        on { containsKey(OfflineImageNodeFetcher.PARENT_ID) } doReturn (parentId != null)
        on { getInt(OfflineImageNodeFetcher.PARENT_ID) } doReturn (parentId ?: 0)
    }

    private fun imageNode(handle: Long, name: String) = mock<ImageNode> {
        on { id } doReturn NodeId(handle)
        on { this.name } doReturn name
    }

    private fun offlineInfo(handle: String) = mock<OfflineFileInformation> {
        on { this.handle } doReturn handle
    }

    private companion object {
        const val PATH = "/folder/"
        const val PARENT_ID = 7
    }
}
