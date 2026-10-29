package mega.privacy.mobile.home.presentation.home.widget.pinned

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.usecase.home.AddPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.MonitorSortedPinnedHomeItemsUseCase
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
class PinnedItemsViewModelTest {
    private lateinit var underTest: PinnedItemsViewModel

    private val monitorSortedPinnedHomeItemsUseCase = mock<MonitorSortedPinnedHomeItemsUseCase>()
    private val addPinnedHomeItemsUseCase = mock<AddPinnedHomeItemsUseCase>()
    private val fileTypeIconMapper = mock<FileTypeIconMapper>()

    @BeforeEach
    fun setUp() {
        whenever(fileTypeIconMapper(any(), any())).thenReturn(ICON)
        underTest = PinnedItemsViewModel(
            monitorSortedPinnedHomeItemsUseCase = monitorSortedPinnedHomeItemsUseCase,
            addPinnedHomeItemsUseCase = addPinnedHomeItemsUseCase,
            fileTypeIconMapper = fileTypeIconMapper,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(monitorSortedPinnedHomeItemsUseCase, addPinnedHomeItemsUseCase, fileTypeIconMapper)
    }

    @Test
    fun `test that initial state is loading`() = runTest {
        assertThat(underTest.uiState.value.isLoading).isTrue()
    }

    @Test
    fun `test that uiState shows the pinned items that have a node`() = runTest {
        val fileNode = fileNode(1L)
        stubPinnedItems(
            listOf(
                pinnedItem(1L, node = fileNode, isAccessible = false),
                pinnedItem(2L, node = null),
            )
        )

        underTest.uiState.test {
            val state = awaitLoaded()
            assertThat(state.items).containsExactly(
                PinnedItemUiItem(
                    nodeId = NodeId(1L),
                    node = fileNode,
                    iconRes = ICON,
                    isAccessible = false,
                )
            )
        }
    }

    @Test
    fun `test that uiState shows at most four items in pinned order`() = runTest {
        stubPinnedItems((1L..5L).map { pinnedItem(it, node = fileNode(it)) })

        underTest.uiState.test {
            assertThat(awaitLoaded().items.map { it.nodeId }).containsExactly(
                NodeId(1L), NodeId(2L), NodeId(3L), NodeId(4L),
            ).inOrder()
        }
    }

    @Test
    fun `test that items without a node do not take a visible slot`() = runTest {
        stubPinnedItems(
            listOf(pinnedItem(1L, node = null)) +
                    (2L..5L).map { pinnedItem(it, node = fileNode(it)) }
        )

        underTest.uiState.test {
            assertThat(awaitLoaded().items.map { it.nodeId }).containsExactly(
                NodeId(2L), NodeId(3L), NodeId(4L), NodeId(5L),
            ).inOrder()
        }
    }

    @Test
    fun `test that uiState is empty and loaded when monitoring fails`() = runTest {
        monitorSortedPinnedHomeItemsUseCase.stub {
            on { invoke() } doReturn flow { throw RuntimeException() }
        }

        underTest.uiState.test {
            assertThat(awaitLoaded().items).isEmpty()
        }
    }

    @Test
    fun `test that onItemsPicked pins the picked nodes`() = runTest {
        val nodeIds = listOf(NodeId(1L), NodeId(2L))

        underTest.onItemsPicked(nodeIds)

        verify(addPinnedHomeItemsUseCase).invoke(nodeIds)
    }

    @Test
    fun `test that onItemsPicked does not crash when pinning fails`() = runTest {
        whenever(addPinnedHomeItemsUseCase(any())).thenThrow(RuntimeException())

        underTest.onItemsPicked(listOf(NodeId(1L)))

        verify(addPinnedHomeItemsUseCase).invoke(listOf(NodeId(1L)))
    }

    private fun stubPinnedItems(items: List<PinnedHomeItem>) {
        monitorSortedPinnedHomeItemsUseCase.stub {
            on { invoke() } doReturn flow {
                emit(items)
                awaitCancellation()
            }
        }
    }

    private suspend fun ReceiveTurbine<PinnedItemsUiState>.awaitLoaded(): PinnedItemsUiState {
        var item = awaitItem()
        while (item.isLoading) {
            item = awaitItem()
        }
        return item
    }

    private fun fileNode(handle: Long) = mock<TypedFileNode> {
        on { this.id } doReturn NodeId(handle)
        on { this.name } doReturn "file$handle.pdf"
        on { this.type } doReturn PdfFileTypeInfo
    }

    private fun pinnedItem(
        handle: Long,
        node: TypedFileNode?,
        isAccessible: Boolean = true,
    ) = PinnedHomeItem(
        nodeId = NodeId(handle),
        position = 0,
        pinnedAt = 1_700_000_000L,
        isAccessible = isAccessible,
        node = node,
    )

    companion object {
        private const val ICON = 42
    }
}
