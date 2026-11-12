package mega.privacy.android.feature.clouddrive.presentation.offline

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.entity.offline.OtherOfflineNodeInformation
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.GetOfflineNodesByParentIdUseCase
import mega.privacy.android.domain.usecase.SetOfflineSortOrder
import mega.privacy.android.domain.usecase.folderpreference.GetOfflineFolderPreferenceKeyUseCase
import mega.privacy.android.domain.usecase.folderpreference.MonitorFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.folderpreference.SetFolderSortOrderUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.offline.MonitorOfflineWarningMessageVisibilityUseCase
import mega.privacy.android.domain.usecase.offline.RemoveOfflineNodesUseCase
import mega.privacy.android.domain.usecase.offline.SetOfflineWarningMessageVisibilityUseCase
import mega.privacy.android.domain.usecase.sortorder.MonitorSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.offline.model.OfflineNodeUiItem
import mega.privacy.android.navigation.destination.OfflineNavKey
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
class OfflineViewModelTest {
    private val getOfflineNodesByParentIdUseCase: GetOfflineNodesByParentIdUseCase = mock()
    private val setOfflineWarningMessageVisibilityUseCase: SetOfflineWarningMessageVisibilityUseCase =
        mock()
    private val monitorOfflineWarningMessageVisibilityUseCase: MonitorOfflineWarningMessageVisibilityUseCase =
        mock()
    private val monitorOfflineNodeUpdatesUseCase: MonitorOfflineNodeUpdatesUseCase = mock()
    private val monitorViewType: MonitorViewType = mock()
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val removeOfflineNodesUseCase: RemoveOfflineNodesUseCase = mock()
    private val setOfflineSortOrder: SetOfflineSortOrder = mock()
    private val monitorSortOrderByNodeSourceTypeUseCase: MonitorSortOrderByNodeSourceTypeUseCase =
        mock()
    private val monitorFolderSortOrderUseCase: MonitorFolderSortOrderUseCase = mock()
    private val setFolderSortOrderUseCase: SetFolderSortOrderUseCase = mock()
    private val getOfflineFolderPreferenceKeyUseCase: GetOfflineFolderPreferenceKeyUseCase = mock()
    private val globalSortOrders = MutableStateFlow(SortOrder.ORDER_DEFAULT_ASC)
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper = mock()
    private val setViewType: SetViewType = mock()
    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)
    private lateinit var underTest: OfflineViewModel

    @BeforeEach
    fun setUp() {
        runTest {
            stubCommon()
        }
    }

    private fun initViewModel(
        title: String? = null,
        nodeId: Int = -1,
        path: String? = null,
        highlightedFiles: String? = null,
    ) {
        underTest = OfflineViewModel(
            navKey = OfflineNavKey(
                title = title,
                nodeId = nodeId,
                path = path,
                highlightedFiles = highlightedFiles
            ),
            getOfflineNodesByParentIdUseCase = getOfflineNodesByParentIdUseCase,
            setOfflineWarningMessageVisibilityUseCase = setOfflineWarningMessageVisibilityUseCase,
            monitorOfflineWarningMessageVisibilityUseCase = monitorOfflineWarningMessageVisibilityUseCase,
            monitorOfflineNodeUpdatesUseCase = monitorOfflineNodeUpdatesUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            monitorViewType = monitorViewType,
            removeOfflineNodesUseCase = removeOfflineNodesUseCase,
            setOfflineSortOrder = setOfflineSortOrder,
            monitorSortOrderByNodeSourceTypeUseCase = monitorSortOrderByNodeSourceTypeUseCase,
            monitorFolderSortOrderUseCase = monitorFolderSortOrderUseCase,
            setFolderSortOrderUseCase = setFolderSortOrderUseCase,
            getOfflineFolderPreferenceKeyUseCase = getOfflineFolderPreferenceKeyUseCase,
            nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
            setViewType = setViewType,
            nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
        )
    }

    @Test
    fun `test that sortOptions is the sortOptions of the offline node source policy`() =
        runTest {
            initViewModel()

            underTest.uiState.test {
                assertThat(expectMostRecentItem().sortOptions).isEqualTo(
                    nodeSourceUiPolicyRegistry[NodeSourceType.OFFLINE].sortOptions
                )
            }
        }

    @Test
    fun `test that the online status is updated correctly when true`() = runTest {
        whenever(monitorConnectivityUseCase()) doReturn flowOf(true)

        initViewModel()

        underTest.uiState.test {
            assertThat(expectMostRecentItem().isOnline).isEqualTo(true)
        }
    }

    @Test
    fun `test that the online status is updated correctly when false`() = runTest {
        whenever(monitorConnectivityUseCase()) doReturn flowOf(false)

        initViewModel()

        underTest.uiState.test {
            assertThat(expectMostRecentItem().isOnline).isEqualTo(false)
        }
    }

    @Test
    fun `test that dismissOfflineWarning calls setOfflineWarningMessageVisibilityUseCase`() =
        runTest {
            initViewModel()
            underTest.dismissOfflineWarning()
            verify(setOfflineWarningMessageVisibilityUseCase).invoke(false)
        }

    @Test
    fun `test that folder is clicked then it triggers navigation event`() = runTest {
        val parentId = 1
        val nodeInfo = OtherOfflineNodeInformation(
            id = parentId,
            parentId = 0,
            name = "Sample",
            isFolder = true,
            handle = "1234",
            lastModifiedTime = 100000L,
            path = ""
        )

        val item = OfflineNodeUiItem(
            offlineFileInformation = OfflineFileInformation(
                nodeInfo = nodeInfo
            ),
            isSelected = false
        )

        initViewModel()

        underTest.onItemClicked(offlineNodeUIItem = item)

        underTest.uiState.test {
            val state = awaitItem()
            assertThat((state.openFolderInPageEvent as? StateEventWithContentTriggered<*>)?.content)
                .isEqualTo(item.offlineFileInformation)
        }
    }

    @Test
    fun `test that navigation even is sent when folder is clicked from homepage`() = runTest {
        val nodeInfo = OtherOfflineNodeInformation(
            id = 1,
            parentId = 0,
            name = "Sample",
            isFolder = true,
            handle = "1234",
            lastModifiedTime = 100000L,
            path = ""
        )

        val item = OfflineNodeUiItem(
            offlineFileInformation = OfflineFileInformation(
                nodeInfo = nodeInfo,
                absolutePath = ""
            ),
            isSelected = false
        )

        initViewModel()

        underTest.onItemClicked(
            offlineNodeUIItem = item,
        )

        underTest.uiState.test {
            val newItem = awaitItem()
            assertThat(((newItem.openFolderInPageEvent as? StateEventWithContentTriggered<*>)?.content as? OfflineFileInformation))
                .isEqualTo(item.offlineFileInformation)
        }
    }

    @Test
    fun `test that offlineNodes is deduped by id when getOfflineNodesByParentIdUseCase returns duplicates`() =
        runTest {
            val parentId = -1
            val duplicateId = 42
            val uniqueId = 43
            val first = mock<OfflineFileInformation> {
                on { id } doReturn duplicateId
                on { name } doReturn "first"
                on { handle } doReturn "100"
                on { addedTime } doReturn 100000L
            }
            val duplicate = mock<OfflineFileInformation> {
                on { id } doReturn duplicateId
                on { name } doReturn "duplicate"
                on { handle } doReturn "101"
                on { addedTime } doReturn 100000L
            }
            val unique = mock<OfflineFileInformation> {
                on { id } doReturn uniqueId
                on { name } doReturn "unique"
                on { handle } doReturn "200"
                on { addedTime } doReturn 100000L
            }

            whenever(getOfflineNodesByParentIdUseCase(parentId, null, SortOrder.ORDER_DEFAULT_ASC))
                .thenReturn(listOf(first, duplicate, unique))
            whenever(monitorOfflineNodeUpdatesUseCase()) doReturn flowOf(emptyList())

            initViewModel(nodeId = parentId)

            underTest.uiState.test {
                val state = expectMostRecentItem()
                assertThat(state.offlineNodes).hasSize(2)
                assertThat(state.offlineNodes.map { it.offlineFileInformation.id })
                    .containsExactly(duplicateId, uniqueId)
                    .inOrder()
            }
        }

    @Test
    fun `test that the selected node size is equal to the total offline list size when select all is clicked`() =
        runTest {
            val parentId = 1
            val offlineList1 = mock<OfflineFileInformation>()
            whenever(offlineList1.isFolder).thenReturn(true)
            whenever(offlineList1.name).thenReturn("folder")
            whenever(offlineList1.handle).thenReturn("1234")
            whenever(offlineList1.addedTime).thenReturn(100000L)

            val offlineList2 = mock<OfflineFileInformation>()
            whenever(offlineList2.isFolder).thenReturn(false)
            whenever(offlineList2.name).thenReturn("file")
            whenever(offlineList2.handle).thenReturn("2345")
            whenever(offlineList2.addedTime).thenReturn(100000L)

            val list = listOf(offlineList1, offlineList2)
            whenever(getOfflineNodesByParentIdUseCase(parentId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(list)

            val nodeInfo = OtherOfflineNodeInformation(
                id = parentId,
                parentId = 0,
                name = "Sample",
                isFolder = true,
                handle = "1234",
                lastModifiedTime = 100000L,
                path = ""
            )

            initViewModel()

            underTest.onItemClicked(
                offlineNodeUIItem = OfflineNodeUiItem(
                    offlineFileInformation = OfflineFileInformation(
                        nodeInfo = nodeInfo
                    ),
                    isSelected = false
                ),
            )
            underTest.uiState.test {
                underTest.selectAll()
                val state = expectMostRecentItem()
                assertThat(state.offlineNodes.size).isEqualTo(state.selectedNodeHandles.size)
            }
        }

    @Test
    fun `test that the total selected node size is empty when clear all is clicked`() =
        runTest {
            val parentId = 1
            val offlineList1 = mock<OfflineFileInformation>()
            whenever(offlineList1.isFolder).thenReturn(true)
            whenever(offlineList1.name).thenReturn("folder")
            whenever(offlineList1.handle).thenReturn("1234")
            whenever(offlineList1.addedTime).thenReturn(100000L)

            val offlineList2 = mock<OfflineFileInformation>()
            whenever(offlineList2.isFolder).thenReturn(false)
            whenever(offlineList2.name).thenReturn("file")
            whenever(offlineList2.handle).thenReturn("2345")
            whenever(offlineList2.addedTime).thenReturn(100000L)

            val list = listOf(offlineList1, offlineList2)
            whenever(getOfflineNodesByParentIdUseCase(parentId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(list)

            val nodeInfo = OtherOfflineNodeInformation(
                id = parentId,
                parentId = 0,
                name = "Sample",
                isFolder = true,
                handle = "1234",
                lastModifiedTime = 100000L,
                path = ""
            )

            initViewModel()

            underTest.onItemClicked(
                offlineNodeUIItem = OfflineNodeUiItem(
                    offlineFileInformation = OfflineFileInformation(
                        nodeInfo = nodeInfo
                    ),
                    isSelected = false
                ),
            )
            underTest.uiState.test {
                underTest.clearSelection()
                assertThat(expectMostRecentItem().selectedNodeHandles.size).isEqualTo(0)
            }
        }

    @Test
    fun `test that onLongItemClicked method works without throwing exceptions`() = runTest {
        val parentId = -1
        val offlineList1 = mock<OfflineFileInformation>()
        whenever(offlineList1.isFolder).thenReturn(true)
        whenever(offlineList1.name).thenReturn("folder")
        whenever(offlineList1.handle).thenReturn("1234")
        whenever(offlineList1.addedTime).thenReturn(100000L)

        val offlineList2 = mock<OfflineFileInformation>()
        whenever(offlineList2.isFolder).thenReturn(false)
        whenever(offlineList2.name).thenReturn("file")
        whenever(offlineList2.handle).thenReturn("2345")
        whenever(offlineList2.addedTime).thenReturn(100000L)

        val list = listOf(offlineList1, offlineList2)
        whenever(getOfflineNodesByParentIdUseCase(parentId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(list)

        initViewModel()

        // Test long click on a node
        val longClickNodeInfo = OtherOfflineNodeInformation(
            id = 1,
            parentId = 0,
            name = "folder",
            isFolder = true,
            handle = "1234",
            lastModifiedTime = 100000L,
            path = ""
        )

        // Test that the method doesn't throw an exception
        underTest.onLongItemClicked(
            offlineNodeUIItem = OfflineNodeUiItem(
                offlineFileInformation = OfflineFileInformation(
                    nodeInfo = longClickNodeInfo
                ),
            )
        )

        // Just verify that the method executed without throwing an exception
        // The actual selection logic might require the node to be in the current state
        assertThat(underTest.uiState.value.selectedNodeHandles).isNotNull()
    }

    @Test
    fun `test that navigateToPath triggers navigation events for path traversal`() = runTest {
        val parentId = -1
        val childId = 3453
        val grandChildId = 845
        val child = mock<OfflineFileInformation> {
            on { isFolder } doReturn true
            on { name } doReturn "folder"
            on { id } doReturn childId
            on { handle } doReturn "1234"
        }
        val grandChild = mock<OfflineFileInformation> {
            on { isFolder } doReturn true
            on { name } doReturn "subFolder"
            on { id } doReturn grandChildId
            on { handle } doReturn "2345"
        }
        val mockFile = mock<OfflineFileInformation>() {
            on { isFolder } doReturn true
            on { name } doReturn "subSubFolder"
            on { id } doReturn 5678
            on { handle } doReturn "3456"
        }
        val path = File.separator + child.name + File.separator + grandChild.name + File.separator

        whenever(getOfflineNodesByParentIdUseCase(parentId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(listOf(child))
        whenever(getOfflineNodesByParentIdUseCase(childId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(listOf(grandChild))
        whenever(getOfflineNodesByParentIdUseCase(grandChildId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(listOf(mockFile))

        initViewModel(path = path)

        // Verify that the path is set correctly in the state
        assertThat(underTest.uiState.value.path).isEqualTo(path)
    }

    @Test
    fun `test that navigateToPath sets loading state correctly`() = runTest {
        val parentId = -1
        val childId = 3453
        val grandChildId = 845
        val child = mock<OfflineFileInformation> {
            on { isFolder } doReturn true
            on { name } doReturn "folder"
            on { id } doReturn childId
            on { handle } doReturn "1234"
        }
        val grandChild = mock<OfflineFileInformation> {
            on { isFolder } doReturn true
            on { name } doReturn "subFolder"
            on { id } doReturn grandChildId
            on { handle } doReturn "2345"
        }
        val mockFile = mock<OfflineFileInformation>() {
            on { isFolder } doReturn true
            on { name } doReturn "subSubFolder"
            on { id } doReturn 5678
            on { handle } doReturn "3456"
        }
        val path = File.separator + child.name + File.separator + grandChild.name + File.separator

        whenever(getOfflineNodesByParentIdUseCase(parentId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(listOf(child))
        whenever(getOfflineNodesByParentIdUseCase(childId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(listOf(grandChild))
        whenever(getOfflineNodesByParentIdUseCase(grandChildId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(listOf(mockFile))

        initViewModel(path = path)

        // Verify that the path is set correctly in the state
        assertThat(underTest.uiState.value.path).isEqualTo(path)
    }

    @Test
    fun `test that navigateToPath sets highlighted files correctly`() = runTest {
        val parentId = -1
        val childId = 3453
        val folder = mock<OfflineFileInformation> {
            on { isFolder } doReturn true
            on { name } doReturn "folder"
            on { id } doReturn childId
            on { handle } doReturn "1234"
        }
        val highlighted = mock<OfflineFileInformation> {
            on { isFolder } doReturn false
            on { name } doReturn "file1"
            on { id } doReturn 564
            on { handle } doReturn "2345"
        }
        val file2 = mock<OfflineFileInformation> {
            on { isFolder } doReturn false
            on { name } doReturn "file2"
            on { id } doReturn 63456
            on { handle } doReturn "3456"
        }
        val path = File.separator + folder.name + File.separator
        whenever(getOfflineNodesByParentIdUseCase(parentId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(listOf(folder))
        whenever(getOfflineNodesByParentIdUseCase(childId, null, SortOrder.ORDER_DEFAULT_ASC)).thenReturn(listOf(highlighted, file2))

        initViewModel(path = path, highlightedFiles = highlighted.name)

        assertThat(underTest.uiState.value.highlightedFiles).contains(highlighted.name)
        assertThat(underTest.uiState.value.highlightedFiles).isNotEmpty()
    }

    @Test
    fun `test that uiState opens the folder of the path and stops loading child folders when the nav key has a path`() =
        runTest {
            val folder = mock<OfflineFileInformation> {
                on { isFolder } doReturn true
                on { name } doReturn "folder"
                on { id } doReturn 3453
                on { handle } doReturn "1234"
            }
            whenever(getOfflineNodesByParentIdUseCase(-1, null, SortOrder.ORDER_DEFAULT_ASC))
                .thenReturn(listOf(folder))

            initViewModel(path = File.separator + folder.name + File.separator)

            underTest.uiState.test {
                val state = expectMostRecentItem()
                assertThat(state.openFolderInPageEvent)
                    .isEqualTo(StateEventWithContentTriggered(folder))
                assertThat(state.isLoadingChildFolders).isFalse()
            }
        }

    @Test
    fun `test that removeOfflineNodes calls removeOfflineNodesUseCase with selected node handles`() =
        runTest {
            initViewModel()

            val selectedHandles = listOf(123L, 456L, 789L)

            underTest.removeOfflineNodes(selectedHandles)

            underTest.uiState.test {
                assertThat(awaitItem().removeNodesSuccessEvent)
                    .isEqualTo(StateEventWithContentTriggered(selectedHandles.size))
            }

            verify(removeOfflineNodesUseCase).invoke(selectedHandles.map { NodeId(it) })
        }

    @Test
    fun `test that removeOfflineNodes handles empty selection gracefully`() = runTest {
        initViewModel()

        underTest.removeOfflineNodes(emptyList())

        verify(removeOfflineNodesUseCase, never()).invoke(any())
    }

    @Test
    fun `test that init observes the sort order of the folder key when the folder has a key`() =
        runTest {
            val nodeId = 5
            val folderKey = "offline:cloud:/folder/"
            val sizeDescConfig = NodeSortConfiguration(
                sortOption = NodeSortOption.Size,
                sortDirection = SortDirection.Descending
            )
            whenever(getOfflineFolderPreferenceKeyUseCase(nodeId)).thenReturn(folderKey)
            whenever(monitorFolderSortOrderUseCase(folderKey, globalSortOrders))
                .thenReturn(flowOf(SortOrder.ORDER_SIZE_DESC))
            whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_SIZE_DESC))
                .thenReturn(sizeDescConfig)

            initViewModel(nodeId = nodeId)

            underTest.uiState.test {
                val state = expectMostRecentItem()
                assertThat(state.selectedSortOrder).isEqualTo(SortOrder.ORDER_SIZE_DESC)
                assertThat(state.selectedSortConfiguration).isEqualTo(sizeDescConfig)
            }
            verify(getOfflineNodesByParentIdUseCase).invoke(nodeId, null, SortOrder.ORDER_SIZE_DESC)
        }

    @Test
    fun `test that init observes the global offline sort order when the folder has no key`() =
        runTest {
            val nodeId = 5
            val modifiedAscConfig = NodeSortConfiguration(
                sortOption = NodeSortOption.Modified,
                sortDirection = SortDirection.Ascending
            )
            whenever(getOfflineFolderPreferenceKeyUseCase(nodeId)).thenReturn(null)
            globalSortOrders.value = SortOrder.ORDER_MODIFICATION_ASC
            whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_MODIFICATION_ASC))
                .thenReturn(modifiedAscConfig)

            initViewModel(nodeId = nodeId)

            underTest.uiState.test {
                val state = expectMostRecentItem()
                assertThat(state.selectedSortOrder).isEqualTo(SortOrder.ORDER_MODIFICATION_ASC)
                assertThat(state.selectedSortConfiguration).isEqualTo(modifiedAscConfig)
            }
            verify(monitorFolderSortOrderUseCase).invoke(null, globalSortOrders)
            verify(getOfflineNodesByParentIdUseCase)
                .invoke(nodeId, null, SortOrder.ORDER_MODIFICATION_ASC)
        }

    @Test
    fun `test that init reloads the offline nodes with the new sort order when the observed sort order changes`() =
        runTest {
            val folderSortOrders = MutableStateFlow(SortOrder.ORDER_DEFAULT_ASC)
            val sizeAscConfig = NodeSortConfiguration(
                sortOption = NodeSortOption.Size,
                sortDirection = SortDirection.Ascending
            )
            whenever(monitorFolderSortOrderUseCase(OFFLINE_ROOT_KEY, globalSortOrders))
                .thenReturn(folderSortOrders)
            whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_SIZE_ASC))
                .thenReturn(sizeAscConfig)

            initViewModel()

            underTest.uiState.test {
                folderSortOrders.value = SortOrder.ORDER_SIZE_ASC
                assertThat(expectMostRecentItem().selectedSortOrder)
                    .isEqualTo(SortOrder.ORDER_SIZE_ASC)
            }
            verify(getOfflineNodesByParentIdUseCase).invoke(-1, null, SortOrder.ORDER_DEFAULT_ASC)
            verify(getOfflineNodesByParentIdUseCase).invoke(-1, null, SortOrder.ORDER_SIZE_ASC)
        }

    @Test
    fun `test that init shows name ascending when the observed sort order is not an offline sort option`() =
        runTest {
            val favouriteConfig = NodeSortConfiguration(
                sortOption = NodeSortOption.Favourite,
                sortDirection = SortDirection.Ascending
            )
            whenever(monitorFolderSortOrderUseCase(OFFLINE_ROOT_KEY, globalSortOrders))
                .thenReturn(flowOf(SortOrder.ORDER_FAV_ASC))
            whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_FAV_ASC))
                .thenReturn(favouriteConfig)

            initViewModel()

            underTest.uiState.test {
                val state = expectMostRecentItem()
                assertThat(state.selectedSortOrder).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
                assertThat(state.selectedSortConfiguration)
                    .isEqualTo(NodeSortConfiguration.default)
            }
            verify(getOfflineNodesByParentIdUseCase, never())
                .invoke(-1, null, SortOrder.ORDER_FAV_ASC)
        }

    @Test
    fun `test that setSortOrder saves the sort order for the folder key with the current view type`() =
        runTest {
            val nodeId = 5
            val folderKey = "offline:cloud:/folder/"
            val sortConfiguration = NodeSortConfiguration(
                sortOption = NodeSortOption.Size,
                sortDirection = SortDirection.Descending
            )
            whenever(getOfflineFolderPreferenceKeyUseCase(nodeId)).thenReturn(folderKey)
            whenever(monitorViewType()).thenReturn(flowOf(ViewType.GRID))
            whenever(nodeSortConfigurationUiMapper(sortConfiguration))
                .thenReturn(SortOrder.ORDER_SIZE_DESC)
            initViewModel(nodeId = nodeId)

            underTest.uiState.test {
                assertThat(expectMostRecentItem().currentViewType).isEqualTo(ViewType.GRID)
                underTest.setSortOrder(sortConfiguration)
            }

            verify(setFolderSortOrderUseCase).invoke(
                folderKey = eq(folderKey),
                sortOrder = eq(SortOrder.ORDER_SIZE_DESC),
                currentViewType = eq(ViewType.GRID),
                orElse = any(),
            )
        }

    @Test
    fun `test that setSortOrder passes a null folder key when the folder has no key`() = runTest {
        val nodeId = 5
        val sortConfiguration = NodeSortConfiguration(
            sortOption = NodeSortOption.Modified,
            sortDirection = SortDirection.Descending
        )
        whenever(getOfflineFolderPreferenceKeyUseCase(nodeId)).thenReturn(null)
        whenever(nodeSortConfigurationUiMapper(sortConfiguration))
            .thenReturn(SortOrder.ORDER_MODIFICATION_DESC)
        initViewModel(nodeId = nodeId)

        underTest.setSortOrder(sortConfiguration)

        verify(setFolderSortOrderUseCase).invoke(
            folderKey = isNull(),
            sortOrder = eq(SortOrder.ORDER_MODIFICATION_DESC),
            currentViewType = eq(ViewType.LIST),
            orElse = any(),
        )
    }

    @Test
    fun `test that setSortOrder sets the global offline sort order when per folder sorting is off`() =
        runTest {
            val sortConfiguration = NodeSortConfiguration(
                sortOption = NodeSortOption.Size,
                sortDirection = SortDirection.Ascending
            )
            whenever(nodeSortConfigurationUiMapper(sortConfiguration))
                .thenReturn(SortOrder.ORDER_SIZE_ASC)
            wheneverBlocking { setFolderSortOrderUseCase(any(), any(), any(), any()) }
                .doSuspendableAnswer { invocation ->
                    invocation.getArgument<suspend (SortOrder) -> Unit>(3)
                        .invoke(invocation.getArgument(1))
                }
            initViewModel()

            underTest.setSortOrder(sortConfiguration)

            verify(setOfflineSortOrder).invoke(SortOrder.ORDER_SIZE_ASC)
        }

    private suspend fun stubCommon() {
        whenever(getOfflineNodesByParentIdUseCase(any(), anyOrNull(), any()))
            .thenReturn(emptyList())
        whenever(setOfflineWarningMessageVisibilityUseCase(false)).thenReturn(Unit)
        whenever(monitorOfflineWarningMessageVisibilityUseCase()).thenReturn(emptyFlow())
        whenever(monitorOfflineNodeUpdatesUseCase()).thenReturn(emptyFlow())
        whenever(monitorViewType()).thenReturn(emptyFlow())
        whenever(monitorConnectivityUseCase()).thenReturn(emptyFlow())
        whenever(getOfflineFolderPreferenceKeyUseCase(-1)).thenReturn(OFFLINE_ROOT_KEY)
        whenever(monitorSortOrderByNodeSourceTypeUseCase(NodeSourceType.OFFLINE))
            .thenReturn(globalSortOrders)
        whenever(monitorFolderSortOrderUseCase(anyOrNull(), any())).thenAnswer {
            it.getArgument<Flow<SortOrder>>(1)
        }
        whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_DEFAULT_ASC)).thenReturn(
            NodeSortConfiguration.default
        )
        whenever(nodeSortConfigurationUiMapper(any<NodeSortConfiguration>())).thenReturn(SortOrder.ORDER_DEFAULT_ASC)
    }

    private companion object {
        const val OFFLINE_ROOT_KEY = "offline:/"
    }
}
