package mega.privacy.mobile.home.presentation.pinned

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.analytics.test.AnalyticsTestExtension
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.domain.usecase.GetParentNodeUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.home.AddPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.MonitorPinnedHomeItemsUseCase
import mega.privacy.android.domain.usecase.home.RemovePinnedHomeItemUseCase
import mega.privacy.android.domain.usecase.home.ReorderPinnedHomeItemsUseCase
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.mobile.analytics.event.PinnedItemUnpinnedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsPinnedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsReorderedEvent
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.home.presentation.pinned.mapper.PinnedItemLocationMapper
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
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class PinnedItemsListViewModelTest {
    private lateinit var underTest: PinnedItemsListViewModel

    private val monitorPinnedHomeItemsUseCase = mock<MonitorPinnedHomeItemsUseCase>()
    private val addPinnedHomeItemsUseCase = mock<AddPinnedHomeItemsUseCase>()
    private val removePinnedHomeItemUseCase = mock<RemovePinnedHomeItemUseCase>()
    private val reorderPinnedHomeItemsUseCase = mock<ReorderPinnedHomeItemsUseCase>()
    private val getParentNodeUseCase = mock<GetParentNodeUseCase>()
    private val getRootNodeUseCase = mock<GetRootNodeUseCase>()
    private val fileTypeIconMapper = mock<FileTypeIconMapper>()

    private val rootNode = folderNode(ROOT_HANDLE, "Cloud Drive")
    private val documents = folderNode(20L, "Documents")
    private val items = listOf(
        pinnedItem(1L, "Clients"),
        pinnedItem(2L, "Billing Invoices"),
    )

    @BeforeEach
    fun setUp() = runTest {
        whenever(monitorPinnedHomeItemsUseCase()).thenReturn(flow {
            emit(items)
            awaitCancellation()
        })
        whenever(getRootNodeUseCase()).thenReturn(rootNode)
        whenever(getParentNodeUseCase(any())).thenReturn(rootNode)
        underTest = PinnedItemsListViewModel(
            monitorPinnedHomeItemsUseCase = monitorPinnedHomeItemsUseCase,
            addPinnedHomeItemsUseCase = addPinnedHomeItemsUseCase,
            removePinnedHomeItemUseCase = removePinnedHomeItemUseCase,
            reorderPinnedHomeItemsUseCase = reorderPinnedHomeItemsUseCase,
            getParentNodeUseCase = getParentNodeUseCase,
            getRootNodeUseCase = getRootNodeUseCase,
            pinnedItemLocationMapper = PinnedItemLocationMapper(),
            fileTypeIconMapper = fileTypeIconMapper,
            applicationScope = CoroutineScope(UnconfinedTestDispatcher()),
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            monitorPinnedHomeItemsUseCase,
            addPinnedHomeItemsUseCase,
            removePinnedHomeItemUseCase,
            reorderPinnedHomeItemsUseCase,
            getParentNodeUseCase,
            getRootNodeUseCase,
            fileTypeIconMapper,
        )
    }

    @Test
    fun `test that initial state is loading`() = runTest {
        assertThat(underTest.uiState.value.isLoading).isTrue()
    }

    @Test
    fun `test that uiState keeps the order the use case emits`() = runTest {
        underTest.uiState.test {
            assertThat(awaitLoaded().items.map { it.node?.name })
                .containsExactly("Clients", "Billing Invoices").inOrder()
        }
    }

    @Test
    fun `test that uiState shows an inaccessible item and one without a node as unavailable`() =
        runTest {
            // Build the items before stubbing because Mockito throws UnfinishedStubbingException
            // when a mock is created inside thenReturn().
            val items = listOf(
                pinnedItem(1L, "Clients", isAccessible = false),
                PinnedHomeItem(NodeId(2L), 1, 200L, isAccessible = true, node = null),
            )
            whenever(monitorPinnedHomeItemsUseCase()).thenReturn(flowOf(items))

            underTest.uiState.test {
                assertThat(awaitLoaded().items).containsExactly(
                    unavailableItem(NodeId(1L)),
                    unavailableItem(NodeId(2L)),
                ).inOrder()
            }
        }

    @Test
    fun `test that uiState shows the parent folder name as the location`() = runTest {
        whenever(getParentNodeUseCase(NodeId(1L))).thenReturn(documents)

        underTest.uiState.test {
            val state = awaitLoaded()
            assertThat(state.items.first().location).isEqualTo(LocalizedText.Literal("Documents"))
            assertThat(state.items.last().location)
                .isEqualTo(LocalizedText.StringRes(sharedR.string.general_section_cloud_drive))
        }
    }

    @Test
    fun `test that uiState shows Cloud drive as the location when the parent cannot be read`() =
        runTest {
            whenever(getParentNodeUseCase(any())).thenThrow(RuntimeException())

            underTest.uiState.test {
                assertThat(awaitLoaded().items.first().location)
                    .isEqualTo(LocalizedText.StringRes(sharedR.string.general_section_cloud_drive))
            }
        }

    @Test
    fun `test that uiState lists every pinned node id including the ones without a node`() =
        runTest {
            val items = listOf(
                pinnedItem(1L, "Clients"),
                PinnedHomeItem(NodeId(2L), 1, 200L, isAccessible = true, node = null),
            )
            whenever(monitorPinnedHomeItemsUseCase()).thenReturn(flowOf(items))

            underTest.uiState.test {
                val state = awaitLoaded()
                assertThat(state.pinnedNodeIds).containsExactly(NodeId(1L), NodeId(2L)).inOrder()
                assertThat(state.isPinLimitReached).isFalse()
            }
        }

    @Test
    fun `test that isPinLimitReached is true when ten items are pinned`() = runTest {
        // Build the items before stubbing because Mockito throws UnfinishedStubbingException
        // when a mock is created inside thenReturn().
        val items = (1L..10L).map { pinnedItem(it, "Item $it") }
        whenever(monitorPinnedHomeItemsUseCase()).thenReturn(flowOf(items))

        underTest.uiState.test {
            assertThat(awaitLoaded().isPinLimitReached).isTrue()
        }
    }

    @Test
    fun `test that onItemsPicked pins the nodes and triggers itemsPinnedEvent with the count`() =
        runTest {
            val nodeIds = listOf(NodeId(5L), NodeId(6L))

            underTest.uiState.test {
                awaitLoaded()
                underTest.onItemsPicked(nodeIds)
                val event = awaitItem().itemsPinnedEvent
                assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((event as StateEventWithContentTriggered).content).isEqualTo(2)
            }
            verify(addPinnedHomeItemsUseCase).invoke(nodeIds)
        }

    @Test
    fun `test that onItemsPicked tracks PinnedItemsPinnedEvent with the count when pinning succeeds`() =
        runTest {
            underTest.uiState.test {
                awaitLoaded()
                underTest.onItemsPicked(listOf(NodeId(3L), NodeId(4L)))
                awaitItem()
            }

            val event = analyticsExtension.events.single() as PinnedItemsPinnedEvent
            assertThat(event.info).containsEntry("count", 2)
        }

    @Test
    fun `test that onItemsPicked does not trigger itemsPinnedEvent when pinning fails`() = runTest {
        whenever(addPinnedHomeItemsUseCase(any())).thenThrow(RuntimeException())

        underTest.uiState.test {
            awaitLoaded()
            underTest.onItemsPicked(listOf(NodeId(5L)))
            expectNoEvents()
        }
    }

    @Test
    fun `test that enterEditMode and exitEditMode toggle isEditMode`() = runTest {
        underTest.uiState.test {
            assertThat(awaitLoaded().isEditMode).isFalse()
            underTest.enterEditMode()
            assertThat(awaitItem().isEditMode).isTrue()
            underTest.exitEditMode()
            assertThat(awaitItem().isEditMode).isFalse()
        }
    }

    @Test
    fun `test that isEditMode is false when there is nothing to edit`() = runTest {
        whenever(monitorPinnedHomeItemsUseCase()).thenReturn(flowOf(emptyList()))

        underTest.uiState.test {
            awaitLoaded()
            underTest.enterEditMode()
            expectNoEvents()
            assertThat(underTest.uiState.value.isEditMode).isFalse()
        }
    }

    @Test
    fun `test that reorder stores the visible order followed by the pinned nodes without a node`() =
        runTest {
            val items = listOf(
                pinnedItem(1L, "Clients"),
                pinnedItem(2L, "Billing Invoices"),
                PinnedHomeItem(NodeId(3L), 2, 300L, isAccessible = true, node = null),
            )
            whenever(monitorPinnedHomeItemsUseCase()).thenReturn(flowOf(items))
            underTest.uiState.test { awaitLoaded() }

            underTest.reorder(listOf(NodeId(2L), NodeId(1L)))

            verify(reorderPinnedHomeItemsUseCase).invoke(listOf(NodeId(2L), NodeId(1L), NodeId(3L)))
        }

    @Test
    fun `test that reorder tracks PinnedItemsReorderedEvent when storing the order succeeds`() =
        runTest {
            underTest.uiState.test { awaitLoaded() }

            underTest.reorder(listOf(NodeId(2L), NodeId(1L)))

            assertThat(analyticsExtension.events).containsExactly(PinnedItemsReorderedEvent)
        }

    @Test
    fun `test that reorder triggers reorderFailedEvent when storing the order fails`() = runTest {
        whenever(reorderPinnedHomeItemsUseCase(any())).thenThrow(RuntimeException())

        underTest.uiState.test {
            awaitLoaded()
            underTest.reorder(listOf(NodeId(2L), NodeId(1L)))
            assertThat(awaitItem().reorderFailedEvent).isEqualTo(triggered)
        }
    }

    @Test
    fun `test that unpin removes the item and triggers itemUnpinnedEvent with the previous order`() =
        runTest {
            underTest.uiState.test {
                awaitLoaded()
                underTest.unpin(NodeId(1L))
                val event = awaitItem().itemUnpinnedEvent
                assertThat(event).isInstanceOf(StateEventWithContentTriggered::class.java)
                assertThat((event as StateEventWithContentTriggered).content)
                    .isEqualTo(UnpinnedItem(NodeId(1L), listOf(NodeId(1L), NodeId(2L))))
            }
            verify(removePinnedHomeItemUseCase).invoke(NodeId(1L))
        }

    @Test
    fun `test that unpin tracks PinnedItemUnpinnedEvent when removing succeeds`() = runTest {
        underTest.uiState.test {
            awaitLoaded()
            underTest.unpin(NodeId(1L))
            awaitItem()
        }

        assertThat(analyticsExtension.events).containsExactly(PinnedItemUnpinnedEvent)
    }

    @Test
    fun `test that unpin does not trigger itemUnpinnedEvent when removing fails`() = runTest {
        whenever(removePinnedHomeItemUseCase(any())).thenThrow(RuntimeException())

        underTest.uiState.test {
            awaitLoaded()
            underTest.unpin(NodeId(1L))
            expectNoEvents()
        }
    }

    @Test
    fun `test that undoUnpin pins the item again and restores the previous order`() = runTest {
        val unpinned = UnpinnedItem(NodeId(1L), listOf(NodeId(1L), NodeId(2L)))

        underTest.undoUnpin(unpinned)

        inOrder(addPinnedHomeItemsUseCase, reorderPinnedHomeItemsUseCase) {
            verify(addPinnedHomeItemsUseCase).invoke(listOf(NodeId(1L)))
            verify(reorderPinnedHomeItemsUseCase).invoke(listOf(NodeId(1L), NodeId(2L)))
        }
    }

    @Test
    fun `test that uiState is empty and loaded when monitoring fails`() = runTest {
        whenever(monitorPinnedHomeItemsUseCase()).thenReturn(flow { throw RuntimeException() })

        underTest.uiState.test {
            assertThat(awaitLoaded().items).isEmpty()
        }
    }

    private suspend fun ReceiveTurbine<PinnedItemsListUiState>.awaitLoaded(): PinnedItemsListUiState {
        var item = awaitItem()
        while (item.isLoading) {
            item = awaitItem()
        }
        return item
    }

    private fun folderNode(handle: Long, name: String) = mock<FolderNode> {
        on { this.id } doReturn NodeId(handle)
        on { this.name } doReturn name
    }

    private fun unavailableItem(nodeId: NodeId) = PinnedItemsListItem(
        nodeId = nodeId,
        node = null,
        iconRes = IconPackR.drawable.ic_generic_medium_solid,
        location = null,
    )

    private fun pinnedItem(
        handle: Long,
        name: String,
        isAccessible: Boolean = true,
    ): PinnedHomeItem {
        val node = mock<TypedFolderNode> {
            on { this.id } doReturn NodeId(handle)
            on { this.name } doReturn name
        }
        return PinnedHomeItem(
            nodeId = NodeId(handle),
            position = handle.toInt(),
            pinnedAt = handle * 100L,
            isAccessible = isAccessible,
            node = node,
        )
    }

    companion object {
        @JvmField
        @RegisterExtension
        val analyticsExtension = AnalyticsTestExtension()

        private const val ROOT_HANDLE = 10L
    }
}
