package mega.privacy.android.feature.clouddrive.presentation.favourites

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.favourites.GetAllFavoritesUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import mega.privacy.android.domain.usecase.network.MonitorOfflineModeEnabledUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.feature.clouddrive.presentation.favourites.model.FavouritesAction
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FavouritesViewModelTest {
    companion object {
        private val testScheduler = TestCoroutineScheduler()

        @JvmField
        @RegisterExtension
        val extension = CoroutineMainDispatcherExtension(StandardTestDispatcher(testScheduler))
    }

    private val getAllFavoritesUseCase: GetAllFavoritesUseCase = mock()
    private val setViewTypeUseCase: SetViewType = mock()
    private val monitorViewTypeUseCase: MonitorViewType = mock()
    private val nodeViewItemMapper: NodeViewItemMapper = mock()
    private val setCloudSortOrderUseCase: SetCloudSortOrder = mock()
    private val nodeSortConfigurationUiMapper: NodeSortConfigurationUiMapper = mock()
    private val monitorSortCloudOrderUseCase: MonitorSortCloudOrderUseCase = mock()
    private val monitorHiddenNodesEnabledUseCase: MonitorHiddenNodesEnabledUseCase = mock()
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase = mock()
    private val monitorOfflineModeEnabledUseCase: MonitorOfflineModeEnabledUseCase = mock()
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase = mock()
    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)

    @BeforeEach
    fun stubOfflineMode() {
        whenever(monitorOfflineModeEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorFetchNodesFinishUseCase()).thenReturn(emptyFlow())
    }

    @AfterEach
    fun tearDown() {
        reset(
            getAllFavoritesUseCase,
            setViewTypeUseCase,
            monitorViewTypeUseCase,
            nodeViewItemMapper,
            setCloudSortOrderUseCase,
            nodeSortConfigurationUiMapper,
            monitorSortCloudOrderUseCase,
            monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase,
            monitorOfflineModeEnabledUseCase,
            monitorFetchNodesFinishUseCase,
        )
    }

    private fun createViewModel() = FavouritesViewModel(
        getAllFavoritesUseCase = getAllFavoritesUseCase,
        setViewTypeUseCase = setViewTypeUseCase,
        monitorViewTypeUseCase = monitorViewTypeUseCase,
        nodeViewItemMapper = nodeViewItemMapper,
        setCloudSortOrderUseCase = setCloudSortOrderUseCase,
        nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
        monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
        monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
        monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
        monitorOfflineModeEnabledUseCase = monitorOfflineModeEnabledUseCase,
        monitorFetchNodesFinishUseCase = monitorFetchNodesFinishUseCase,
        nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
    )

    private suspend fun setupTestData(items: List<TypedNode>) {
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(SortOrder.ORDER_DEFAULT_ASC))
        whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_DEFAULT_ASC)).thenReturn(
            NodeSortConfiguration.default
        )
        whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(false))
        whenever(monitorShowHiddenItemsUseCase()).thenReturn(flowOf(false))
        whenever(getAllFavoritesUseCase(excludeSensitives = false)).thenReturn(flowOf(items))

        stubMapper(items)
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.LIST))
    }

    private suspend fun stubMapper(
        nodes: List<TypedNode>,
        isHiddenNodesEnabled: Boolean = false,
    ) {
        val items = nodes.map { NodeViewItem(node = it) }
        whenever(
            nodeViewItemMapper(
                nodeList = nodes,
                nodeSourceType = NodeSourceType.FAVOURITES,
                highlightedNodeId = null,
                isHiddenNodesEnabled = isHiddenNodesEnabled,
                highlightedNames = null,
                isContactVerificationOn = false,
            )
        ).thenReturn(items)
    }

    @Test
    fun `test that initial state is set correctly`() = runTest {
        setupTestData(emptyList())
        val underTest = createViewModel()

        underTest.uiState.test {
            val initialState = awaitItem()
            assertThat(initialState.isLoading).isTrue()
            assertThat(initialState.items).isEmpty()
            assertThat(initialState.currentViewType).isEqualTo(ViewType.LIST)
        }
    }

    @Test
    fun `test that sortOptions is the sortOptions of the favourites policy`() = runTest {
        setupTestData(emptyList())
        val underTest = createViewModel()

        underTest.uiState.test {
            assertThat(awaitItem().sortOptions).isEqualTo(
                nodeSourceUiPolicyRegistry[NodeSourceType.FAVOURITES].sortOptions
            )
        }
    }

    @Test
    fun `test that monitorFavourites populates items correctly`() = runTest {
        val node1 = mock<TypedFolderNode> {
            on { id } doReturn NodeId(1L)
            on { name } doReturn "Test Node 1"
        }
        val node2 = mock<TypedFolderNode> {
            on { id } doReturn NodeId(2L)
            on { name } doReturn "Test Node 2"
        }

        setupTestData(listOf(node1, node2))
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitItem()
            val loadedState = awaitItem()

            assertThat(loadedState.isLoading).isFalse()
            assertThat(loadedState.items).hasSize(2)
            assertThat(loadedState.items[0].node.id).isEqualTo(NodeId(1L))
            assertThat(loadedState.items[1].node.id).isEqualTo(NodeId(2L))
        }
    }

    @Test
    fun `test that ChangeViewTypeClicked action toggles from LIST to GRID`() = runTest {
        setupTestData(emptyList())
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.LIST))
        val underTest = createViewModel()

        underTest.processAction(FavouritesAction.ChangeViewTypeClicked)
        testScheduler.advanceUntilIdle()

        verify(setViewTypeUseCase).invoke(ViewType.GRID)
    }

    @Test
    fun `test that ChangeViewTypeClicked action toggles from GRID to LIST`() = runTest {
        setupTestData(emptyList())
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.GRID))
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitItem() // Initial state
            val stateWithGrid = awaitItem() // State after monitorViewType updates
            assertThat(stateWithGrid.currentViewType).isEqualTo(ViewType.GRID)
            cancelAndIgnoreRemainingEvents()
        }

        underTest.processAction(FavouritesAction.ChangeViewTypeClicked)
        testScheduler.advanceUntilIdle()

        verify(setViewTypeUseCase).invoke(ViewType.LIST)
    }

    @Test
    fun `test that monitorViewType updates currentViewType in ui state`() = runTest {
        setupTestData(emptyList())
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.LIST))
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitItem() // Initial state
            val updatedState = awaitItem() // State after monitorViewType flow emits
            assertThat(updatedState.currentViewType).isEqualTo(ViewType.LIST)
        }
    }

    @Test
    fun `test that monitorViewType handles GRID view type correctly`() = runTest {
        setupTestData(emptyList())
        whenever(monitorViewTypeUseCase()).thenReturn(flowOf(ViewType.GRID))
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitItem() // Initial state
            val updatedState = awaitItem() // State after monitorViewType flow emits
            assertThat(updatedState.currentViewType).isEqualTo(ViewType.GRID)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that monitorCloudSortOrder updates selectedSort in UI state on success`() = runTest {
        setupTestData(emptyList())
        val expectedSortOrder = SortOrder.ORDER_DEFAULT_ASC
        val expectedSortConfiguration = NodeSortConfiguration.default

        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(expectedSortOrder))
        whenever(nodeSortConfigurationUiMapper(expectedSortOrder)).thenReturn(
            expectedSortConfiguration
        )

        val underTest = createViewModel()
        testScheduler.advanceUntilIdle()

        underTest.uiState.test {
            val state = awaitItem()
            assertThat(state.selectedSortConfiguration).isEqualTo(expectedSortConfiguration)
            assertThat(state.selectedSortOrder).isEqualTo(expectedSortOrder)
        }
    }

    @Test
    fun `test that setCloudSortOrder calls use case`() = runTest {
        setupTestData(emptyList())
        val sortConfiguration =
            NodeSortConfiguration(NodeSortOption.Name, SortDirection.Ascending)
        val expectedSortOrder = SortOrder.ORDER_DEFAULT_ASC

        whenever(nodeSortConfigurationUiMapper(sortConfiguration)).thenReturn(expectedSortOrder)
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(expectedSortOrder))

        val underTest = createViewModel()
        testScheduler.advanceUntilIdle()

        underTest.setCloudSortOrder(sortConfiguration)
        testScheduler.advanceUntilIdle()

        verify(setCloudSortOrderUseCase).invoke(expectedSortOrder)
    }

    @Test
    fun `test that isEmpty returns true when no items and not loading`() = runTest {
        setupTestData(emptyList())
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitItem()
            val loadedState = awaitItem()

            assertThat(loadedState.isEmpty).isTrue()
        }
    }

    @Test
    fun `test that isEmpty returns false when loading`() = runTest {
        setupTestData(emptyList())
        val underTest = createViewModel()

        underTest.uiState.test {
            val initialState = awaitItem()
            assertThat(initialState.isEmpty).isFalse()
        }
    }

    @Test
    fun `test that isEmpty returns false when items exist`() = runTest {
        val node1 = mock<TypedFolderNode> {
            on { id } doReturn NodeId(1L)
        }

        setupTestData(listOf(node1))
        val underTest = createViewModel()

        underTest.uiState.test {
            awaitItem()
            val loadedState = awaitItem()

            assertThat(loadedState.isEmpty).isFalse()
        }
    }

    @Test
    fun `test that monitorCloudSortOrder calls loadNodes when sort order changes`() = runTest {
        val node1 = mock<TypedFolderNode> {
            on { id } doReturn NodeId(1L)
        }

        setupTestData(listOf(node1))
        whenever(monitorSortCloudOrderUseCase()).thenReturn(
            flowOf(SortOrder.ORDER_DEFAULT_ASC, SortOrder.ORDER_MODIFICATION_DESC)
        )
        whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_DEFAULT_ASC)).thenReturn(
            NodeSortConfiguration.default
        )
        whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_MODIFICATION_DESC)).thenReturn(
            NodeSortConfiguration(NodeSortOption.Modified, SortDirection.Descending)
        )

        val underTest = createViewModel()
        testScheduler.advanceUntilIdle()

        // Verify that getAllFavoritesUseCase was called multiple times:
        // 1. From monitorFavourites() (continuous collection)
        // 2. From loadNodes() when first sort order is emitted
        // 3. From loadNodes() when second sort order is emitted
        verify(getAllFavoritesUseCase, times(3)).invoke(excludeSensitives = false)
    }

    @Test
    fun `test that monitorCloudSortOrder filters out null values`() = runTest {
        setupTestData(emptyList())
        whenever(monitorSortCloudOrderUseCase()).thenReturn(flowOf(null, SortOrder.ORDER_DEFAULT_ASC))
        whenever(nodeSortConfigurationUiMapper(SortOrder.ORDER_DEFAULT_ASC)).thenReturn(
            NodeSortConfiguration.default
        )

        val underTest = createViewModel()
        testScheduler.advanceUntilIdle()

        // Wait for all state updates to complete
        testScheduler.advanceUntilIdle()

        val finalState = underTest.uiState.value
        // Should only update when non-null value is received (null is filtered out)
        assertThat(finalState.selectedSortOrder).isEqualTo(SortOrder.ORDER_DEFAULT_ASC)
        assertThat(finalState.selectedSortConfiguration).isEqualTo(NodeSortConfiguration.default)
    }

    @Test
    fun `test that monitorFavourites updates items when favourites change`() = runTest {
        val node1 = mock<TypedFolderNode> {
            on { id } doReturn NodeId(1L)
        }
        val node2 = mock<TypedFolderNode> {
            on { id } doReturn NodeId(2L)
        }

        setupTestData(listOf(node1))
        whenever(getAllFavoritesUseCase(excludeSensitives = false)).thenReturn(
            flowOf(listOf(node1), listOf(node1, node2))
        )

        stubMapper(listOf(node1, node2))

        val underTest = createViewModel()

        underTest.uiState.test {
            awaitItem() // Initial state
            val firstState = awaitItem() // After first emission
            assertThat(firstState.items).hasSize(1)

            val secondState = awaitItem() // After second emission
            assertThat(secondState.items).hasSize(2)
        }
    }

    @Test
    fun `test that monitorFavourites excludes sensitive nodes when hidden items are not shown`() =
        runTest {
            val node1 = mock<TypedFolderNode> {
                on { id } doReturn NodeId(1L)
            }
            setupTestData(emptyList())
            whenever(monitorHiddenNodesEnabledUseCase()).thenReturn(flowOf(true))
            whenever(getAllFavoritesUseCase(excludeSensitives = true)).thenReturn(flowOf(listOf(node1)))
            stubMapper(listOf(node1), isHiddenNodesEnabled = true)

            val underTest = createViewModel()

            underTest.uiState.test {
                awaitItem()
                assertThat(awaitItem().items.map { it.node.id }).containsExactly(NodeId(1L))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the screen is in offline mode without a connection`() = runTest {
        setupTestData(emptyList())
        whenever(monitorOfflineModeEnabledUseCase()).thenReturn(flowOf(true))

        val underTest = createViewModel()
        testScheduler.advanceUntilIdle()

        assertThat(underTest.uiState.value.isOfflineMode).isTrue()
    }

    @Test
    fun `test that the screen is not in offline mode with a connection`() =
        runTest {
            setupTestData(emptyList())
            whenever(monitorOfflineModeEnabledUseCase()).thenReturn(flowOf(false))

            val underTest = createViewModel()
            testScheduler.advanceUntilIdle()

            assertThat(underTest.uiState.value.isOfflineMode).isFalse()
        }
}
