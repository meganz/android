package mega.privacy.mobile.home.presentation.home.widget.pinned

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.usecase.home.AddPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.MonitorPinnedHomeItemsUseCase
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.mobile.analytics.event.PinnedItemsPinnedEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class PinnedItemsViewModelTest {
    private lateinit var underTest: PinnedItemsViewModel

    private val monitorPinnedHomeItemsUseCase = mock<MonitorPinnedHomeItemsUseCase>()
    private val addPinnedHomeItemsUseCase = mock<AddPinnedHomeItemsUseCase>()
    private val fileTypeIconMapper = mock<FileTypeIconMapper>()

    @BeforeEach
    fun setUp() {
        whenever(fileTypeIconMapper(any(), any())).thenReturn(ICON)
        underTest = PinnedItemsViewModel(
            monitorPinnedHomeItemsUseCase = monitorPinnedHomeItemsUseCase,
            addPinnedHomeItemsUseCase = addPinnedHomeItemsUseCase,
            fileTypeIconMapper = fileTypeIconMapper,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            monitorPinnedHomeItemsUseCase,
            addPinnedHomeItemsUseCase,
            fileTypeIconMapper,
        )
    }

    @Test
    fun `test that initial state is loading`() = runTest {
        assertThat(underTest.uiState.value.isLoading).isTrue()
    }

    @Test
    fun `test that uiState leaves out an inaccessible item and one without a node`() = runTest {
        val fileNode = fileNode(3L)
        stubPinnedItems(
            listOf(
                pinnedItem(1L, node = fileNode(1L), isAccessible = false),
                pinnedItem(2L, node = null),
                pinnedItem(3L, node = fileNode),
            )
        )

        underTest.uiState.test {
            assertThat(awaitLoaded().items).containsExactly(
                PinnedItemUiItem(nodeId = NodeId(3L), node = fileNode, iconRes = ICON),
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
    fun `test that an item without a node does not take a visible slot`() = runTest {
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
        monitorPinnedHomeItemsUseCase.stub {
            on { invoke() } doReturn flow { throw RuntimeException() }
        }

        underTest.uiState.test {
            assertThat(awaitLoaded().items).isEmpty()
        }
    }

    @Test
    fun `test that uiState lists every pinned node id including the ones without a node`() =
        runTest {
            stubPinnedItems(listOf(pinnedItem(1L, node = fileNode(1L)), pinnedItem(2L, node = null)))

            underTest.uiState.test {
                assertThat(awaitLoaded().pinnedNodeIds).containsExactly(NodeId(1L), NodeId(2L))
            }
        }

    @Test
    fun `test that onItemsPicked pins the picked nodes`() = runTest {
        val nodeIds = listOf(NodeId(1L), NodeId(2L))

        underTest.onItemsPicked(nodeIds)

        verify(addPinnedHomeItemsUseCase).invoke(nodeIds)
    }

    @Test
    fun `test that onItemsPicked triggers itemsPinnedEvent with the count when pinning succeeds`() =
        runTest {
            stubPinnedItems(emptyList())

            underTest.uiState.test {
                awaitLoaded()
                underTest.onItemsPicked(listOf(NodeId(1L), NodeId(2L)))
                val event = awaitItem().itemsPinnedEvent
                assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((event as StateEventWithContentTriggered).content).isEqualTo(2)
            }
        }

    @Test
    fun `test that onItemsPicked tracks PinnedItemsPinnedEvent with the count when pinning succeeds`() =
        runTest {
            stubPinnedItems(emptyList())

            underTest.uiState.test {
                awaitLoaded()
                underTest.onItemsPicked(listOf(NodeId(1L), NodeId(2L), NodeId(3L)))
                awaitItem()
            }

            val event = analyticsExtension.events.single() as PinnedItemsPinnedEvent
            assertThat(event.info).containsEntry("count", 3)
        }

    @Test
    fun `test that onItemsPicked does not trigger itemsPinnedEvent when pinning fails`() = runTest {
        stubPinnedItems(emptyList())
        whenever(addPinnedHomeItemsUseCase(any())).thenThrow(RuntimeException())

        underTest.uiState.test {
            awaitLoaded()
            underTest.onItemsPicked(listOf(NodeId(1L)))
            expectNoEvents()
        }
    }

    @Test
    fun `test that onItemsPicked does not crash when pinning fails`() = runTest {
        whenever(addPinnedHomeItemsUseCase(any())).thenThrow(RuntimeException())

        underTest.onItemsPicked(listOf(NodeId(1L)))

        verify(addPinnedHomeItemsUseCase).invoke(listOf(NodeId(1L)))
    }

    private fun stubPinnedItems(items: List<PinnedHomeItem>) {
        monitorPinnedHomeItemsUseCase.stub {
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

        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()
    }
}
