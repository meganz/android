package mega.privacy.android.shared.nodes.model

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import mega.privacy.android.domain.node.NodeSourcePolicyRegistryImpl
import mega.privacy.android.domain.usecase.GetCloudSortOrder
import mega.privacy.android.domain.usecase.GetLinksSortOrderUseCase
import mega.privacy.android.domain.usecase.GetOfflineSortOrder
import mega.privacy.android.domain.usecase.GetOthersSortOrder
import mega.privacy.android.domain.usecase.SetCloudSortOrder
import mega.privacy.android.domain.usecase.SetOfflineSortOrder
import mega.privacy.android.domain.usecase.SetOthersSortOrder
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.node.sort.GetOutgoingSharesSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorLinksSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorOthersSortOrderUseCase
import mega.privacy.android.domain.usecase.node.sort.MonitorSortCloudOrderUseCase
import mega.privacy.android.domain.usecase.sortorder.GetSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.sortorder.MonitorSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.sortorder.SetSortOrderByNodeSourceTypeUseCase
import mega.privacy.android.domain.usecase.viewtype.MonitorViewType
import mega.privacy.android.domain.usecase.viewtype.SetViewType
import mega.privacy.android.shared.nodes.mapper.NodeSortConfigurationUiMapper
import mega.privacy.android.shared.nodes.mapper.SharedItemsTabSortOrderMapper
import mega.privacy.android.shared.nodes.policy.BuiltInNodeSourceUiPolicies
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistryImpl
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/**
 * The sort order use cases are real and use the built-in node source policies, so these tests
 * check which stored order each source reads and saves through its policy.
 */
@ExperimentalCoroutinesApi
@ExtendWith(CoroutineMainDispatcherExtension::class)
class NodeHeaderItemViewModelTest {

    private lateinit var underTest: NodeHeaderItemViewModel

    private val monitorViewTypeUseCase = mock<MonitorViewType>()
    private val setViewTypeUseCase = mock<SetViewType>()
    private val monitorSortCloudOrderUseCase = mock<MonitorSortCloudOrderUseCase>()
    private val monitorOthersSortOrderUseCase = mock<MonitorOthersSortOrderUseCase>()
    private val monitorLinksSortOrderUseCase = mock<MonitorLinksSortOrderUseCase>()
    private val getCloudSortOrder = mock<GetCloudSortOrder>()
    private val getOthersSortOrder = mock<GetOthersSortOrder>()
    private val getLinksSortOrderUseCase = mock<GetLinksSortOrderUseCase>()
    private val getOfflineSortOrder = mock<GetOfflineSortOrder>()
    private val getOutgoingSharesSortOrderUseCase = mock<GetOutgoingSharesSortOrderUseCase>()
    private val setCloudSortOrder = mock<SetCloudSortOrder>()
    private val setOthersSortOrder = mock<SetOthersSortOrder>()
    private val setOfflineSortOrder = mock<SetOfflineSortOrder>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val nodeSortConfigurationUiMapper = NodeSortConfigurationUiMapper()

    private val nodeSourcePolicyRegistry =
        NodeSourcePolicyRegistryImpl(BuiltInNodeSourcePolicies.policies)
    private val nodeSourceUiPolicyRegistry =
        NodeSourceUiPolicyRegistryImpl(BuiltInNodeSourceUiPolicies.policies)

    @AfterEach
    fun tearDown() {
        reset(
            monitorViewTypeUseCase,
            setViewTypeUseCase,
            monitorSortCloudOrderUseCase,
            monitorOthersSortOrderUseCase,
            monitorLinksSortOrderUseCase,
            getCloudSortOrder,
            getOthersSortOrder,
            getLinksSortOrderUseCase,
            getOfflineSortOrder,
            getOutgoingSharesSortOrderUseCase,
            setCloudSortOrder,
            setOthersSortOrder,
            setOfflineSortOrder,
            getFeatureFlagValueUseCase,
        )
    }

    private fun createViewModel(nodeSourceType: NodeSourceType) {
        underTest = NodeHeaderItemViewModel(
            monitorViewTypeUseCase = monitorViewTypeUseCase,
            setViewTypeUseCase = setViewTypeUseCase,
            monitorSortOrderByNodeSourceTypeUseCase = MonitorSortOrderByNodeSourceTypeUseCase(
                nodeSourcePolicyRegistry = nodeSourcePolicyRegistry,
                monitorSortCloudOrderUseCase = monitorSortCloudOrderUseCase,
                monitorOthersSortOrderUseCase = monitorOthersSortOrderUseCase,
                monitorLinksSortOrderUseCase = monitorLinksSortOrderUseCase,
                getOutgoingSharesSortOrderUseCase = getOutgoingSharesSortOrderUseCase,
                getOfflineSortOrder = getOfflineSortOrder,
            ),
            getSortOrderByNodeSourceTypeUseCase = GetSortOrderByNodeSourceTypeUseCase(
                nodeSourcePolicyRegistry = nodeSourcePolicyRegistry,
                getCloudSortOrder = getCloudSortOrder,
                getLinksSortOrderUseCase = getLinksSortOrderUseCase,
                getOthersSortOrder = getOthersSortOrder,
                getOfflineSortOrder = getOfflineSortOrder,
                getOutgoingSharesSortOrderUseCase = getOutgoingSharesSortOrderUseCase,
            ),
            setSortOrderByNodeSourceTypeUseCase = SetSortOrderByNodeSourceTypeUseCase(
                nodeSourcePolicyRegistry = nodeSourcePolicyRegistry,
                setCloudSortOrder = setCloudSortOrder,
                setOthersSortOrder = setOthersSortOrder,
                setOfflineSortOrder = setOfflineSortOrder,
                getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            ),
            nodeSortConfigurationUiMapper = nodeSortConfigurationUiMapper,
            nodeSourcePolicyRegistry = nodeSourcePolicyRegistry,
            nodeSourceUiPolicyRegistry = nodeSourceUiPolicyRegistry,
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            sharedItemsTabSortOrderMapper = SharedItemsTabSortOrderMapper(
                nodeSortConfigurationUiMapper
            ),
            nodeSourceType = nodeSourceType,
        )
    }

    private suspend fun stubSharedItemsSortOrderFlag(enabled: Boolean) {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SharedItemsSortOrder)) doReturn enabled
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["CLOUD_DRIVE", "FAVOURITES", "INCOMING_SHARES"])
    fun `test that uiState is Loading when it is created`(type: String) = runTest {
        createViewModel(NodeSourceType(type))

        assertThat(underTest.uiState.value).isEqualTo(NodeHeaderItemUiState.Loading)
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["CLOUD_DRIVE", "FAVOURITES"])
    fun `test that uiState shows the cloud order when the source uses the cloud order`(
        type: String,
    ) = runTest {
        whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
        whenever(monitorSortCloudOrderUseCase()) doReturn flowOf(SortOrder.ORDER_MODIFICATION_DESC)
        createViewModel(NodeSourceType(type))

        underTest.uiState.test {
            assertThat(awaitDataState()).isEqualTo(
                NodeHeaderItemUiState.Data(
                    viewType = ViewType.LIST,
                    nodeSortConfiguration = modifiedDescending,
                )
            )
        }
        verifyNoInteractions(monitorOthersSortOrderUseCase, getOthersSortOrder)
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["CLOUD_DRIVE", "FAVOURITES"])
    fun `test that uiState follows the cloud order when the cloud order changes`(
        type: String,
    ) = runTest {
        val cloudOrder = MutableStateFlow<SortOrder?>(SortOrder.ORDER_DEFAULT_ASC)
        whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
        whenever(monitorSortCloudOrderUseCase()) doReturn cloudOrder
        createViewModel(NodeSourceType(type))

        underTest.uiState.test {
            assertThat(awaitDataState().nodeSortConfiguration)
                .isEqualTo(NodeSortConfiguration.default)

            cloudOrder.value = SortOrder.ORDER_MODIFICATION_DESC

            assertThat(awaitDataStateWithSortConfiguration(modifiedDescending).viewType)
                .isEqualTo(ViewType.LIST)
        }
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["CLOUD_DRIVE", "FAVOURITES"])
    fun `test that updateNodeSortConfiguration saves the cloud order when the source uses the cloud order`(
        type: String,
    ) = runTest {
        whenever(getCloudSortOrder()) doReturn SortOrder.ORDER_MODIFICATION_DESC
        createViewModel(NodeSourceType(type))

        underTest.updateNodeSortConfiguration(modifiedDescending)
        advanceUntilIdle()

        verify(setCloudSortOrder).invoke(SortOrder.ORDER_MODIFICATION_DESC)
        verifyNoInteractions(setOthersSortOrder, setOfflineSortOrder, getFeatureFlagValueUseCase)
    }

    @Test
    fun `test that uiState shows the others order when the source is incoming shares`() =
        runTest {
            stubSharedItemsSortOrderFlag(false)
            whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
            whenever(monitorOthersSortOrderUseCase()) doReturn
                    flowOf(SortOrder.ORDER_MODIFICATION_DESC)
            createViewModel(NodeSourceType.INCOMING_SHARES)

            underTest.uiState.test {
                assertThat(awaitDataState()).isEqualTo(
                    NodeHeaderItemUiState.Data(
                        viewType = ViewType.LIST,
                        nodeSortConfiguration = modifiedDescending,
                    )
                )
            }
            verifyNoInteractions(monitorSortCloudOrderUseCase)
        }

    @Test
    fun `test that uiState shows the default order when reading the others order fails`() =
        runTest {
            stubSharedItemsSortOrderFlag(false)
            whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
            whenever(monitorOthersSortOrderUseCase()) doReturn flow {
                throw RuntimeException("Failed")
            }
            createViewModel(NodeSourceType.INCOMING_SHARES)

            underTest.uiState.test {
                assertThat(awaitDataState().nodeSortConfiguration)
                    .isEqualTo(NodeSortConfiguration.default)
            }
        }

    @Test
    fun `test that updateNodeSortConfiguration saves the others order and updates uiState when the source is incoming shares`() =
        runTest {
            val sizeAscending = NodeSortConfiguration(NodeSortOption.Size, SortDirection.Ascending)
            stubSharedItemsSortOrderFlag(false)
            whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
            whenever(monitorOthersSortOrderUseCase()) doReturn flowOf(SortOrder.ORDER_DEFAULT_ASC)
            whenever(getOthersSortOrder()) doReturn SortOrder.ORDER_SIZE_ASC
            createViewModel(NodeSourceType.INCOMING_SHARES)

            underTest.uiState.test {
                assertThat(awaitDataState().nodeSortConfiguration)
                    .isEqualTo(NodeSortConfiguration.default)

                underTest.updateNodeSortConfiguration(sizeAscending)

                assertThat(awaitDataStateWithSortConfiguration(sizeAscending).viewType)
                    .isEqualTo(ViewType.LIST)
            }
            verify(setOthersSortOrder).invoke(SortOrder.ORDER_SIZE_ASC)
            verifyNoInteractions(setCloudSortOrder, setOfflineSortOrder)
        }

    @Test
    fun `test that uiState shows the others order when the source is incoming shares and the shared items sort order flag is enabled`() =
        runTest {
            stubSharedItemsSortOrderFlag(true)
            whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
            whenever(monitorSortCloudOrderUseCase()) doReturn flowOf(SortOrder.ORDER_SIZE_ASC)
            whenever(monitorOthersSortOrderUseCase()) doReturn
                    flowOf(SortOrder.ORDER_MODIFICATION_DESC)
            createViewModel(NodeSourceType.INCOMING_SHARES)

            underTest.uiState.test {
                assertThat(awaitDataState().nodeSortConfiguration).isEqualTo(modifiedDescending)
            }
            verifyNoInteractions(monitorSortCloudOrderUseCase)
        }

    @Test
    fun `test that updateNodeSortConfiguration saves the others order when the source is incoming shares and the shared items sort order flag is enabled`() =
        runTest {
            stubSharedItemsSortOrderFlag(true)
            whenever(getOthersSortOrder()) doReturn SortOrder.ORDER_MODIFICATION_DESC
            createViewModel(NodeSourceType.INCOMING_SHARES)

            underTest.updateNodeSortConfiguration(modifiedDescending)
            advanceUntilIdle()

            verify(setOthersSortOrder).invoke(SortOrder.ORDER_MODIFICATION_DESC)
            verifyNoInteractions(setCloudSortOrder, setOfflineSortOrder)
        }

    @Test
    fun `test that updateNodeSortConfiguration saves the others order when the source is links and the shared items sort order flag is enabled`() =
        runTest {
            stubSharedItemsSortOrderFlag(true)
            whenever(getLinksSortOrderUseCase()) doReturn SortOrder.ORDER_SIZE_ASC
            createViewModel(NodeSourceType.LINKS)

            underTest.updateNodeSortConfiguration(
                NodeSortConfiguration(NodeSortOption.Size, SortDirection.Ascending)
            )
            advanceUntilIdle()

            verify(setOthersSortOrder).invoke(SortOrder.ORDER_SIZE_ASC)
            verify(setCloudSortOrder, never()).invoke(any())
        }

    @Test
    fun `test that updateNodeSortConfiguration saves the cloud order when the source is links and the shared items sort order flag is disabled`() =
        runTest {
            stubSharedItemsSortOrderFlag(false)
            whenever(getLinksSortOrderUseCase()) doReturn SortOrder.ORDER_SIZE_ASC
            createViewModel(NodeSourceType.LINKS)

            underTest.updateNodeSortConfiguration(
                NodeSortConfiguration(NodeSortOption.Size, SortDirection.Ascending)
            )
            advanceUntilIdle()

            verify(setCloudSortOrder).invoke(SortOrder.ORDER_SIZE_ASC)
            verify(setOthersSortOrder, never()).invoke(any())
        }

    @Test
    fun `test that updateNodeSortConfiguration saves the offline order and shows the order read back when the source is offline`() =
        runTest {
            whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
            whenever(monitorSortCloudOrderUseCase()) doReturn flowOf(SortOrder.ORDER_DEFAULT_ASC)
            whenever(getOfflineSortOrder()) doReturn SortOrder.ORDER_DEFAULT_ASC
            createViewModel(NodeSourceType.OFFLINE)

            underTest.uiState.test {
                assertThat(awaitDataState().nodeSortConfiguration)
                    .isEqualTo(NodeSortConfiguration.default)

                whenever(getOfflineSortOrder()) doReturn SortOrder.ORDER_MODIFICATION_DESC
                underTest.updateNodeSortConfiguration(modifiedDescending)

                assertThat(awaitDataStateWithSortConfiguration(modifiedDescending).viewType)
                    .isEqualTo(ViewType.LIST)
            }
            verify(setOfflineSortOrder).invoke(SortOrder.ORDER_MODIFICATION_DESC)
            verifyNoInteractions(setCloudSortOrder, setOthersSortOrder)
        }

    @Test
    fun `test that updateNodeSortConfiguration saves no order and keeps the fixed order when the source has a fixed order`() =
        runTest {
            whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
            createViewModel(NodeSourceType.TIMELINE)

            underTest.uiState.test {
                assertThat(awaitDataState().nodeSortConfiguration).isEqualTo(modifiedDescending)

                underTest.updateNodeSortConfiguration(NodeSortConfiguration.default)
                advanceUntilIdle()

                expectNoEvents()
            }
            verifyNoInteractions(setCloudSortOrder, setOthersSortOrder, setOfflineSortOrder)
        }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["ORDER_SHARE_CREATION_DESC", "ORDER_LINK_CREATION_ASC", "ORDER_FAV_ASC"])
    fun `test that uiState shows name ascending without saving it when the shared items sort order flag is enabled and incoming shares do not offer the saved order`(
        savedSortOrder: String,
    ) = runTest {
        stubSharedItemsSortOrderFlag(true)
        whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
        whenever(monitorOthersSortOrderUseCase()) doReturn
                flowOf(SortOrder.valueOf(savedSortOrder))
        createViewModel(NodeSourceType.INCOMING_SHARES)

        underTest.uiState.test {
            assertThat(awaitDataState().nodeSortConfiguration)
                .isEqualTo(NodeSortConfiguration.default)
        }
        verifyNoInteractions(setCloudSortOrder, setOthersSortOrder, setOfflineSortOrder)
    }

    @Test
    fun `test that uiState shows the others order when the shared items sort order flag is disabled and incoming shares do not offer it`() =
        runTest {
            stubSharedItemsSortOrderFlag(false)
            whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
            whenever(monitorOthersSortOrderUseCase()) doReturn
                    flowOf(SortOrder.ORDER_SHARE_CREATION_DESC)
            createViewModel(NodeSourceType.INCOMING_SHARES)

            underTest.uiState.test {
                assertThat(awaitDataState().nodeSortConfiguration).isEqualTo(
                    NodeSortConfiguration(NodeSortOption.ShareCreated, SortDirection.Descending)
                )
            }
        }

    @Test
    fun `test that uiState shows the cloud order without reading the flag when the source is not shared and does not offer the cloud order`() =
        runTest {
            whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
            whenever(monitorSortCloudOrderUseCase()) doReturn
                    flowOf(SortOrder.ORDER_SHARE_CREATION_DESC)
            createViewModel(NodeSourceType.CLOUD_DRIVE)

            underTest.uiState.test {
                assertThat(awaitDataState().nodeSortConfiguration).isEqualTo(
                    NodeSortConfiguration(NodeSortOption.ShareCreated, SortDirection.Descending)
                )
            }
            verifyNoInteractions(getFeatureFlagValueUseCase)
        }

    @Test
    fun `test that updateNodeSortConfiguration shows name ascending when the shared items sort order flag is enabled and incoming shares do not offer the order read back`() =
        runTest {
            stubSharedItemsSortOrderFlag(true)
            whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
            whenever(monitorOthersSortOrderUseCase()) doReturn
                    flowOf(SortOrder.ORDER_MODIFICATION_DESC)
            whenever(getOthersSortOrder()) doReturn SortOrder.ORDER_LINK_CREATION_DESC
            createViewModel(NodeSourceType.INCOMING_SHARES)

            underTest.uiState.test {
                assertThat(awaitDataState().nodeSortConfiguration).isEqualTo(modifiedDescending)

                underTest.updateNodeSortConfiguration(NodeSortConfiguration.default)

                assertThat(
                    awaitDataStateWithSortConfiguration(NodeSortConfiguration.default).viewType
                ).isEqualTo(ViewType.LIST)
            }
        }

    @Test
    fun `test that uiState follows the view type when the view type changes`() = runTest {
        val viewTypeFlow = MutableStateFlow(ViewType.LIST)
        whenever(monitorViewTypeUseCase()) doReturn viewTypeFlow
        whenever(monitorSortCloudOrderUseCase()) doReturn flowOf(SortOrder.ORDER_DEFAULT_ASC)
        createViewModel(NodeSourceType.CLOUD_DRIVE)

        underTest.uiState.test {
            assertThat(awaitDataState().viewType).isEqualTo(ViewType.LIST)

            viewTypeFlow.value = ViewType.GRID

            assertThat(awaitDataStateWithViewType(ViewType.GRID)).isEqualTo(
                NodeHeaderItemUiState.Data(
                    viewType = ViewType.GRID,
                    nodeSortConfiguration = NodeSortConfiguration.default,
                )
            )
        }
    }

    @Test
    fun `test that updateViewType saves the toggled view type when uiState is Data`() = runTest {
        whenever(monitorViewTypeUseCase()) doReturn flowOf(ViewType.LIST)
        whenever(monitorSortCloudOrderUseCase()) doReturn flowOf(SortOrder.ORDER_DEFAULT_ASC)
        createViewModel(NodeSourceType.CLOUD_DRIVE)

        underTest.uiState.test {
            awaitDataState()

            underTest.updateViewType()
            advanceUntilIdle()

            verify(setViewTypeUseCase).invoke(ViewType.GRID)
        }
    }

    private suspend fun ReceiveTurbine<NodeHeaderItemUiState>.awaitDataState(): NodeHeaderItemUiState.Data {
        var item = awaitItem()
        while (item !is NodeHeaderItemUiState.Data) {
            item = awaitItem()
        }
        return item
    }

    private suspend fun ReceiveTurbine<NodeHeaderItemUiState>.awaitDataStateWithSortConfiguration(
        expected: NodeSortConfiguration,
    ): NodeHeaderItemUiState.Data {
        var item = awaitDataState()
        while (item.nodeSortConfiguration != expected) {
            item = awaitDataState()
        }
        return item
    }

    private suspend fun ReceiveTurbine<NodeHeaderItemUiState>.awaitDataStateWithViewType(
        expected: ViewType,
    ): NodeHeaderItemUiState.Data {
        var item = awaitDataState()
        while (item.viewType != expected) {
            item = awaitDataState()
        }
        return item
    }

    private val modifiedDescending =
        NodeSortConfiguration(NodeSortOption.Modified, SortDirection.Descending)
}
