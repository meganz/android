package mega.privacy.android.feature.cloudexplorer.presentation.incomingsharesexplorer

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodesLoadingState
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.account.MonitorStorageStateUseCase
import mega.privacy.android.domain.usecase.contact.GetContactVerificationWarningUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesByIdUseCase
import mega.privacy.android.domain.usecase.node.hiddennode.MonitorHiddenNodesEnabledUseCase
import mega.privacy.android.domain.usecase.search.SearchUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.shares.GetIncomingSharesChildrenNodeUseCase
import mega.privacy.android.domain.usecase.sortorder.GetSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.sortorder.MonitorSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.feature.cloudexplorer.presentation.nodesexplorer.NodeExplorerUiState
import mega.privacy.android.shared.nodes.mapper.NodeSourceTypeToSearchTargetMapper
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.NodeViewItemMapper
import mega.privacy.android.shared.nodes.mapper.SharedItemsTabSortOrderMapper
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@ExperimentalCoroutinesApi
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IncomingSharesExplorerViewModelTest {

    private lateinit var viewModel: IncomingSharesExplorerViewModel

    private val monitorNodeUpdatesByIdUseCase = mock<MonitorNodeUpdatesByIdUseCase>()
    private val monitorStorageStateUseCase = mock<MonitorStorageStateUseCase>()
    private val monitorHiddenNodesEnabledUseCase = mock<MonitorHiddenNodesEnabledUseCase>()
    private val monitorShowHiddenItemsUseCase = mock<MonitorShowHiddenItemsUseCase>()
    private val nodeViewItemMapper = mock<NodeViewItemMapper>()
    private val getIncomingSharesChildrenNodeUseCase = mock<GetIncomingSharesChildrenNodeUseCase>()
    private val searchUseCase = mock<SearchUseCase>()
    private val nodeSourceTypeToSearchTargetMapper = mock<NodeSourceTypeToSearchTargetMapper>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val getSortOrderByNodeSourceTypeUseCase = mock<GetSortOrderByNodeSourceTypeUseCase>()
    private val monitorSortOrderByNodeSourceTypeUseCase =
        mock<MonitorSortOrderByNodeSourceTypeUseCase>()
    private val sharedItemsTabSortOrderMapper =
        SharedItemsTabSortOrderMapper(NodeSortConfigurationUiMapper())
    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)

    @BeforeEach
    fun setUp() {
        reset(
            monitorNodeUpdatesByIdUseCase,
            monitorStorageStateUseCase,
            monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase,
            nodeViewItemMapper,
            getIncomingSharesChildrenNodeUseCase,
            searchUseCase,
            nodeSourceTypeToSearchTargetMapper,
            getFeatureFlagValueUseCase,
            getSortOrderByNodeSourceTypeUseCase,
            monitorSortOrderByNodeSourceTypeUseCase,
        )
        whenever(monitorSortOrderByNodeSourceTypeUseCase(any())) doReturn emptyFlow()
        whenever { getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder) } doReturn false
        whenever(monitorStorageStateUseCase()) doReturn emptyFlow()
        whenever(monitorHiddenNodesEnabledUseCase()) doReturn emptyFlow()
        whenever(monitorShowHiddenItemsUseCase()) doReturn emptyFlow()
        whenever(monitorNodeUpdatesByIdUseCase(any(), any(), any())) doReturn emptyFlow()
        whenever { getIncomingSharesChildrenNodeUseCase(any(), anyOrNull()) } doReturn emptyList()
        whenever {
            nodeViewItemMapper(any(), any(), anyOrNull(), any(), anyOrNull(), any(), any())
        } doReturn emptyList()
    }

    private fun initViewModel() {
        viewModel = IncomingSharesExplorerViewModel(
            monitorNodeUpdatesByIdUseCase = monitorNodeUpdatesByIdUseCase,
            monitorStorageStateUseCase = monitorStorageStateUseCase,
            monitorHiddenNodesEnabledUseCase = monitorHiddenNodesEnabledUseCase,
            monitorShowHiddenItemsUseCase = monitorShowHiddenItemsUseCase,
            nodeViewItemMapper = nodeViewItemMapper,
            getIncomingSharesChildrenNodeUseCase = getIncomingSharesChildrenNodeUseCase,
            searchUseCase = searchUseCase,
            nodeSourceTypeToSearchTargetMapper = nodeSourceTypeToSearchTargetMapper,
            getContactVerificationWarningUseCase = mock<GetContactVerificationWarningUseCase>(),
            nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            getSortOrderByNodeSourceTypeUseCase = getSortOrderByNodeSourceTypeUseCase,
            sharedItemsTabSortOrderMapper = sharedItemsTabSortOrderMapper,
            monitorSortOrderByNodeSourceTypeUseCase = monitorSortOrderByNodeSourceTypeUseCase,
        )
    }

    @Test
    fun `test that sortOptions is the sortOptions of the incoming shares policy`() = runTest {
        whenever { getIncomingSharesChildrenNodeUseCase(-1) } doReturn emptyList()

        initViewModel()

        viewModel.uiState.test {
            assertThat(awaitDataUntil { true }.sortOptions).isEqualTo(
                nodeSourceUiPolicyRegistry[NodeSourceType.INCOMING_SHARES].sortOptions
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that nodes are loaded`() = runTest {
        val nodeUiItems = listOf<NodeViewItem<TypedNode>>(mock())
        whenever { getIncomingSharesChildrenNodeUseCase(-1) } doReturn emptyList()
        whenever(
            nodeViewItemMapper(
                nodeList = emptyList(),
                nodeSourceType = NodeSourceType.INCOMING_SHARES,
                highlightedNodeId = null,
                isHiddenNodesEnabled = false,
                highlightedNames = null,
                isContactVerificationOn = false,
            )
        ) doReturn nodeUiItems

        initViewModel()

        viewModel.uiState.test {
            val actual = awaitDataUntil { it.items.isNotEmpty() }
            assertThat(actual.items).isEqualTo(nodeUiItems)
            cancelAndIgnoreRemainingEvents()
        }
        verify(getIncomingSharesChildrenNodeUseCase).invoke(-1)
    }

    @Test
    fun `test that nodes are refreshed`() = runTest {
        whenever { getIncomingSharesChildrenNodeUseCase(-1) } doReturn emptyList()

        initViewModel()

        viewModel.uiState.test {
            awaitDataUntil { it.nodesLoadingState == NodesLoadingState.FullyLoaded }
            viewModel.refreshNodes()
            advanceUntilIdle()
            cancelAndIgnoreRemainingEvents()
        }
        verify(getIncomingSharesChildrenNodeUseCase, times(2)).invoke(-1)
    }

    @Test
    fun `test that nodes are loaded with the default order without reading the saved order when the shared items sort order flag is disabled`() =
        runTest {
            initViewModel()

            viewModel.uiState.test {
                awaitDataUntil { it.nodesLoadingState == NodesLoadingState.FullyLoaded }
                cancelAndIgnoreRemainingEvents()
            }
            verify(getIncomingSharesChildrenNodeUseCase).invoke(-1, null)
            verifyNoInteractions(getSortOrderByNodeSourceTypeUseCase)
        }

    @ParameterizedTest(name = "{0}")
    @EnumSource(
        value = SortOrder::class,
        names = ["ORDER_DEFAULT_DESC", "ORDER_CREATION_ASC", "ORDER_MODIFICATION_DESC", "ORDER_SIZE_ASC"],
    )
    fun `test that nodes are loaded with the saved order when the shared items sort order flag is enabled and the root offers it`(
        savedSortOrder: SortOrder,
    ) = runTest {
        stubSharedItemsSortOrder(savedSortOrder)

        initViewModel()

        viewModel.uiState.test {
            awaitDataUntil { it.nodesLoadingState == NodesLoadingState.FullyLoaded }
            cancelAndIgnoreRemainingEvents()
        }
        verify(getIncomingSharesChildrenNodeUseCase).invoke(-1, savedSortOrder)
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(
        value = SortOrder::class,
        names = ["ORDER_SHARE_CREATION_DESC", "ORDER_LINK_CREATION_ASC", "ORDER_FAV_ASC", "ORDER_LABEL_DESC"],
    )
    fun `test that nodes are loaded by name ascending when the shared items sort order flag is enabled and the root does not offer the saved order`(
        savedSortOrder: SortOrder,
    ) = runTest {
        stubSharedItemsSortOrder(savedSortOrder)

        initViewModel()

        viewModel.uiState.test {
            awaitDataUntil { it.nodesLoadingState == NodesLoadingState.FullyLoaded }
            cancelAndIgnoreRemainingEvents()
        }
        verify(getIncomingSharesChildrenNodeUseCase).invoke(-1, SortOrder.ORDER_DEFAULT_ASC)
    }

    @Test
    fun `test that refreshNodes reads the saved order again when the shared items sort order flag is enabled`() =
        runTest {
            stubSharedItemsSortOrder(SortOrder.ORDER_SHARE_CREATION_DESC)

            initViewModel()

            viewModel.uiState.test {
                awaitDataUntil { it.nodesLoadingState == NodesLoadingState.FullyLoaded }
                whenever {
                    getSortOrderByNodeSourceTypeUseCase(NodeSourceType.INCOMING_SHARES)
                } doReturn SortOrder.ORDER_SIZE_DESC
                viewModel.refreshNodes()
                advanceUntilIdle()
                cancelAndIgnoreRemainingEvents()
            }
            verify(getIncomingSharesChildrenNodeUseCase).invoke(-1, SortOrder.ORDER_DEFAULT_ASC)
            verify(getIncomingSharesChildrenNodeUseCase).invoke(-1, SortOrder.ORDER_SIZE_DESC)
        }

    @Test
    fun `test that nodes are loaded again with the default order when the sort order changes and the shared items sort order flag is disabled`() =
        runTest {
            val sortOrderFlow = MutableStateFlow(SortOrder.ORDER_DEFAULT_ASC)
            whenever(
                monitorSortOrderByNodeSourceTypeUseCase(NodeSourceType.INCOMING_SHARES)
            ) doReturn sortOrderFlow

            initViewModel()

            viewModel.uiState.test {
                awaitDataUntil { it.nodesLoadingState == NodesLoadingState.FullyLoaded }
                sortOrderFlow.value = SortOrder.ORDER_DEFAULT_DESC
                advanceUntilIdle()
                cancelAndIgnoreRemainingEvents()
            }
            verify(getIncomingSharesChildrenNodeUseCase, times(2)).invoke(-1, null)
        }

    @Test
    fun `test that nodes are loaded again with the saved order when the sort order changes and the shared items sort order flag is enabled`() =
        runTest {
            val sortOrderFlow = MutableStateFlow(SortOrder.ORDER_DEFAULT_ASC)
            whenever(
                monitorSortOrderByNodeSourceTypeUseCase(NodeSourceType.INCOMING_SHARES)
            ) doReturn sortOrderFlow
            stubSharedItemsSortOrder(SortOrder.ORDER_DEFAULT_ASC)

            initViewModel()

            viewModel.uiState.test {
                awaitDataUntil { it.nodesLoadingState == NodesLoadingState.FullyLoaded }
                whenever {
                    getSortOrderByNodeSourceTypeUseCase(NodeSourceType.INCOMING_SHARES)
                } doReturn SortOrder.ORDER_SIZE_DESC
                sortOrderFlow.value = SortOrder.ORDER_SIZE_DESC
                advanceUntilIdle()
                cancelAndIgnoreRemainingEvents()
            }
            verify(getIncomingSharesChildrenNodeUseCase).invoke(-1, SortOrder.ORDER_DEFAULT_ASC)
            verify(getIncomingSharesChildrenNodeUseCase).invoke(-1, SortOrder.ORDER_SIZE_DESC)
        }

    @Test
    fun `test that nodes are loaded again by name ascending when the sort order changes to an order the root does not offer and the shared items sort order flag is enabled`() =
        runTest {
            val sortOrderFlow = MutableStateFlow(SortOrder.ORDER_SIZE_DESC)
            whenever(
                monitorSortOrderByNodeSourceTypeUseCase(NodeSourceType.INCOMING_SHARES)
            ) doReturn sortOrderFlow
            stubSharedItemsSortOrder(SortOrder.ORDER_SIZE_DESC)

            initViewModel()

            viewModel.uiState.test {
                awaitDataUntil { it.nodesLoadingState == NodesLoadingState.FullyLoaded }
                whenever {
                    getSortOrderByNodeSourceTypeUseCase(NodeSourceType.INCOMING_SHARES)
                } doReturn SortOrder.ORDER_LINK_CREATION_ASC
                sortOrderFlow.value = SortOrder.ORDER_LINK_CREATION_ASC
                advanceUntilIdle()
                cancelAndIgnoreRemainingEvents()
            }
            verify(getIncomingSharesChildrenNodeUseCase).invoke(-1, SortOrder.ORDER_SIZE_DESC)
            verify(getIncomingSharesChildrenNodeUseCase).invoke(-1, SortOrder.ORDER_DEFAULT_ASC)
        }

    private suspend fun stubSharedItemsSortOrder(savedSortOrder: SortOrder) {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)) doReturn true
        whenever(
            getSortOrderByNodeSourceTypeUseCase(NodeSourceType.INCOMING_SHARES)
        ) doReturn savedSortOrder
    }

    private suspend fun ReceiveTurbine<NodeExplorerUiState>.awaitDataUntil(
        predicate: (NodeExplorerUiState.Data) -> Boolean,
    ): NodeExplorerUiState.Data {
        while (true) {
            val item = awaitItem()
            if (item is NodeExplorerUiState.Data && predicate(item)) return item
        }
    }

}
